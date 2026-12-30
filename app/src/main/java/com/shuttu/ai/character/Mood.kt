package com.shuttu.ai.character

/**
 * Shuttu's visible + audible emotion. Activity states (LISTENING, THINKING,
 * WALKING...) share the list with feelings (HAPPY, SAD, ANGRY, STUBBORN...)
 * so one value drives the orb colour, face and voice together.
 */
enum class Mood {
    IDLE, WALKING, RUNNING, JUMPING, TALKING, LISTENING, THINKING,
    HAPPY, LAUGHING, SAD, SLEEPING, SURPRISED, TASK_DONE,
    ANGRY, STUBBORN, EXCITED, CALM;

    /** Short label shown in the HUD status chip. */
    val label: String get() = when (this) {
        IDLE -> "READY"; LISTENING -> "LISTENING"; THINKING -> "THINKING"
        TALKING -> "SPEAKING"; WALKING, RUNNING -> "MOVING"; JUMPING -> "JUMPING"
        HAPPY -> "സന്തോഷം · HAPPY"; LAUGHING -> "ചിരി · LAUGHING"
        SAD -> "സങ്കടം · SAD"; ANGRY -> "ദേഷ്യം · ANGRY"
        STUBBORN -> "വാശി · STUBBORN"; EXCITED -> "EXCITED"
        CALM -> "ശാന്തം · CALM"; SURPRISED -> "SURPRISED"
        SLEEPING -> "SLEEPING"; TASK_DONE -> "DONE"
    }

    companion object {
        /** Parses an AI mood tag, tolerating case, spaces and synonyms. */
        fun fromTag(tag: String?): Mood? {
            val t = tag?.trim()?.uppercase()?.replace(' ', '_')?.replace('-', '_') ?: return null
            entries.firstOrNull { it.name == t }?.let { return it }
            return when (t) {
                "JOY", "JOYFUL", "PLEASED", "SANTHOSHAM" -> HAPPY
                "FUNNY", "AMUSED", "CHIRI" -> LAUGHING
                "SORRY", "UPSET", "DOWN", "SANKADAM", "VISHAMAM" -> SAD
                "MAD", "ANNOYED", "DESHYAM", "KOPAM" -> ANGRY
                "VASHI", "TEASING", "PLAYFUL", "SULKY" -> STUBBORN
                "THRILLED", "ENERGETIC", "WOW" -> EXCITED
                "RELAXED", "PEACEFUL", "SHANTHAM", "EMPATHETIC", "CARING" -> CALM
                "SHOCKED", "AMAZED" -> SURPRISED
                "SUCCESS", "COMPLETED" -> TASK_DONE
                else -> null
            }
        }
    }
}

/** How a mood sounds through Android TTS. 1.0 = the voice's normal setting. */
data class VoiceStyle(val pitch: Float, val rate: Float, val volume: Float) {
    /** Scales the emotion toward neutral when the user lowers intensity (0..1). */
    fun scaled(intensity: Float): VoiceStyle {
        val k = intensity.coerceIn(0f, 1f)
        return VoiceStyle(
            pitch = 1f + (pitch - 1f) * k,
            rate = 1f + (rate - 1f) * k,
            volume = (1f - (1f - volume) * k).coerceIn(0.1f, 1f)
        )
    }
}

/**
 * Per-mood TTS prosody. Android TTS has no real emotion engine, so pitch,
 * speed and volume carry the feeling: sad = low/slow/soft, angry = low/
 * fast/loud, stubborn (vashi) = high, clipped and pouty, excited = high/fast.
 */
fun Mood.voiceStyle(): VoiceStyle = when (this) {
    Mood.HAPPY -> VoiceStyle(1.35f, 1.05f, 1f)
    Mood.LAUGHING -> VoiceStyle(1.5f, 1.12f, 1f)
    Mood.EXCITED -> VoiceStyle(1.55f, 1.18f, 1f)
    Mood.SURPRISED -> VoiceStyle(1.6f, 1.1f, 1f)
    Mood.SAD -> VoiceStyle(0.8f, 0.82f, 0.75f)
    Mood.ANGRY -> VoiceStyle(0.75f, 1.15f, 1f)
    Mood.STUBBORN -> VoiceStyle(1.45f, 0.95f, 0.95f)
    Mood.CALM -> VoiceStyle(1.0f, 0.92f, 0.85f)
    Mood.SLEEPING -> VoiceStyle(0.85f, 0.8f, 0.6f)
    Mood.THINKING -> VoiceStyle(1.1f, 0.95f, 0.9f)
    Mood.TASK_DONE -> VoiceStyle(1.4f, 1.08f, 1f)
    Mood.LISTENING -> VoiceStyle(1.2f, 1f, 0.9f)
    else -> VoiceStyle(1.2f, 1f, 1f) // IDLE, TALKING, WALKING, RUNNING, JUMPING
}

/**
 * Offline emotion guess from the user's words (Malayalam, Manglish, English).
 * A guess only — Shuttu never claims to know how the user really feels.
 * Returns null when nothing emotional is detected.
 */
object EmotionDetector {
    private val rules: List<Pair<Mood, List<String>>> = listOf(
        Mood.ANGRY to listOf(
            "deshyam", "kopam", "angry", "furious", "irritated", "mad at",
            "ദേഷ്യം", "കോപം", "ചൂടായി", "😡", "🤬"
        ),
        Mood.SAD to listOf(
            "sad", "vishamam", "sankadam", "mood sheriyalla", "mood shariyalla",
            "depressed", "lonely", "cry", "karayan", "tired of everything",
            "വിഷമം", "സങ്കടം", "കരയാൻ", "മൂഡ് ശരിയല്ല", "😢", "😭", "🥲"
        ),
        Mood.STUBBORN to listOf(
            "vashi", "pattilla", "vendaa", "no no no", "stubborn",
            "വാശി", "പറ്റില്ല", "വേണ്ടാ", "😤", "🙄"
        ),
        Mood.EXCITED to listOf(
            "excited", "superb", "adipoli", "kidilan", "poli aanu", "wow",
            "അടിപൊളി", "കിടിലൻ", "🤩", "🔥"
        ),
        Mood.LAUGHING to listOf(
            "haha", "hehe", "lol", "funny", "chirichu", "😂", "🤣"
        ),
        Mood.HAPPY to listOf(
            "happy", "santhosham", "santosham", "great news", "kitti", "jayichu",
            "സന്തോഷം", "ജയിച്ചു", "😊", "🥰", "🎉"
        ),
        Mood.SURPRISED to listOf(
            "surprised", "shock", "entha ithu", "sathyamo", "really?",
            "അത്ഭുതം", "സത്യമോ", "😱", "😲"
        ),
        Mood.CALM to listOf(
            "relax", "calm", "peaceful", "shanatham", "ശാന്തം", "😌"
        )
    )

    fun detect(text: String): Mood? {
        val s = text.lowercase()
        val hit = rules.firstOrNull { (_, words) -> words.any { it in s } }?.first
        if (hit != null) return hit
        if (s.count { it == '!' } >= 2) return Mood.EXCITED
        return null
    }

    /**
     * The mood Shuttu should ANSWER with when the user feels [userMood]:
     * comfort sadness, calm anger down (never shout back), play along with
     * happiness. Playful mock-anger/stubbornness only comes from the AI tag.
     */
    fun replyMoodFor(userMood: Mood?): Mood = when (userMood) {
        Mood.SAD -> Mood.CALM
        Mood.ANGRY -> Mood.CALM
        Mood.HAPPY, Mood.LAUGHING -> Mood.LAUGHING
        Mood.EXCITED -> Mood.EXCITED
        Mood.STUBBORN -> Mood.STUBBORN
        Mood.SURPRISED -> Mood.SURPRISED
        Mood.CALM -> Mood.CALM
        else -> Mood.HAPPY
    }
}
