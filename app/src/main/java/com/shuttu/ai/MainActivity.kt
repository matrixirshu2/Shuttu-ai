package com.shuttu.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import com.shuttu.ai.brain.Brain
import com.shuttu.ai.character.Mood
import com.shuttu.ai.data.Store
import com.shuttu.ai.overlay.OverlayService
import com.shuttu.ai.ui.HomeScreen
import com.shuttu.ai.voice.Voice
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    var mood by mutableStateOf(Mood.IDLE)
    val chat = mutableStateListOf<Pair<Boolean, String>>()
    lateinit var store: Store
    private lateinit var brain: Brain
    private lateinit var voice: Voice
    private val scope = MainScope()

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) listen() else say("I need microphone permission to hear you.")
    }
    private val notifyPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        brain = Brain(applicationContext)
        voice = Voice(applicationContext) { speaking -> runOnUiThread { if (speaking) mood = Mood.TALKING else if (mood == Mood.TALKING) mood = Mood.IDLE } }
        store.list("history").forEach { chat.add((it.time == 1L) to it.text) }
        if (Build.VERSION.SDK_INT >= 33) notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { HomeScreen(this) }
        if (savedInstanceState == null) handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent) {
        // Wait until the window has focus before using the microphone.
        if (i.getBooleanExtra("listen", false)) {
            i.removeExtra("listen")
            window.decorView.postDelayed({ listen() }, 500)
        }
    }

    fun listen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        mood = Mood.LISTENING
        voice.listen(store.malayalam, { send(it) }, { say(it); mood = Mood.SAD })
    }

    private fun say(text: String) {
        chat.add(false to text)
    }

    fun send(text: String) {
        if (text.isBlank()) return
        val history = chat.toList()
        chat.add(true to text)
        mood = Mood.THINKING
        scope.launch {
            val a = brain.reply(text, history)
            say(a.text)
            mood = a.mood
            voice.speak(a.text)
            if (!com.shuttu.ai.brain.Commands.isSecret(text)) {
                store.add("history", text, 1)
                store.add("history", a.text, 0)
            }
        }
    }

    fun clearHistory() {
        store.save("history", emptyList())
        chat.clear()
    }

    fun overlay(on: Boolean) {
        val service = Intent(this, OverlayService::class.java)
        if (!on) { stopService(service); return }
        if (!Settings.canDrawOverlays(this)) {
            say("Allow 'Display over other apps' for SHUTTU, come back, then tap Float again.")
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        startForegroundService(service)
    }

    fun appSettings() = startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))

    override fun onDestroy() {
        voice.close()
        scope.cancel()
        super.onDestroy()
    }
}
