package com.shuttu.ai.brain

import com.shuttu.ai.character.Mood

/** One emotion drives both the face and the voice delivery. */
enum class Emotion(val mood: Mood, val voiceStyle: String) {
    HAPPY(Mood.HAPPY, "cheerful and energetic"),
    SAD(Mood.SAD, "gentle, soft and empathetic"),
    EXCITED(Mood.LAUGHING, "lively and enthusiastic"),
    SURPRISED(Mood.SURPRISED, "expressive and playful"),
    THINKING(Mood.THINKING, "calm and thoughtful"),
    CARING(Mood.HAPPY, "warm and reassuring");

    companion object {
        fun parse(name: String) = entries.firstOrNull { it.name.equals(name.trim(), true) } ?: CARING
        fun of(mood: Mood) = when (mood) {
            Mood.SAD -> SAD
            Mood.LAUGHING, Mood.TASK_DONE -> EXCITED
            Mood.SURPRISED -> SURPRISED
            Mood.THINKING -> THINKING
            Mood.HAPPY -> HAPPY
            else -> CARING
        }
    }
}
