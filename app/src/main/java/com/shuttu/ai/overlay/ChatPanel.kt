package com.shuttu.ai.overlay

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import com.shuttu.ai.MainActivity
import com.shuttu.ai.brain.Brain
import com.shuttu.ai.brain.Commands
import com.shuttu.ai.character.Mood
import com.shuttu.ai.data.Store
import com.shuttu.ai.voice.Voice
import com.shuttu.ai.voice.WakeService
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Small conversation window shown over other apps. */
class ChatPanel(private val context: Context, private val mood: (Mood) -> Unit) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private val scope = MainScope()
    private val store = Store(context)
    private val brain = Brain(context.applicationContext)
    private var lastMood = Mood.HAPPY
    private val voice = Voice(context.applicationContext) { speaking, finished ->
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            // Keep the emotional colour while speaking; orb pulses via TALKING only in panel state.
            mood(if (speaking) lastMood else Mood.IDLE)
            if (finished) WakeService.resume()
        }
    }
    private var view: LinearLayout? = null

    val isOpen get() = view != null

    fun open() {
        if (view != null) return
        val pad = (12 * context.resources.displayMetrics.density).toInt()
        val reply = TextView(context).apply { setTextColor(Color.WHITE); textSize = 16f; text = "ഹായ്! എന്താണ് ഞാൻ ചെയ്തുതരേണ്ടത്?"; maxLines = 8 }
        val input = EditText(context).apply { setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY); hint = "Type here…" }
        fun button(label: String, action: () -> Unit) = Button(context).apply { text = label; setOnClickListener { action() } }
        val row = LinearLayout(context)
        row.addView(button("Send") {
            val text = input.text.toString()
            if (text.isNotBlank()) {
                input.setText("")
                reply.text = "…"
                mood(Mood.THINKING)
                val history = store.list("history").map { (it.time == 1L) to it.text }
                scope.launch {
                    val a = brain.reply(text, history)
                    reply.text = a.text
                    a.pendingWhatsApp?.let { p ->
                        val confirmRow = LinearLayout(context)
                        confirmRow.addView(button("Confirm WhatsApp") {
                            val done = brain.openWhatsApp(p); reply.text = done.text; mood(done.mood)
                            view?.removeView(confirmRow)
                        })
                        confirmRow.addView(button("Cancel") {
                            reply.text = "ശരി, WhatsApp message അയച്ചില്ല."; view?.removeView(confirmRow)
                        })
                        view?.addView(confirmRow)
                    }
                    a.pendingSaveNote?.let { note ->
                        val saveRow = LinearLayout(context)
                        saveRow.addView(button("Save note") {
                            store.add("notes", note); reply.text = "Note save ചെയ്തു ✅"; view?.removeView(saveRow)
                        })
                        saveRow.addView(button("വേണ്ട") { view?.removeView(saveRow) })
                        view?.addView(saveRow)
                    }
                    lastMood = a.mood
                    mood(a.mood)
                    WakeService.pause()
                    if (!voice.speak(a.text, a.mood)) WakeService.resume()
                    if (!Commands.isSecret(text)) { store.add("history", text, 1); store.add("history", a.text, 0) }
                }
            }
        })
        row.addView(button("🎤") {
            close()
            context.startActivity(Intent(context, MainActivity::class.java).putExtra("listen", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        })
        row.addView(button("Close") { close() })
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xF2020617.toInt())
            setPadding(pad, pad, pad, pad)
            addView(reply); addView(input); addView(row)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP }
        wm.addView(box, params)
        view = box
    }

    fun close() {
        view?.let { wm.removeView(it) }
        view = null
    }

    fun destroy() {
        close()
        voice.close()
        scope.cancel()
    }
}
