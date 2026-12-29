package com.shuttu.ai.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Tap-to-talk speech input and spoken replies. Call from the main thread. */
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

    fun speak(text: String): Boolean {
        if (!ready) return false
        val ml = text.any { it in '\u0D00'..'\u0D7F' }
        tts.language = Locale.forLanguageTag(if (ml) "ml-IN" else "en-IN")
        tts.setPitch(1.5f)
        return tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "shuttu") == TextToSpeech.SUCCESS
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
