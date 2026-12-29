package com.shuttu.ai.brain

import com.shuttu.ai.character.Mood

object AppMatcher {
    /** Index of the installed app label that best matches the spoken name. */
    fun find(name: String, labels: List<String>): Int? {
        val wanted = name.lowercase().replace(" ", "")
        val clean = labels.map { it.lowercase().replace(" ", "") }
        val exact = clean.indexOf(wanted)
        if (exact >= 0) return exact
        if (wanted.length < 3) return null
        return clean.indices.filter { wanted in clean[it] }.minByOrNull { clean[it].length }
    }
}

/** Think, approach, then really launch. TASK_DONE only after a successful launch. */
suspend fun launchWithAnimation(stage: suspend (Mood) -> Unit, launch: () -> Boolean): Boolean {
    stage(Mood.THINKING)
    stage(Mood.RUNNING)
    stage(Mood.JUMPING)
    val ok = launch()
    stage(if (ok) Mood.TASK_DONE else Mood.SAD)
    return ok
}
