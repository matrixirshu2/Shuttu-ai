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
import com.shuttu.ai.brain.PendingWhatsApp
import com.shuttu.ai.character.Mood
import com.shuttu.ai.data.Store
import com.shuttu.ai.overlay.OverlayService
import com.shuttu.ai.ui.HomeScreen
import com.shuttu.ai.voice.Voice
import com.shuttu.ai.voice.WakeService
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    var mood by mutableStateOf(Mood.IDLE)
    /** True while TTS speaks; the orb pulses but keeps its emotional colour. */
    var speaking by mutableStateOf(false)
    var pendingWhatsApp by mutableStateOf<PendingWhatsApp?>(null)
    var pendingSaveNote by mutableStateOf<String?>(null)
    val chat = mutableStateListOf<Pair<Boolean, String>>()
    lateinit var store: Store
    private lateinit var brain: Brain
    private lateinit var voice: Voice
    private val scope = MainScope()
    private var talking = false
    private var visible = false

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) listen() else say("I need microphone permission to hear you.")
    }
    private val notifyPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        brain = Brain(applicationContext)
        voice = Voice(applicationContext) { isSpeaking, finished ->
            runOnUiThread {
                speaking = isSpeaking
                OverlayService.instance?.show(mood, isSpeaking)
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
        if (i.getBooleanExtra("wake", false)) {
            i.removeExtra("wake")
            window.decorView.postDelayed({ greet() }, 700)
        }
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
        WakeService.pause()
        show(Mood.LISTENING)
        voice.listen(store.malayalam, { talking = true; answer(it) }, {
            if (talking) show(Mood.IDLE) else { say(it); show(Mood.SAD) }
            talking = false
            WakeService.resume()
        })
    }

    private fun greet() {
        val hello = "ഹായ്! എന്താണ് ഞാൻ ചെയ്തുതരേണ്ടത്?"
        talking = true
        say(hello)
        show(Mood.HAPPY)
        if (!voice.speak(hello, Mood.HAPPY)) listen()
    }

    /** After speaking: keep the voice conversation going, or go back to the wake word. */
    private fun next() {
        if (talking && visible) listen() else WakeService.resume()
    }

    private fun show(m: Mood) {
        mood = m
        OverlayService.instance?.show(m, speaking)
    }

    /** Settings emotion test: hear how each mood sounds and see the orb change. */
    fun previewEmotion(m: Mood) {
        val line = when (m) {
            Mood.HAPPY -> "സന്തോഷം! ഇന്ന് നല്ല ദിവസമാണ്, അല്ലേ?"
            Mood.LAUGHING -> "ഹഹാ! അതു നല്ല തമാശയായിരുന്നു!"
            Mood.SAD -> "സങ്കടമാണ്... പക്ഷേ ഞാൻ കൂടെയുണ്ട്, വിഷമിക്കണ്ട."
            Mood.ANGRY -> "ഹേയ്! ദേഷ്യം വരുന്നുണ്ട് കേട്ടോ, അങ്ങനെ ചെയ്യരുത്!"
            Mood.STUBBORN -> "ഹും! വാശിയാണ് എനിക്ക്. എന്നാലും സഹായിക്കാം."
            Mood.EXCITED -> "അടിപൊളി!! ഇത് സൂപ്പറാണ്!"
            Mood.CALM -> "ശാന്തമായിരിക്കൂ... എല്ലാം ശരിയാവും."
            Mood.SURPRISED -> "അയ്യോ! സത്യമോ?! അത് ഞാൻ പ്രതീക്ഷിച്ചില്ല!"
            else -> "ഞാൻ ഷുട്ടു, നിന്റെ കൂട്ടുകാരൻ."
        }
        talking = false
        show(m)
        say(line)
        voice.speak(line, m)
    }

    private fun say(text: String) {
        chat.add(false to text)
    }

    fun send(text: String) {
        talking = false
        answer(text)
    }

    private fun answer(text: String) {
        if (text.isBlank()) return
        if (text.trim().lowercase() in listOf("stop", "bye", "മതി", "nirthu")) talking = false
        WakeService.pause()
        val history = chat.toList()
        chat.add(true to text)
        show(Mood.THINKING)
        scope.launch {
            val a = brain.reply(text, history)
            pendingWhatsApp = a.pendingWhatsApp
            pendingSaveNote = a.pendingSaveNote
            if (a.pendingWhatsApp != null && a.pendingWhatsApp.phone == null &&
                checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), 8)
            say(a.text)
            show(a.mood)
            if (!voice.speak(a.text, a.mood)) next()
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

    fun confirmWhatsApp() {
        val p = pendingWhatsApp ?: return
        pendingWhatsApp = null
        val a = brain.openWhatsApp(p)
        say(a.text); show(a.mood)
    }

    fun confirmSaveNote() {
        val note = pendingSaveNote ?: return
        pendingSaveNote = null
        store.add("notes", note)
        say("Note save ചെയ്തു ✅ Lists tab-ൽ കാണാം."); show(Mood.TASK_DONE)
    }

    fun cancelSaveNote() { pendingSaveNote = null }

    fun cancelWhatsApp() {
        pendingWhatsApp = null
        say("ശരി, WhatsApp message അയച്ചില്ല.")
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
