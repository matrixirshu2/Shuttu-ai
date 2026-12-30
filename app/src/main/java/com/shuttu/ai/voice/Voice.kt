package com.shuttu.ai.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.shuttu.ai.character.Mood
import com.shuttu.ai.character.voiceStyle
import java.util.Locale

/**
 * Tap-to-talk speech input and spoken replies. Call from the main thread.
 *
 * Emotion in voice (v0.9): Android TTS has no true emotion engine, so each
 * [Mood] speaks with its own pitch / rate / volume (see Mood.voiceStyle),
 * scaled by the user's emotion-intensity setting. The best installed voice
 * for the language is picked automatically.
 */
class Voice(private val context: Context, private val onSpeaking: (speaking: Boolean, finished: Boolean) -> Unit) {
    private var ready = false
    private lateinit var tts: TextToSpeech
    private var recognizer: SpeechRecognizer? = null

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
        if (!ready) return false
        val clean = forSpeech(text)
        if (clean.isBlank()) return false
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
        tts.stop()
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
        recognizer?.destroy()
        tts.shutdown()
    }
}
