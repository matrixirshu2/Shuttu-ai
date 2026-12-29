package com.shuttu.ai.brain

import java.util.Calendar

/** Offline command parsing. Plain Kotlin so it can be unit tested. */
object Commands {
    fun appName(input: String): String? {
        val s = input.lowercase().replace("shuttu", "").trim(' ', ',', '.', '!', '?')
        val patterns = listOf(
            Regex("^(?:please )?(?:open|launch|start) (.+)$"),
            Regex("^(.+?) (?:open|launch) ?(?:cheyyu|cheyyoo|cheyy|cheyyuka|aakku)?$"),
            Regex("^(.+?) (?:തുറക്കൂ|തുറക്കുക|തുറക്ക്|ഓപ്പൺ ചെയ്യൂ|ഓപ്പൺ ചെയ്യ്)$")
        )
        val name = patterns.firstNotNullOfOrNull { it.find(s)?.groupValues?.get(1) }?.trim() ?: return null
        return mapOf(
            "വാട്സാപ്പ്" to "whatsapp", "വാട്ട്സ്ആപ്പ്" to "whatsapp", "യൂട്യൂബ്" to "youtube",
            "ക്രോം" to "chrome", "ഇൻസ്റ്റാഗ്രാം" to "instagram", "സെറ്റിംഗ്സ്" to "settings"
        )[name] ?: name
    }

    fun control(input: String): String? {
        val s = input.lowercase().replace("shuttu", "").trim(' ', ',', '.', '!', '?')
        return when (s) {
            "go back", "back", "pirakott po", "പുറകോട്ട് പോ" -> "back"
            "go home", "home screen", "home il po", "ഹോമിൽ പോ" -> "home"
            "recent apps", "show recent apps" -> "recents"
            "show notifications", "open notifications", "notification open cheyyu" -> "notifications"
            "scroll down", "thazhott po" -> "scroll_down"
            "scroll up", "mukalilott po" -> "scroll_up"
            else -> null
        }
    }

    /** "in 10 minutes", "10 minute kazhinju", "naale ravile 8 manikku", "at 8 pm". */
    fun reminderTime(input: String, now: Calendar = Calendar.getInstance()): Long? {
        val s = input.lowercase()
        Regex("(\\d+)\\s*(min|minute|mins|minutes|hour|hours|manikkoor)").find(s)?.let {
            val unit = if (it.groupValues[2].startsWith("min")) 60_000L else 3_600_000L
            return now.timeInMillis + it.groupValues[1].toLong() * unit
        }
        val m = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|mani|o'clock|മണി)").find(s)
            ?: Regex("\\bat (\\d{1,2})(?::(\\d{2}))?()").find(s) ?: return null
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].toIntOrNull() ?: 0
        if (hour > 23 || minute > 59) return null
        val evening = m.groupValues[3] == "pm" ||
            listOf("vaikitt", "rathri", "uchakku", "evening", "night", "tonight", "വൈകിട്ട്", "രാത്രി").any { it in s }
        if (evening && hour < 12) hour += 12
        if (m.groupValues[3] == "am" && hour == 12) hour = 0
        val t = now.clone() as Calendar
        t.set(Calendar.HOUR_OF_DAY, hour)
        t.set(Calendar.MINUTE, minute)
        t.set(Calendar.SECOND, 0)
        t.set(Calendar.MILLISECOND, 0)
        val tomorrow = listOf("tomorrow", "naale", "nale", "നാളെ").any { it in s }
        if (tomorrow || t.timeInMillis <= now.timeInMillis) t.add(Calendar.DAY_OF_MONTH, 1)
        return t.timeInMillis
    }

    fun isSecret(s: String) =
        Regex("password|passcode|\\botp\\b|\\bpin\\b|cvv|card number|iqama|പാസ്‌വേഡ്", RegexOption.IGNORE_CASE).containsMatchIn(s) ||
            Regex("\\d{9,}").containsMatchIn(s)
}
