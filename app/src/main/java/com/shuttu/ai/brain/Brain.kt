package com.shuttu.ai.brain

import android.content.Context
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import java.net.URLEncoder
import java.util.Calendar
import com.shuttu.ai.character.EmotionDetector
import com.shuttu.ai.character.Mood
import com.shuttu.ai.data.Reminders
import com.shuttu.ai.data.Store
import com.shuttu.ai.overlay.OverlayService
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PendingWhatsApp(val contact: String, val message: String, val phone: String?)
data class Answer(val text: String, val mood: Mood = Mood.HAPPY, val pendingWhatsApp: PendingWhatsApp? = null, val pendingSaveNote: String? = null)

class Brain(private val context: Context) {
    private val store = Store(context)

    private fun stamp(t: Long) = SimpleDateFormat("EEE d MMM, h:mm a", Locale.ENGLISH).format(Date(t))

    private fun open(name: String): Answer {
        val known = mapOf(
            "whatsapp" to "com.whatsapp", "youtube" to "com.google.android.youtube",
            "chrome" to "com.android.chrome", "instagram" to "com.instagram.android",
            "gmail" to "com.google.android.gm", "maps" to "com.google.android.apps.maps",
            "telegram" to "org.telegram.messenger", "facebook" to "com.facebook.katana",
            "spotify" to "com.spotify.music", "camera" to "com.android.camera2",
            "photos" to "com.google.android.apps.photos", "gallery" to "com.google.android.apps.photos",
            "clock" to "com.google.android.deskclock", "calculator" to "com.google.android.calculator"
        )
        val pm = context.packageManager
        val intent = when (name) {
            "settings" -> Intent(Settings.ACTION_SETTINGS)
            "wifi" -> Intent(Settings.ACTION_WIFI_SETTINGS)
            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "battery" -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            else -> known[name]?.let { pm.getLaunchIntentForPackage(it) } ?: run {
                val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                fun label(i: Int) = apps[i].loadLabel(pm).toString().lowercase()
                val i = apps.indices.firstOrNull { label(it) == name }
                    ?: apps.indices.firstOrNull { label(it).startsWith(name) }
                    ?: apps.indices.firstOrNull { name.length > 2 && name in label(it) }
                    ?: return Answer("\"$name\" ഈ ഫോണിൽ കണ്ടില്ല. I couldn't find that app.", Mood.SAD)
                pm.getLaunchIntentForPackage(apps[i].activityInfo.packageName)
                    ?: return Answer("I can't open $name.", Mood.SAD)
            }
        }
        store.prefs.edit().putInt("use:$name", store.prefs.getInt("use:$name", 0) + 1).apply()
        android.os.Handler(android.os.Looper.getMainLooper()).post { OverlayService.instance?.run() }
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Answer("ശരി! Opening $name.", Mood.TASK_DONE)
        }.getOrDefault(Answer("Android didn't let me open $name.", Mood.SAD))
    }

    /** Opens YouTube search results. Android gives no playback confirmation, so we never claim it is playing. */
    fun youtube(query: String): Answer {
        if (query.isBlank()) return Answer("ഏത് പാട്ട്? Which song should I search on YouTube?", Mood.THINKING)
        val url = "https://www.youtube.com/results?search_query=" + URLEncoder.encode(query, "UTF-8")
        val app = Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage("com.google.android.youtube")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val opened = runCatching { context.startActivity(app); true }.getOrDefault(false) ||
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }
                .getOrDefault(false)
        return if (opened) Answer("YouTube-ൽ \"$query\" search തുറന്നു. Playback തുടങ്ങിയോ എന്ന് Android എനിക്ക് verify ചെയ്യാൻ പറ്റില്ല — video tap ചെയ്ത് play ചെയ്യൂ.", Mood.TASK_DONE)
        else Answer("YouTube തുറക്കാൻ പറ്റിയില്ല.", Mood.SAD)
    }

    private fun findPhone(contact: String): String? {
        if (contact.isBlank()) return null
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        return runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
                arrayOf("%$contact%"), null
            )?.use { c -> if (c.moveToFirst()) c.getString(0)?.filter { it.isDigit() || it == '+' } else null }
        }.getOrNull()
    }

    /** Prepares a draft only. The UI must get the user's confirmation; WhatsApp still needs their Send tap. */
    fun whatsappDraft(contact: String, message: String): Answer {
        if (contact.isBlank() || message.isBlank())
            return Answer("ആർക്കാണ്, എന്ത് message? Example: WhatsApp to Amma: ഞാൻ വരുന്നു", Mood.THINKING)
        val phone = findPhone(contact)
        val note = if (phone != null) "Contact കണ്ടെത്തി." else
            "Contact number കിട്ടിയില്ല (Contacts permission ഇല്ലെങ്കിൽ Permissions-ൽ allow ചെയ്യൂ); WhatsApp-ൽ contact select ചെയ്യാം."
        return Answer("WhatsApp draft ready — അയക്കണോ?\nTo: $contact\nMessage: $message\n$note\nഞാൻ auto-send ചെയ്യില്ല.",
            Mood.THINKING, PendingWhatsApp(contact, message, phone))
    }

    fun openWhatsApp(p: PendingWhatsApp): Answer {
        val intent = if (!p.phone.isNullOrBlank()) {
            val digits = p.phone.filter { it.isDigit() }
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=" + URLEncoder.encode(p.message, "UTF-8")))
        } else Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, p.message).setPackage("com.whatsapp")
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Answer("WhatsApp തുറന്നു, message ready. Send നിങ്ങൾ തന്നെ tap ചെയ്യൂ — ഞാൻ അയച്ചിട്ടില്ല.", Mood.TASK_DONE)
        }.getOrDefault(Answer("WhatsApp തുറക്കാൻ പറ്റിയില്ല. Install ചെയ്തിട്ടുണ്ടോ എന്ന് നോക്കൂ.", Mood.SAD))
    }

    private fun alarm(time: Long): Answer {
        val cal = Calendar.getInstance().apply { timeInMillis = time }
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, cal.get(Calendar.HOUR_OF_DAY))
            .putExtra(AlarmClock.EXTRA_MINUTES, cal.get(Calendar.MINUTE))
            .putExtra(AlarmClock.EXTRA_MESSAGE, "Shuttu alarm")
            .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            Answer("Clock app-ൽ alarm ${stamp(time)} ready. അവിടെ Save/confirm ചെയ്യൂ.", Mood.TASK_DONE)
        }.getOrDefault(Answer("Clock app തുറക്കാൻ പറ്റിയില്ല. Reminder ആയി set ചെയ്യാം: 'remind me at …'", Mood.SAD))
    }

    private fun remind(text: String, time: Long): Answer {
        val exact = Reminders.add(context, text, time)
        val note = if (exact) "" else "\nExact alarm permission ഇല്ല, സമയം അല്പം മാറാം. Settings > Apps > SHUTTU > Alarms & reminders allow ചെയ്യൂ."
        return Answer("Reminder save ചെയ്തു ✅ ${stamp(time)}$note", Mood.TASK_DONE)
    }

    private fun keep(list: String, value: String): Answer {
        if (value.isBlank()) return Answer("What should I save?", Mood.THINKING)
        if (Commands.isSecret(value)) return Answer("Passwords and ID numbers I won't save.", Mood.SURPRISED)
        if (list == "memory" && !store.memoryOn) return Answer("Memory is turned off in Settings.", Mood.IDLE)
        store.add(list, value)
        return Answer("Saved to $list ✅", Mood.TASK_DONE)
    }

    /** Only "home" is possible without the accessibility permission. */
    private fun control(action: String): Answer {
        if (action != "home") return Answer("This version can't press buttons for you.", Mood.SAD)
        context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return Answer("Done ✅", Mood.TASK_DONE)
    }

    private fun connected(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        return cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    private fun frequent() = store.prefs.all.entries.filter { it.key.startsWith("use:") }
        .sortedByDescending { (it.value as? Int) ?: 0 }.take(5).joinToString { it.key.removePrefix("use:") }

    /** Commands that work without internet. Returns null for general talk. */
    private fun local(input: String): Answer? {
        val s = input.trim()
        val low = s.lowercase()
        Commands.whatsapp(s)?.let { return whatsappDraft(it.contact, it.message) }
        Commands.youtubeQuery(s)?.let { return youtube(it) }
        Commands.settingsScreen(s)?.let { return open(it) }
        Commands.control(s)?.let { return control(it) }
        Commands.appName(s)?.let { return open(it) }
        if (Commands.isAlarm(s)) {
            return Commands.reminderTime(s)?.let { alarm(it) }
                ?: Answer("ഏത് സമയം? Example: alarm at 8 am", Mood.THINKING)
        }
        if ("remind" in low || "ഓർമ്മിപ്പിക്ക" in s) {
            return Commands.reminderTime(s)?.let { if (Commands.isAlarm(s)) alarm(it) else remind(s, it) }
                ?: if (store.apiKey.isBlank()) Answer("When? Try: remind me in 10 minutes to call.", Mood.THINKING) else null
        }
        fun after(prefix: String) = if (low.startsWith(prefix)) s.substring(prefix.length).trim() else null
        after("remember ")?.let { return keep("memory", it) }
        after("note ")?.let { return keep("notes", it) }
        after("task ")?.let { return keep("tasks", it) }
        after("buy ")?.let { return keep("shopping", it) }
        return null
    }

    suspend fun reply(input: String, history: List<Pair<Boolean, String>>): Answer = withContext(Dispatchers.IO) {
        if (Commands.isMailCheck(input))
            return@withContext runCatching { mailCheck() }.getOrElse { Answer("Mail check failed (${it.message}).", Mood.SAD) }
        Commands.productQuery(input)?.let { topic ->
            if (topic.isBlank()) return@withContext Answer("ഏത് product ആണ് research ചെയ്യേണ്ടത്?", Mood.THINKING)
            if (store.apiKey.isBlank() || !connected())
                return@withContext Answer("Product research-ന് internet-um Settings-ൽ AI key-um വേണം.", Mood.SAD)
            return@withContext runCatching { research(topic, product = true) }.getOrElse {
                Answer("Product research failed (${it.message}).", Mood.SAD)
            }
        }
        Commands.researchQuery(input)?.let { topic ->
            if (topic.isBlank()) return@withContext Answer("എന്തിനെക്കുറിച്ച് research ചെയ്യണം?", Mood.THINKING)
            if (store.apiKey.isBlank() || !connected())
                return@withContext Answer("Web research-ന് internet-um Settings-ൽ AI key-um വേണം.", Mood.SAD)
            return@withContext runCatching { research(topic) }.getOrElse {
                Answer("Research failed (${it.message}).", Mood.SAD)
            }
        }
        local(input) ?: if (store.apiKey.isBlank() || !connected()) offline(input) else
            runCatching { online(input, history) }.getOrElse {
                Answer("Online AI failed (${it.message}). Offline commands still work.", Mood.SAD)
            }
    }

    private fun offline(input: String): Answer {
        val s = input.lowercase()
        // Emotion first: comfort sadness, calm anger, celebrate happiness.
        when (EmotionDetector.detect(input)) {
            Mood.SAD -> return Answer("അയ്യോ... എന്തുപറ്റി? സങ്കടപ്പെടണ്ട, ഞാൻ ഇവിടെയുണ്ട്. പറയൂ, ഞാൻ കേൾക്കാം.", Mood.CALM)
            Mood.ANGRY -> return Answer("ശാന്തമാവൂ... ദേഷ്യം വരുന്നത് മനസ്സിലാവും. ഒരു deep breath എടുക്കൂ, എന്നിട്ട് എന്താ പ്രശ്നം എന്ന് പറയൂ, നമുക്ക് പരിഹരിക്കാം.", Mood.CALM)
            Mood.STUBBORN -> return Answer("ഹും! വാശിയാണോ? എന്നാലും ഞാൻ വിടില്ല കേട്ടോ 😤 പറയൂ, എന്താ വേണ്ടത്?", Mood.STUBBORN)
            Mood.EXCITED -> return Answer("അടിപൊളി!! 🎉 എന്താ സംഭവം, പറയൂ പറയൂ!", Mood.EXCITED)
            Mood.LAUGHING, Mood.HAPPY -> return Answer("ഹഹാ, സന്തോഷം കാണുമ്പോൾ എനിക്കും സന്തോഷം! 🎉", Mood.LAUGHING)
            Mood.SURPRISED -> return Answer("അയ്യോ, സത്യമോ?! 😲 എന്താ ഉണ്ടായത്?", Mood.SURPRISED)
            Mood.CALM -> return Answer("ശാന്തമായിരിക്കൂ... ഞാൻ കൂടെയുണ്ട്.", Mood.CALM)
            else -> {}
        }
        return when {
            listOf("hi", "hello", "hey", "ഹായ്").any { s.startsWith(it) } ->
                Answer("ഹായ്! എന്താണ് ഞാൻ ചെയ്തുതരേണ്ടത്?", Mood.HAPPY)
            listOf("deshyam undo", "vashi undo", "emotion undo").any { it in s } ->
                Answer("ഉണ്ടല്ലോ! സന്തോഷം, സങ്കടം, ദേഷ്യം, വാശി — എല്ലാം ഉണ്ട്. Settings-ൽ emotion test ചെയ്ത് കേൾക്കാം.", Mood.EXCITED)
            else -> Answer("Add your AI key in Settings for chat. Offline: open app, remind, remember, note, task, buy.", Mood.THINKING)
        }
    }

    private fun online(input: String, history: List<Pair<Boolean, String>>): Answer {
        val memory = if (store.memoryOn) store.list("memory").joinToString("; ") { it.text } else ""
        val lists = listOf("reminders", "tasks", "shopping", "notes").joinToString("\n") { n ->
            "$n: " + store.list(n).joinToString("; ") { if (it.time > 0) "${it.text} @ ${stamp(it.time)}" else it.text }
        }
        val now = SimpleDateFormat("yyyy-MM-dd'T'HH:mm EEEE", Locale.ENGLISH).format(Date())
        val system = """You are Shuttu, a friendly Jarvis-style AI companion living in the user's Android phone. You are an AI; never claim human feelings, never manipulate the user or create emotional dependency.
Reply briefly in the user's language (Malayalam, Manglish or English), warm and natural like a close friend, with real emotional colour: santhosham (joy), sankadam (gentle sadness), deshyam (playful mock-anger only — never insult, threaten or shout at the user), vashi (playful stubborn teasing, then still help), excitement, calm comfort.
Read the user's emotion as a guess, never as certain fact. If the user sounds sad, be gentle and supportive (mood CALM or SAD). If the user is angry, stay calm and de-escalate (mood CALM), never angry back. If happy or excited, celebrate with them (mood HAPPY, LAUGHING or EXCITED). Playful ANGRY or STUBBORN is only for joking/teasing moments, and always ends friendly.
The mood field MUST match the emotion of your reply text, because it drives Shuttu's face, orb colour and voice pitch/speed.
Now: $now. User memory: $memory
Frequently opened apps: ${if (store.memoryOn) frequent() else ""}
$lists
Answer ONLY with JSON: {"reply":"..","mood":"one of ${Mood.entries.joinToString()}","action":"none|control|open_app|youtube_search|whatsapp|mail_check|product_research|reminder|note|task|shopping|memory","value":"app name in English, YouTube search query, text to save, or for control: home","contact":"WhatsApp contact name only for whatsapp action","time":"yyyy-MM-ddTHH:mm for reminder"}
Use an action only when the user's latest message explicitly asks for it. General questions: action none and answer the question directly; do NOT open an app instead of answering.
For mail_check value is empty. For product_research value is the product name. For youtube_search, value is the song/video query. For whatsapp, value is the message and contact is the person; it only prepares a draft for user confirmation, never sends. You cannot pay or delete."""
        fun turn(user: Boolean, text: String) = JSONObject()
            .put("role", if (user) "user" else "model")
            .put("parts", JSONArray().put(JSONObject().put("text", text)))
        val contents = JSONArray()
        history.takeLast(8).forEach { contents.put(turn(it.first, it.second)) }
        contents.put(turn(true, input))
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json"))

        val response = request(body.toString())
        val parts = JSONObject(response)
            .getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
        val raw = (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") }
        val j = JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
        val mood = Mood.fromTag(j.optString("mood"))
            ?: EmotionDetector.detect(j.optString("reply"))
            ?: EmotionDetector.replyMoodFor(EmotionDetector.detect(input))
        val value = j.optString("value")
        val done = when (j.optString("action")) {
            "control" -> control(value)
            "open_app" -> open(value.lowercase())
            "youtube_search" -> youtube(value)
            "whatsapp" -> whatsappDraft(j.optString("contact"), value)
            "mail_check" -> mailCheck()
            "product_research" -> if (value.isBlank()) Answer("ഏത് product?", Mood.THINKING) else research(value, product = true)
            "reminder" -> runCatching {
                remind(value, SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.ENGLISH).parse(j.getString("time"))!!.time)
            }.getOrDefault(Answer("I didn't get the time. Please say it again.", Mood.THINKING))
            "note" -> keep("notes", value)
            "task" -> keep("tasks", value)
            "shopping" -> keep("shopping", value)
            "memory" -> keep("memory", value)
            else -> null
        }
        return if (done == null) Answer(j.getString("reply"), mood)
        else Answer(j.getString("reply") + "\n" + done.text, done.mood, done.pendingWhatsApp, done.pendingSaveNote)
    }


    fun openGmail(): Boolean {
        val app = context.packageManager.getLaunchIntentForPackage("com.google.android.gm")
        val intent = app ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://mail.google.com"))
        return runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
    }

    private fun gmailGet(path: String): Pair<Int, String> {
        val con = URL("https://gmail.googleapis.com/gmail/v1/users/me/$path").openConnection() as HttpURLConnection
        try {
            con.connectTimeout = 15_000; con.readTimeout = 30_000
            con.setRequestProperty("Authorization", "Bearer " + store.gmailToken)
            val code = con.responseCode
            val body = (if (code == 200) con.inputStream else con.errorStream)?.bufferedReader()?.readText() ?: ""
            return code to body
        } finally { con.disconnect() }
    }

    /** Today's mail via Gmail REST with the user-pasted OAuth token; falls back to opening Gmail. */
    private fun mailCheck(): Answer {
        if (store.gmailToken.isBlank()) {
            openGmail()
            return Answer("Gmail തുറന്നു. ഇവിടെ mail summary വേണമെങ്കിൽ Settings-ൽ Gmail token paste ചെയ്യൂ " +
                "(OAuth Playground-ൽ gmail.readonly scope; token ഏകദേശം 1 മണിക്കൂർ മാത്രം valid ആണ്).", Mood.THINKING)
        }
        if (!connected()) return Answer("Mail check-ന് internet വേണം.", Mood.SAD)
        val (code, body) = gmailGet("messages?maxResults=10&q=" + URLEncoder.encode("newer_than:1d", "UTF-8"))
        if (code == 401 || code == 403) {
            openGmail()
            return Answer("Gmail token expire ആയി (ഏകദേശം 1 മണിക്കൂർ validity). Gmail തുറന്നു; Settings-ൽ പുതിയ token paste ചെയ്താൽ summary തരാം.", Mood.SAD)
        }
        if (code != 200) return Answer("Gmail check failed (HTTP $code). Gmail app തുറന്ന് നോക്കൂ.", Mood.SAD)
        val messages = JSONObject(body).optJSONArray("messages")
        if (messages == null || messages.length() == 0)
            return Answer("ഇന്ന് പുതിയ mail ഒന്നും കണ്ടില്ല. No mail in the last 24 hours.", Mood.HAPPY)
        val lines = mutableListOf<String>()
        for (i in 0 until messages.length()) {
            val id = messages.getJSONObject(i).getString("id")
            val (c2, b2) = gmailGet("messages/$id?format=metadata&metadataHeaders=From&metadataHeaders=Subject")
            if (c2 != 200) continue
            val m = JSONObject(b2)
            val headers = m.optJSONObject("payload")?.optJSONArray("headers")
            var from = ""; var subject = ""
            if (headers != null) for (h in 0 until headers.length()) {
                val name = headers.getJSONObject(h).optString("name")
                if (name.equals("From", true)) from = headers.getJSONObject(h).optString("value")
                if (name.equals("Subject", true)) subject = headers.getJSONObject(h).optString("value")
            }
            val whenText = m.optLong("internalDate").takeIf { it > 0 }?.let { stamp(it) } ?: ""
            lines += "• $subject — $from $whenText\n  " + m.optString("snippet").take(140)
        }
        if (lines.isEmpty()) return Answer("Mail list കിട്ടി, പക്ഷേ details വായിക്കാൻ പറ്റിയില്ല.", Mood.SAD)
        val list = lines.joinToString("\n")
        if (store.apiKey.isBlank()) return Answer("ഇന്നത്തെ mail (${lines.size}):\n$list", Mood.HAPPY)
        val summary = runCatching {
            val prompt = "Summarise these emails briefly in Malayalam/Manglish, most important first. " +
                "Do not invent anything beyond the list:\n$list"
            val req = JSONObject().put("contents", JSONArray().put(JSONObject().put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            val parts = JSONObject(request(req.toString())).getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts")
            (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") }.trim()
        }.getOrDefault("")
        return Answer(if (summary.isBlank()) "ഇന്നത്തെ mail (${lines.size}):\n$list"
            else "ഇന്നത്തെ mail summary:\n$summary\n\n$list", Mood.HAPPY)
    }

    /** Gemini with Google Search grounding; sources come from grounding metadata, never invented. */
    private fun research(topic: String, product: Boolean = false): Answer {
        val prompt = if (product)
            "Research this product using web search: $topic\n" +
            "Check multiple sources. Reply in Malayalam/Manglish unless the topic is clearly English. Use these headings: " +
            "Product, Price (with currency and where seen; say prices change and may differ by country), Key features, Pros, Cons, Alternatives, Verdict. " +
            "Do not invent prices, specs, sources or URLs; if a price is not found, say so. Sources are added by the app."
        else "Research this topic using web search: $topic\n" +
            "Check multiple sources. Reply in the user's language if clear from the topic, else Malayalam/Manglish. " +
            "Give a short summary with key facts. Do not invent sources or URLs; sources are added by the app."
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
        val root = JSONObject(request(body.toString()))
        val candidate = root.getJSONArray("candidates").getJSONObject(0)
        val parts = candidate.getJSONObject("content").getJSONArray("parts")
        val text = (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") }.trim()
        val sources = mutableListOf<String>()
        val chunks = candidate.optJSONObject("groundingMetadata")?.optJSONArray("groundingChunks")
        if (chunks != null) for (i in 0 until chunks.length()) {
            val web = chunks.getJSONObject(i).optJSONObject("web") ?: continue
            val uri = web.optString("uri"); val title = web.optString("title")
            if (uri.isNotBlank()) sources += if (title.isNotBlank()) "$title — $uri" else uri
        }
        val tail = if (sources.isEmpty()) "\n\nSources: grounding sources കിട്ടിയില്ല, അതുകൊണ്ട് live facts verify ചെയ്തതായി കരുതരുത്."
            else "\n\nSources:\n" + sources.distinct().take(6).joinToString("\n") { "• $it" }
        val full = text + tail
        return Answer(full, Mood.CALM,
            pendingSaveNote = if (product) ("Product research: $topic\n" + full).take(4000) else null)
    }

    /** Tries the chosen model, then backups, when a server is busy or slow. */
    private fun request(body: String): String {
        var problem = "no answer"
        for (model in listOf(store.model, "gemini-3.5-flash-lite", "gemini-3.6-flash", "gemini-3.5-flash-lite").distinct()) {
            val con = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
                .openConnection() as HttpURLConnection
            try {
                con.requestMethod = "POST"
                con.connectTimeout = 15_000
                con.readTimeout = 30_000
                con.doOutput = true
                con.setRequestProperty("Content-Type", "application/json")
                con.setRequestProperty("x-goog-api-key", store.apiKey)
                con.outputStream.use { it.write(body.toByteArray()) }
                val code = con.responseCode
                if (code == 200) return con.inputStream.bufferedReader().readText()
                problem = when (code) {
                    429 -> "free limit reached, wait a minute"
                    500, 503 -> "Google's AI is busy, try again"
                    400, 401, 403 -> "check your API key"
                    404 -> "model not found"
                    else -> "HTTP $code"
                }
                if (code in listOf(400, 401, 403)) break
            } catch (e: java.io.IOException) {
                problem = "slow or no internet"
            } finally {
                con.disconnect()
            }
        }
        error(problem)
    }
}
