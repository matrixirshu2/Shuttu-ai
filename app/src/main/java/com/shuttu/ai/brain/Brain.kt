package com.shuttu.ai.brain

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.shuttu.ai.character.Mood
import com.shuttu.ai.data.Reminders
import com.shuttu.ai.data.Store
import com.shuttu.ai.overlay.OverlayService
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Answer(
    val text: String,
    val mood: Mood = Mood.HAPPY,
    val emotion: Emotion = Emotion.of(mood),
    val action: String = "none",
    val succeeded: Boolean = true
) {
    val voiceStyle get() = emotion.voiceStyle
}

class Brain(private val context: Context, private val onStage: (Mood) -> Unit = {}) {
    private val store = Store(context)

    private fun stamp(t: Long) = SimpleDateFormat("EEE d MMM, h:mm a", Locale.ENGLISH).format(Date(t))

    private suspend fun stage(mood: Mood) = withContext(Dispatchers.Main) {
        onStage(mood)
        OverlayService.instance?.perform(mood)
        delay(if (mood == Mood.RUNNING) 700L else if (mood == Mood.TASK_DONE) 0L else 450L)
    }

    private suspend fun open(name: String): Answer {
        val pm = context.packageManager
        val intent = if (name == "settings") Intent(Settings.ACTION_SETTINGS) else {
            val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            val i = AppMatcher.find(name, apps.map { it.loadLabel(pm).toString() })
            i?.let { pm.getLaunchIntentForPackage(apps[it].activityInfo.packageName) }
                ?: return Answer("I couldn't find $name on this phone.", Mood.SAD, action = "open_app", succeeded = false)
        }
        val ok = launchWithAnimation({ stage(it) }) {
            runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        }
        if (!ok) return Answer("Android didn't let me open $name.", Mood.SAD, action = "open_app", succeeded = false)
        store.prefs.edit().putInt("use:$name", store.prefs.getInt("use:$name", 0) + 1).apply()
        return Answer("ശരി! Opening $name.", Mood.TASK_DONE, action = "open_app")
    }

    private fun remind(text: String, time: Long): Answer {
        Reminders.add(context, text, time)
        return Answer("Reminder set: ${stamp(time)}", Mood.TASK_DONE)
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
        .sortedByDescending { it.value as Int }.take(5).joinToString { it.key.removePrefix("use:") }

    /** Commands that work without internet. Returns null for general talk. */
    private suspend fun local(input: String): Answer? {
        val s = input.trim()
        val low = s.lowercase()
        Commands.control(s)?.let { return control(it) }
        Commands.appName(s)?.let { return open(it) }
        if ("remind" in low || "ഓർമ്മിപ്പിക്ക" in s) {
            return Commands.reminderTime(s)?.let { remind(s, it) }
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
        local(input) ?: if (store.apiKey.isBlank() || !connected()) offline(input) else
            runCatching { online(input, history) }.getOrElse {
                Answer("Online AI failed (${it.message}). Offline commands still work.", Mood.SAD)
            }
    }

    private fun offline(input: String): Answer {
        val s = input.lowercase()
        return when {
            listOf("sad", "mood sheriyalla", "vishamam", "വിഷമം").any { it in s } ->
                Answer("അയ്യോ! എന്തുപറ്റി? പറയൂ, ഞാൻ കേൾക്കാം.", Mood.SAD)
            listOf("happy", "santhosham", "സന്തോഷം").any { it in s } -> Answer("അടിപൊളി! 🎉", Mood.LAUGHING)
            listOf("hi", "hello", "hey", "ഹായ്").any { s.startsWith(it) } ->
                Answer("ഹായ്! എന്താണ് ഞാൻ ചെയ്തുതരേണ്ടത്?", Mood.HAPPY)
            else -> Answer("Add your AI key in Settings for chat. Offline: open app, remind, remember, note, task, buy.", Mood.THINKING)
        }
    }

    private suspend fun online(input: String, history: List<Pair<Boolean, String>>): Answer {
        val memory = if (store.memoryOn) store.list("memory").joinToString("; ") { it.text } else ""
        val lists = listOf("reminders", "tasks", "shopping", "notes").joinToString("\n") { n ->
            "$n: " + store.list(n).joinToString("; ") { if (it.time > 0) "${it.text} @ ${stamp(it.time)}" else it.text }
        }
        val now = SimpleDateFormat("yyyy-MM-dd'T'HH:mm EEEE", Locale.ENGLISH).format(Date())
        val system = """You are Shuttu, a cute, friendly AI helper in an Android app. You are an AI; never claim human feelings.
Reply briefly in the user's language (Malayalam, Manglish or English). Emotions you read are guesses.
Now: $now. User memory: $memory
Frequently opened apps: ${if (store.memoryOn) frequent() else ""}
$lists
Answer ONLY with JSON: {"reply":"..","emotion":"one of ${Emotion.entries.joinToString()}","action":"none|play_music|whatsapp|research|control|open_app|reminder|note|task|shopping|memory","contact":"WhatsApp contact name as likely saved on the phone","value":"for play_music a specific song search; for whatsapp the message text; for research the question; else app name in English, the text to save, or for control: home","time":"yyyy-MM-ddTHH:mm for reminder"}
Use an action only when the user's latest message asks for it. To play any song or video use play_music, not open_app; pick a good song if none is named.
For a WhatsApp message use whatsapp; the user presses Send, so never say it was sent. Use research for facts that need looking up.
You cannot pay or delete."""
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
        val emotion = Emotion.parse(j.optString("emotion"))
        val value = j.optString("value")
        val done = when (j.optString("action")) {
            "control" -> control(value)
            "play_music" -> task("play_music", Tasks(context).play(value))
            "whatsapp" -> task("whatsapp", Tasks(context).whatsapp(j.optString("contact"), value))
            "research" -> research(value)
            "open_app" -> open(value.lowercase())
            "reminder" -> runCatching {
                remind(value, SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.ENGLISH).parse(j.getString("time"))!!.time)
            }.getOrDefault(Answer("I didn't get the time. Please say it again.", Mood.THINKING))
            "note" -> keep("notes", value)
            "task" -> keep("tasks", value)
            "shopping" -> keep("shopping", value)
            "memory" -> keep("memory", value)
            else -> null
        }
        return if (done == null) Answer(j.getString("reply"), emotion.mood, emotion)
        else if (done.action in listOf("research", "whatsapp", "play_music")) done
        else done.copy(text = if (done.succeeded) j.getString("reply") + "\n" + done.text else done.text)
    }

    /** Tries the chosen model, then backups, when a server is busy or slow. */
    private fun task(action: String, result: String?) =
        if (result != null) Answer(result, Mood.TASK_DONE, action = action)
        else Answer("Ath cheyyan pattiyilla. App install cheythittundo?", Mood.SAD, action = action, succeeded = false)

    /** A second request with Google Search switched on. */
    private fun research(question: String): Answer = runCatching {
        fun parts(text: String) = JSONArray().put(JSONObject().put("text", text))
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", parts("Answer briefly in the language of the question. Plain text.")))
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts(question))))
            .put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
        val out = JSONObject(request(body.toString())).getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts")
        val text = (0 until out.length()).joinToString("") { out.getJSONObject(it).optString("text") }
        require(text.isNotBlank())
        Answer(text, Mood.HAPPY, action = "research")
    }.getOrElse {
        Answer("Research cheyyan pattiyilla: ${it.message}", Mood.SAD, action = "research", succeeded = false)
    }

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
