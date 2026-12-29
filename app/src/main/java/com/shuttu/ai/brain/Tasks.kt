package com.shuttu.ai.brain

import android.Manifest
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.MediaStore

/** Real phone tasks done through Android intents. */
class Tasks(private val context: Context) {
    private fun start(intent: Intent) =
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    /** YouTube Music usually starts playing by itself; YouTube may only show results. */
    fun play(query: String): String? {
        fun search(action: String, pkg: String) = Intent(action).setPackage(pkg).putExtra(SearchManager.QUERY, query)
        val play = MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH
        return when {
            start(search(play, "com.google.android.apps.youtube.music")) -> "YouTube Music il play cheyyunnu."
            start(search(play, "com.google.android.youtube")) -> "YouTube il thurannu."
            start(search(Intent.ACTION_SEARCH, "com.google.android.youtube")) -> "YouTube search thurannu, oru video tap cheyyu."
            start(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query)))) ->
                "Browser il YouTube search thurannu."
            else -> null
        }
    }

    private fun number(name: String): String? {
        if (name.isBlank() || context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        val names = mutableListOf<String>()
        val numbers = mutableListOf<String>()
        context.contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NORMALIZED_NUMBER), null, null, null)?.use {
            while (it.moveToNext()) {
                val n = it.getString(0)
                val p = it.getString(1)
                if (n != null && p != null) { names.add(n); numbers.add(p) }
            }
        }
        return AppMatcher.find(name, names)?.let { numbers[it] }
    }

    /** Fills in the message. The user always presses Send. */
    fun whatsapp(contact: String, message: String): String? {
        val phone = number(contact)
        if (phone != null) {
            val url = "https://wa.me/" + phone.filter { it.isDigit() } + "?text=" + Uri.encode(message)
            if (start(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage("com.whatsapp")))
                return "$contact inte chat il message ready. Send amarthu."
        }
        val share = Intent(Intent.ACTION_SEND).setType("text/plain").setPackage("com.whatsapp").putExtra(Intent.EXTRA_TEXT, message)
        return if (start(share)) "WhatsApp il contact select cheythu Send amarthu." else null
    }
}
