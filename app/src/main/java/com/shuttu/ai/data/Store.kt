package com.shuttu.ai.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class Item(val id: Long, val text: String, val time: Long = 0)

/** All personal data stays in this app's private storage. */
class Store(context: Context) {
    val prefs = context.applicationContext.getSharedPreferences("shuttu", Context.MODE_PRIVATE)

    fun list(name: String): List<Item> {
        val a = JSONArray(prefs.getString(name, "[]"))
        return (0 until a.length()).map { a.getJSONObject(it) }
            .map { Item(it.getLong("id"), it.getString("text"), it.optLong("time")) }
    }

    fun save(name: String, items: List<Item>) {
        val a = JSONArray()
        items.forEach { a.put(JSONObject().put("id", it.id).put("text", it.text).put("time", it.time)) }
        prefs.edit().putString(name, a.toString()).apply()
    }

    fun add(name: String, text: String, time: Long = 0): Item {
        val item = Item(System.nanoTime(), text, time)
        save(name, (list(name) + item).takeLast(200))
        return item
    }

    fun remove(name: String, id: Long) = save(name, list(name).filterNot { it.id == id })

    var memoryOn: Boolean
        get() = prefs.getBoolean("memoryOn", true)
        set(v) = prefs.edit().putBoolean("memoryOn", v).apply()
    var malayalam: Boolean
        get() = prefs.getBoolean("malayalam", true)
        set(v) = prefs.edit().putBoolean("malayalam", v).apply()
    var model: String
        get() = prefs.getString("model", "gemini-3.5-flash-lite")!!
        set(v) = prefs.edit().putString("model", v.trim()).apply()
    /** Voice emotion intensity 0..1 (0 = flat TTS, 1 = full pitch/rate/volume per mood). */
    var voiceEmotion: Float
        get() = prefs.getFloat("voiceEmotion", 1f).coerceIn(0f, 1f)
        set(v) = prefs.edit().putFloat("voiceEmotion", v.coerceIn(0f, 1f)).apply()
    /** Cloud voice (Gemini TTS with the user's own key); local TTS is the fallback. */
    var cloudVoice: Boolean
        get() = prefs.getBoolean("cloudVoice", true)
        set(v) = prefs.edit().putBoolean("cloudVoice", v).apply()
    /** Gemini prebuilt voice name, e.g. Kore / Puck (validated in GeminiTts). */
    var cloudVoiceName: String
        get() = prefs.getString("cloudVoiceName", "Kore")!!
        set(v) = prefs.edit().putString("cloudVoiceName", v.trim()).apply()

    private fun secret(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("shuttu", null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder("shuttu", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()
        )
        return gen.generateKey()
    }

    private fun encrypted(name: String): String = runCatching {
        val stored = prefs.getString(name, "")!!
        if (stored.isBlank()) return ""
        val raw = Base64.decode(stored, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, raw, 0, 12))
        String(c.doFinal(raw, 12, raw.size - 12))
    }.getOrDefault("")

    private fun setEncrypted(name: String, v: String) {
        if (v.isBlank()) { prefs.edit().remove(name).apply(); return }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, secret())
        val out = c.iv + c.doFinal(v.trim().toByteArray())
        prefs.edit().putString(name, Base64.encodeToString(out, Base64.NO_WRAP)).apply()
    }

    /** The user's own API key, encrypted with the Android Keystore. */
    var apiKey: String
        get() = encrypted("key")
        set(v) = setEncrypted("key", v)

    /** User-pasted Gmail OAuth access token (gmail.readonly), encrypted. Expires in about an hour. */
    var gmailToken: String
        get() = encrypted("gmailToken")
        set(v) = setEncrypted("gmailToken", v)
}
