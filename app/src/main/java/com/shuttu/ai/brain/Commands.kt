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


    /** YouTube song/video search query, or null. "play X song", "youtube il X paattu play cheyyu". */
    fun youtubeQuery(input: String): String? {
        var s = input.trim().trim('.', '!', '?')
        val low = s.lowercase()
        val wants = listOf("youtube", "യൂട്യൂബ്", "song", "paattu", "pattu", "പാട്ട്", "video").any { it in low } &&
            listOf("play", "search", "open", "kelkkanam", "kelkku", "കേൾക്കണം", "വെക്കൂ", "ഇടൂ").any { it in low }
        if (!wants) return null
        s = s.replace(Regex("(?i)\\b(shuttu|please|youtube|യൂട്യൂബ്|il|on|in|search|play|open|cheyyu|cheyyoo|cheyy|song|paattu|pattu|പാട്ട്|video|kelkkanam|kelkku|കേൾക്കണം|വെക്കൂ|ഇടൂ|for|the)\\b"), " ")
        return s.replace(Regex("\\s+"), " ").trim(' ', ',', '-', ':').ifBlank { "" }
    }

    /** Web research topic, or null. */
    fun researchQuery(input: String): String? {
        val low = input.lowercase()
        val wants = listOf("research", "web search", "search web", "search online", "google cheyyu", "google search",
            "അന്വേഷിക്കൂ", "അന്വേഷിച്ച്", "വെബിൽ").any { it in low }
        if (!wants) return null
        var s = input.replace(Regex("(?i)\\b(shuttu|please|research|web|search|online|google|cheyyu|cheyy|about|for)\\b"), " ")
        s = s.replace(Regex("അന്വേഷിക്കൂ|അന്വേഷിച്ച്|വെബിൽ"), " ")
        return s.replace(Regex("\\s+"), " ").trim(' ', ',', '-', ':').ifBlank { "" }
    }

    data class WhatsAppDraft(val contact: String, val message: String)

    /** "send whatsapp to Amma: varunnu", "Amma kku whatsapp message ayakk: hi". Never auto-sent. */
    fun whatsapp(input: String): WhatsAppDraft? {
        val s = input.trim()
        val patterns = listOf(
            Regex("(?i)(?:send\\s+)?whats\\s?app(?:\\s+message)?\\s+(?:to\\s+)?(.+?)\\s*[:\\-]\\s*(.+)$"),
            Regex("(?i)^(.+?)\\s+(?:kku|inu|നു|ക്ക്)\\s+whats\\s?app(?:\\s+message)?(?:\\s+ayakk\\w*)?\\s*[:\\-]\\s*(.+)$"),
            Regex("(?i)^whats\\s?app\\s+il\\s+(.+?)\\s+(?:kku|inu)\\s+(?:message\\s+)?(?:ayakk\\w*\\s*)?[:\\-]\\s*(.+)$")
        )
        for (p in patterns) p.find(s)?.let {
            val contact = it.groupValues[1].trim().trim(',', ' ')
            val msg = it.groupValues[2].trim()
            if (contact.isNotBlank() && msg.isNotBlank()) return WhatsAppDraft(contact, msg)
        }
        if ("whatsapp" in s.lowercase() && listOf("message", "ayakk", "send").any { it in s.lowercase() })
            return WhatsAppDraft("", "")
        return null
    }

    /** "innu enthokke mail vannu", "check my email". Plain "open gmail" is an app command, not this. */
    fun isMailCheck(input: String): Boolean {
        val s = input.lowercase().trim()
        if (Regex("^(open|launch|start) (gmail|mail|email)\\b").containsMatchIn(s) ||
            Regex("^(gmail|mail) (open|launch)").containsMatchIn(s)) return false
        val mail = listOf("mail", "email", "gmail", "inbox", "മെയിൽ", "ഇമെയിൽ").any { it in s }
        val check = listOf("vannu", "vanno", "check", "innu", "today", "new", "enthokke", "entha", "show", "read",
            "വന്നു", "വന്നോ", "ഇന്ന്", "എന്തൊക്കെ", "നോക്കൂ", "കാണിക്കൂ").any { it in s }
        return mail && check
    }

    /** Product research topic, or null. "product research X", "X product details ayakk". */
    fun productQuery(input: String): String? {
        val low = input.lowercase()
        val wants = ("product" in low && listOf("research", "details", "price", "review", "nokku", "ayakk").any { it in low }) ||
            Regex("research\\s+(?:about\\s+)?(?:the\\s+)?product\\b").containsMatchIn(low)
        if (!wants) return null
        var s = input.replace(Regex("(?i)\\b(shuttu|please|product|research|details|detail|price|review|about|for|the|nokku|ayakk|ayakku|cheyyu|cheyy)\\b"), " ")
        return s.replace(Regex("\\s+"), " ").trim(' ', ',', '-', ':').ifBlank { "" }
    }

    fun settingsScreen(input: String): String? {
        val s = input.lowercase()
        if (listOf("open", "settings", "cheyyu").none { it in s }) return null
        return when {
            "wifi" in s || "wi-fi" in s -> "wifi"
            "bluetooth" in s -> "bluetooth"
            "battery" in s -> "battery"
            else -> null
        }
    }

    fun isAlarm(input: String) = "alarm" in input.lowercase() || "അലാറം" in input

    fun isSecret(s: String) =
        Regex("password|passcode|\\botp\\b|\\bpin\\b|cvv|card number|iqama|പാസ്‌വേഡ്", RegexOption.IGNORE_CASE).containsMatchIn(s) ||
            Regex("\\d{9,}").containsMatchIn(s)
}
