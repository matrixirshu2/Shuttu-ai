package com.shuttu.ai.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.shuttu.ai.character.Mood
import com.shuttu.ai.character.voiceStyle
import com.shuttu.ai.data.Store
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Tap-to-talk speech input and spoken replies. Call from the main thread.
 *
 * Emotion in voice: cloud first (v0.10) — Gemini TTS with the user's own
 * key and a per-mood style prompt (see [GeminiTts]), played via AudioTrack.
 * Offline, no key, quota or any error falls back to Android TTS, where each
 * [Mood] speaks with its own pitch / rate / volume (see Mood.voiceStyle),
 * scaled by the user's emotion-intensity setting.
 */
class Voice(private val context: Context, private val onSpeaking: (speaking: Boolean, finished: Boolean) -> Unit) {
    private var ready = false
    private lateinit var tts: TextToSpeech
    private var recognizer: SpeechRecognizer? = null
    private val store = Store(context)
    private val main = Handler(Looper.getMainLooper())
    private val cloudExecutor = Executors.newSingleThreadExecutor()
    /** Bumped to cancel an in-flight cloud fetch/playback. */
    private val generation = AtomicInteger(0)
    @Volatile private var track: AudioTrack? = null

    init {
        tts = TextToSpeech(context) { ready = it == TextToSpeech.SUCCESS }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = onSpeaking(true, false)
            override fun onDone(id: String?) = onSpeaking(false, true)
            override fun onStop(id: String?, interrupted: Boolean) = onSpeaking(false, false)
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) = onSpeaking(false, true)
        })
    }

    private fun intensity(): Float =
        context.getSharedPreferences("shuttu", Context.MODE_PRIVATE)
            .getFloat("voiceEmotion", 1f).coerceIn(0f, 1f)

    /** Highest-quality installed voice for the locale, offline preferred. */
    private fun pickVoice(locale: Locale) {
        runCatching {
            val best = tts.voices
                ?.filter { it.locale.language == locale.language }
                ?.maxWithOrNull(compareBy({ !it.isNetworkConnectionRequired }, { it.quality }))
            if (best != null) tts.voice = best else tts.language = locale
        }.onFailure { tts.language = locale }
    }

    /** Strips things TTS would read aloud badly: emoji, markdown, URLs. */
    private fun forSpeech(text: String): String = text
        .replace(Regex("https?://\\S+"), " link ")
        .replace(Regex("[#*_`>|]"), " ")
        .replace(Regex("[\\uD83C-\\uDBFF\\uDC00-\\uDFFF\\u2600-\\u27BF\\uFE0F]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(1200)

    fun speak(text: String, mood: Mood = Mood.CALM): Boolean {
        val clean = forSpeech(text)
        if (clean.isBlank()) return false
        stopSpeaking()
        val key = if (store.cloudVoice) store.apiKey else ""
        if (key.isNotBlank() && clean.length <= GeminiTts.MAX_CLOUD_CHARS) {
            val gen = generation.get()
            val voiceName = store.cloudVoiceName
            val intensity = intensity()
            cloudExecutor.execute {
                val audio = GeminiTts.fetch(key, clean, mood, voiceName, intensity)
                if (gen != generation.get()) return@execute // superseded
                if (audio != null && playPcm(audio, mood, gen)) return@execute
                if (gen != generation.get()) return@execute
                // Cloud failed: same words through local TTS; if that also
                // fails, report finished so the conversation can continue.
                main.post {
                    if (gen == generation.get() && !speakLocal(clean, mood)) onSpeaking(false, true)
                }
            }
            return true
        }
        return speakLocal(clean, mood)
    }

    /** Stops local TTS and any cloud fetch/playback in progress. */
    fun stopSpeaking() {
        generation.incrementAndGet()
        runCatching { tts.stop() }
        runCatching { track?.pause(); track?.flush(); track?.stop() }
    }

    /** Plays Gemini PCM; true only if it played to the end uninterrupted. */
    private fun playPcm(audio: PcmAudio, mood: Mood, gen: Int): Boolean {
        val minBuffer = AudioTrack.getMinBufferSize(
            audio.sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuffer <= 0) return false
        val t = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build())
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(audio.sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build())
                .setBufferSizeInBytes(maxOf(minBuffer, 65_536))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return false
        track = t
        return try {
            t.setVolume(mood.voiceStyle().scaled(intensity()).volume)
            main.post { if (gen == generation.get()) onSpeaking(true, false) }
            t.play()
            var offset = 0
            while (offset < audio.bytes.size) {
                if (gen != generation.get()) return false
                val written = t.write(audio.bytes, offset, minOf(16_384, audio.bytes.size - offset))
                if (written <= 0) return false
                offset += written
            }
            // Let the buffered tail finish before reporting done.
            val tailMs = (audio.durationSeconds * 1000).toLong()
            var waited = 0L
            while (t.playbackHeadPosition < audio.bytes.size / 2 && waited < tailMs + 2_000) {
                if (gen != generation.get()) return false
                Thread.sleep(50); waited += 50
            }
            if (gen == generation.get()) main.post { onSpeaking(false, true) }
            true
        } catch (e: Exception) {
            false
        } finally {
            runCatching { t.stop() }
            t.release()
            if (track === t) track = null
        }
    }

    private fun speakLocal(clean: String, mood: Mood): Boolean {
        if (!ready) return false
        val ml = clean.any { it in '\u0D00'..'\u0D7F' }
        pickVoice(Locale.forLanguageTag(if (ml) "ml-IN" else "en-IN"))
        val style = mood.voiceStyle().scaled(intensity())
        tts.setPitch(style.pitch)
        tts.setSpeechRate(style.rate)
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, style.volume)
        }
        return tts.speak(clean, TextToSpeech.QUEUE_FLUSH, params, "shuttu") == TextToSpeech.SUCCESS
    }

    fun listen(malayalam: Boolean, onText: (String) -> Unit, onFail: (String) -> Unit, retry: Boolean = true) {
        stopSpeaking()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return onFail("No speech service on this phone.")
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle) {
                    val t = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (t != null) onText(t) else onFail("I didn't hear that.")
                }
                override fun onError(error: Int) {
                    // 11: the phone's speech service dropped the connection.
                    if (error == 11 && retry) listen(malayalam, onText, onFail, false)
                    else onFail(
                        when (error) {
                            6, 7 -> "I didn't catch that. Speak right after tapping Talk."
                            1, 2 -> "Voice needs a better internet connection."
                            9 -> "Allow microphone permission for SHUTTU and the Google app."
                            12, 13 -> "This voice language isn't available. Change it in Settings."
                            else -> "Voice error $error. Try again."
                        }
                    )
                }
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (malayalam) "ml-IN" else "en-IN")
            )
        }
    }

    fun close() {
        stopSpeaking()
        cloudExecutor.shutdownNow()
        recognizer?.destroy()
        tts.shutdown()
    }
}
