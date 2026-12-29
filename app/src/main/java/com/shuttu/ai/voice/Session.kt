package com.shuttu.ai.voice

/** Decides what happens after SHUTTU finishes speaking. */
class Conversation {
    var active = false
        private set

    fun voiceInput(text: String) { active = text.trim().lowercase() !in listOf("stop", "bye", "മതി", "nirthu") }
    fun end() { active = false }
    fun listenAgain(appVisible: Boolean) = active && appVisible
}

/** Every new utterance or interruption makes older audio requests stale. */
class SpeechGate {
    @Volatile private var current = 0
    @Synchronized fun next(): Int = ++current
    fun isCurrent(token: Int) = token == current
}

/** Holds a voice request until the activity can use the microphone. */
class Handoff {
    private var pending: String? = null
    fun request(kind: String) { pending = kind }
    fun take(ready: Boolean): String? = if (ready) pending.also { pending = null } else null
}
