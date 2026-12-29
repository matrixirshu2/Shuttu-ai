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
import com.shuttu.ai.voice.Conversation
import com.shuttu.ai.voice.Handoff
import com.shuttu.ai.brain.Emotion
import com.shuttu.ai.voice.WakeService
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
    private val conversation = Conversation()
    private val handoff = Handoff()
    private var visible = false

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) listen() else say("I need microphone permission to hear you.")
    }
    private val notifyPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        brain = Brain(applicationContext) { mood = it }
        voice = Voice(applicationContext) { speaking, finished ->
            runOnUiThread {
                if (speaking) show(Mood.TALKING) else if (mood == Mood.TALKING) show(Mood.IDLE)
                if (finished) next()
            }
        }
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
        for (kind in listOf("wake", "listen")) if (i.getBooleanExtra(kind, false)) {
            i.removeExtra(kind)
            handoff.request(kind)
        }
        startPendingVoice()
    }

    /** The microphone only works once this window is in front. */
    private fun startPendingVoice() {
        when (handoff.take(hasWindowFocus())) {
            "wake" -> greet()
            "listen" -> listen()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) startPendingVoice()
    }

    fun listen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        WakeService.pause()
        show(Mood.LISTENING)
        voice.listen(store.malayalam, { conversation.voiceInput(it); answer(it) }, {
            if (conversation.active) show(Mood.IDLE) else { say(it); show(Mood.SAD) }
            conversation.end()
            WakeService.resume()
        })
    }

    private fun greet() {
        val hello = "ഹായ്! എന്താണ് ഞാൻ ചെയ്തുതരേണ്ടത്?"
        conversation.voiceInput(hello)
        say(hello)
        if (!voice.speak(hello, Emotion.CARING)) listen()
    }

    /** After speaking: keep the voice conversation going, or go back to the wake word. */
    private fun next() {
        if (conversation.listenAgain(visible)) listen() else WakeService.resume()
    }

    private fun show(m: Mood) {
        mood = m
        OverlayService.instance?.show(m)
    }

    private fun say(text: String) {
        chat.add(false to text)
    }

    fun send(text: String) {
        conversation.end()
        voice.stop()
        answer(text)
    }

    private fun answer(text: String) {
        if (text.isBlank()) return
        WakeService.pause()
        val history = chat.toList()
        chat.add(true to text)
        show(Mood.THINKING)
        scope.launch {
            val a = brain.reply(text, history)
            say(a.text)
            show(a.mood)
            if (!voice.speak(a.text, a.emotion)) next()
            if (!com.shuttu.ai.brain.Commands.isSecret(text)) {
                store.add("history", text, 1)
                store.add("history", a.text, 0)
            }
        }
    }

    fun wake(on: Boolean) {
        val service = Intent(this, WakeService::class.java)
        if (!on) { stopService(service); return }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            say("Allow 'Display over other apps' first, so I can appear when you call.")
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        startForegroundService(service)
    }

    fun hasMic(): Boolean {
        val ok = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!ok) requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 7)
        return ok
    }

    override fun onStart() {
        super.onStart()
        visible = true
    }

    override fun onStop() {
        visible = false
        super.onStop()
    }

    fun allowContacts() = requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), 8)

    fun testVoice() {
        WakeService.pause()
        conversation.end()
        if (!voice.speak("ഹായ്! ഞാൻ ഷട്ടു. Nice to meet you!", Emotion.HAPPY)) WakeService.resume()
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
