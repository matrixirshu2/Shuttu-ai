package com.shuttu.ai.control

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

/** Only acts on a direct user command. Reads no screen content. */
class ControlService : AccessibilityService() {
    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { instance = null; super.onDestroy() }

    fun run(action: String): Boolean = when (action) {
        "back" -> performGlobalAction(GLOBAL_ACTION_BACK)
        "home" -> performGlobalAction(GLOBAL_ACTION_HOME)
        "recents" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
        "notifications" -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        "scroll_down" -> swipe(0.7f, 0.3f)
        "scroll_up" -> swipe(0.3f, 0.7f)
        else -> false
    }

    private fun swipe(from: Float, to: Float): Boolean {
        val d = resources.displayMetrics
        val path = Path().apply {
            moveTo(d.widthPixels / 2f, d.heightPixels * from)
            lineTo(d.widthPixels / 2f, d.heightPixels * to)
        }
        return dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 300)).build(), null, null)
    }

    companion object { var instance: ControlService? = null }
}
