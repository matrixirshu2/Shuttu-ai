package com.shuttu.ai.overlay

enum class Gesture { LISTEN, RESIZE, MOVE }

object Gestures {
    const val DOUBLE_TAP_MS = 250L
    fun onRelease(moved: Boolean, sinceLastTapMs: Long) = when {
        moved -> Gesture.MOVE
        sinceLastTapMs < DOUBLE_TAP_MS -> Gesture.RESIZE
        else -> Gesture.LISTEN
    }
}
