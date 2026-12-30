package com.shuttu.ai.overlay

import android.animation.ValueAnimator
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.view.*
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.shuttu.ai.MainActivity
import com.shuttu.ai.character.Mood
import com.shuttu.ai.character.drawShuttu
import com.shuttu.ai.data.Store
import kotlin.math.abs
import androidx.compose.ui.graphics.Canvas as ComposeCanvas

private class ShuttuView(context: Context) : View(context) {
    private val scope = CanvasDrawScope()
    var mood = Mood.IDLE
    var talking = false
    override fun onDraw(canvas: Canvas) {
        val t = (SystemClock.uptimeMillis() % 2400) / 2400f
        scope.draw(Density(context), LayoutDirection.Ltr, ComposeCanvas(canvas), Size(width.toFloat(), height.toFloat())) {
            drawShuttu(mood, t, talking)
        }
        postInvalidateDelayed(40)
    }
}

/** Drag to move, tap to talk, hold to hide. */
class OverlayService : Service() {
    private var view: ShuttuView? = null
    private var panel: ChatPanel? = null

    companion object { var instance: OverlayService? = null }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") { stopSelf(); return START_NOT_STICKY }
        notifyForeground()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        if (view == null) show()
        return START_STICKY
    }

    private fun notifyForeground() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("overlay", "Floating Shuttu", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(this, 1, Intent(this, OverlayService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "overlay")
            .setSmallIcon(android.R.drawable.star_on)
            .setContentTitle("Shuttu is floating")
            .addAction(Notification.Action.Builder(null, "Hide", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
    }

    private fun show() {
        val wm = getSystemService(WindowManager::class.java)
        val prefs = Store(this).prefs
        val size = (96 * resources.displayMetrics.density).toInt()
        val params = WindowManager.LayoutParams(
            size, size, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("x", 0)
            y = prefs.getInt("y", 300)
        }
        val v = ShuttuView(this)
        var startX = 0
        var startY = 0
        var downX = 0f
        var downY = 0f
        var moved = false
        var lastTap = 0L
        val chat = ChatPanel(this) { v.mood = it }
        panel = chat
        val open = Runnable { if (chat.isOpen) chat.close() else chat.open() }
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        val hide = Runnable { stopSelf() }
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x; startY = params.y; downX = e.rawX; downY = e.rawY; moved = false
                    v.postDelayed(hide, 900)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(e.rawX - downX) > slop || abs(e.rawY - downY) > slop) {
                        moved = true; v.removeCallbacks(hide); v.mood = Mood.WALKING
                    }
                    if (moved) {
                        params.x = startX + (e.rawX - downX).toInt()
                        params.y = startY + (e.rawY - downY).toInt()
                        wm.updateViewLayout(v, params)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.removeCallbacks(hide)
                    v.mood = Mood.IDLE
                    if (moved) {
                        val w = resources.displayMetrics.widthPixels
                        params.x = if (params.x + size / 2 < w / 2) 0 else w - size
                        wm.updateViewLayout(v, params)
                        prefs.edit().putInt("x", params.x).putInt("y", params.y).apply()
                    } else if (e.action == MotionEvent.ACTION_UP) {
                        if (e.eventTime - lastTap < 300) {
                            v.removeCallbacks(open)
                            val small = params.width == size
                            params.width = if (small) size / 2 else size
                            params.height = params.width
                            wm.updateViewLayout(v, params)
                        } else v.postDelayed(open, 300)
                        lastTap = e.eventTime
                    }
                }
            }
            true
        }
        wm.addView(v, params)
        view = v
        instance = this
    }

    fun show(mood: Mood, talking: Boolean = false) { view?.mood = mood; view?.talking = talking }

    /** Runs across the screen while an app is being opened. */
    fun run() {
        val v = view ?: return
        val wm = getSystemService(WindowManager::class.java)
        val params = v.layoutParams as WindowManager.LayoutParams
        val home = params.x
        val far = resources.displayMetrics.widthPixels / 2 - params.width / 2
        v.mood = Mood.RUNNING
        ValueAnimator.ofInt(home, far, home).apply {
            duration = 1200
            addUpdateListener {
                if (view === v) { params.x = it.animatedValue as Int; wm.updateViewLayout(v, params) }
            }
            start()
        }
        v.postDelayed({ v.mood = Mood.TASK_DONE }, 1200)
    }

    override fun onDestroy() {
        view?.let { getSystemService(WindowManager::class.java).removeView(it) }
        view = null
        panel?.destroy()
        panel = null
        instance = null
        super.onDestroy()
    }
}
