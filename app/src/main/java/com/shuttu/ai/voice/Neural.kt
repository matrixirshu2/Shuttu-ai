package com.shuttu.ai.voice

import android.util.Base64
import com.shuttu.ai.data.Store
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Expressive speech from Google's Gemini TTS, using the user's own key. */
object Neural {
    fun synthesize(store: Store, text: String, style: String): ByteArray {
        val part = JSONObject().put("text", text).put("speech_metadata", JSONObject().put("style", style))
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(part))))
            .put("generationConfig", JSONObject()
                .put("responseModalities", JSONArray().put("AUDIO"))
                .put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("voice", store.voiceName))))
        val con = URL("https://generativelanguage.googleapis.com/v1beta/models/${store.voiceModel}:generateContent")
            .openConnection() as HttpURLConnection
        try {
            con.requestMethod = "POST"
            con.connectTimeout = 10_000
            con.readTimeout = 25_000
            con.doOutput = true
            con.setRequestProperty("Content-Type", "application/json")
            con.setRequestProperty("x-goog-api-key", store.apiKey)
            con.outputStream.use { it.write(body.toString().toByteArray()) }
            if (con.responseCode != 200) error("HTTP ${con.responseCode}")
            val data = JSONObject(con.inputStream.bufferedReader().readText())
                .getJSONArray("candidates").getJSONObject(0).getJSONObject("content")
                .getJSONArray("parts").getJSONObject(0).getJSONObject("inlineData").getString("data")
            return Audio.asWav(Base64.decode(data, Base64.DEFAULT))
        } finally {
            con.disconnect()
        }
    }
}
