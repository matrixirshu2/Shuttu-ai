package com.shuttu.ai.voice

import com.shuttu.ai.character.Mood
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/** Raw 16-bit mono PCM returned by Gemini TTS (usually 24 kHz). */
data class PcmAudio(val bytes: ByteArray, val sampleRate: Int) {
    val durationSeconds: Double get() = bytes.size / 2.0 / sampleRate
}

/**
 * Cloud voice (v0.10): Gemini native TTS using the user's own Gemini key —
 * the same key as the AI brain, no extra account or secret.
 *
 * Request: POST v1beta/models/<model>:generateContent with
 * generationConfig.responseModalities=["AUDIO"] and
 * speechConfig.voiceConfig.prebuiltVoiceConfig.voiceName.
 * Emotion is steered by a style instruction in the prompt, per [Mood].
 * Response audio is headerless PCM at candidates[0].content.parts[0]
 * .inlineData.data (mimeType like audio/L16;codec=pcm;rate=24000).
 *
 * Honest limits: TTS models are Preview and share the key's free quota, so
 * heavy use can hit 429; every failure falls back to Android TTS in [Voice].
 */
object GeminiTts {
    /** Current model first; older preview as fallback if one is retired. */
    val MODELS = listOf("gemini-3.1-flash-tts-preview", "gemini-2.5-flash-preview-tts")

    /** Prebuilt voices offered in Settings (name to short character). */
    val VOICES = listOf(
        "Kore" to "firm, friendly",
        "Puck" to "upbeat",
        "Zephyr" to "bright",
        "Aoede" to "breezy",
        "Leda" to "youthful",
        "Charon" to "deep, calm"
    )

    const val DEFAULT_VOICE = "Kore"

    /** Long replies stay on local TTS: cloud quota and latency grow with length. */
    const val MAX_CLOUD_CHARS = 700

    fun sanitizeVoice(name: String?): String =
        VOICES.firstOrNull { it.first.equals(name?.trim(), ignoreCase = true) }?.first ?: DEFAULT_VOICE

    /**
     * How each mood should sound, as a TTS style instruction. Malayalam and
     * Manglish are both spoken with a natural Malayalam accent; the words
     * themselves are never translated or changed.
     */
    fun styleFor(mood: Mood, intensity: Float = 1f): String {
        val strength = when {
            intensity < 0.25f -> "gently, with only a hint of emotion"
            intensity < 0.7f -> "with clear, natural emotion"
            else -> "expressively, with strong but believable emotion"
        }
        val feeling = when (mood) {
            Mood.HAPPY, Mood.TASK_DONE -> "warm and happy, smiling as you speak"
            Mood.LAUGHING -> "laughing lightly between words, playful and amused"
            Mood.EXCITED -> "very excited and energetic, fast and bright"
            Mood.SURPRISED -> "surprised, with a small gasp of amazement"
            Mood.SAD -> "soft, sad and comforting, slow and gentle"
            Mood.ANGRY -> "playfully annoyed, mock-angry like a friend teasing, never truly hostile"
            Mood.STUBBORN -> "stubborn and pouty (vashi), a little sulky but cute"
            Mood.CALM -> "calm, soothing and reassuring, slow and soft"
            Mood.SLEEPING -> "sleepy and drowsy, very soft and slow"
            Mood.THINKING -> "thoughtful, as if thinking aloud"
            Mood.LISTENING -> "attentive and friendly"
            else -> "friendly and natural, like a cute companion"
        }
        return "Speak $strength, $feeling. Use a natural Malayalam accent; " +
            "if the text is Manglish (Malayalam in English letters), pronounce it as Malayalam. " +
            "Do not translate, add or skip any words."
    }

    fun prompt(text: String, mood: Mood, intensity: Float = 1f): String =
        "TTS the following transcript. ${styleFor(mood, intensity)}\n\nTranscript:\n$text"

    fun requestBody(text: String, mood: Mood, voiceName: String, intensity: Float = 1f): String {
        fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")
            .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t")
        return """{"contents":[{"parts":[{"text":"${esc(prompt(text, mood, intensity))}"}]}],""" +
            """"generationConfig":{"responseModalities":["AUDIO"],""" +
            """"speechConfig":{"voiceConfig":{"prebuiltVoiceConfig":{"voiceName":"${sanitizeVoice(voiceName)}"}}}}}"""
    }

    /** Extracts PCM + sample rate from a generateContent response, or null. */
    fun parseAudio(response: String): PcmAudio? {
        val data = Regex(""""data"\s*:\s*"([A-Za-z0-9+/=\s]+)"""")
            .find(response)?.groupValues?.get(1)?.replace(Regex("\\s"), "") ?: return null
        val rate = Regex("""rate=(\d+)""").find(response)?.groupValues?.get(1)?.toIntOrNull() ?: 24_000
        val bytes = runCatching { Base64.getDecoder().decode(data) }.getOrNull() ?: return null
        if (bytes.size < 2 || rate !in 8_000..48_000) return null
        return PcmAudio(bytes, rate)
    }

    /**
     * Blocking network call — run off the main thread. Returns null on any
     * failure (no internet, quota 429, bad key, retired model) so the caller
     * can fall back to local TTS. The key is only sent to Google, in the
     * x-goog-api-key header, never logged.
     */
    fun fetch(apiKey: String, text: String, mood: Mood, voiceName: String, intensity: Float = 1f): PcmAudio? {
        if (apiKey.isBlank() || text.isBlank()) return null
        val body = requestBody(text, mood, voiceName, intensity)
        for (model in MODELS) {
            val con = runCatching {
                URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
                    .openConnection() as HttpURLConnection
            }.getOrNull() ?: return null
            try {
                con.requestMethod = "POST"
                con.connectTimeout = 10_000
                con.readTimeout = 30_000
                con.doOutput = true
                con.setRequestProperty("Content-Type", "application/json")
                con.setRequestProperty("x-goog-api-key", apiKey)
                con.outputStream.use { it.write(body.toByteArray()) }
                when (con.responseCode) {
                    200 -> parseAudio(con.inputStream.bufferedReader().readText())?.let { return it }
                    // Retired/unknown model: try the next one.
                    400, 404 -> continue
                    // Quota, bad key, server trouble: local fallback is faster
                    // than retrying another model with the same key.
                    else -> return null
                }
            } catch (e: Exception) {
                return null // offline / timeout / DNS: fall back locally
            } finally {
                con.disconnect()
            }
        }
        return null
    }
}
