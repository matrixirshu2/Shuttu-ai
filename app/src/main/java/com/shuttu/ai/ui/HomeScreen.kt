package com.shuttu.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shuttu.ai.MainActivity
import com.shuttu.ai.character.Jarvis
import com.shuttu.ai.character.Mood
import com.shuttu.ai.voice.GeminiTts
import com.shuttu.ai.character.ShuttuCharacter
import com.shuttu.ai.character.glow
import com.shuttu.ai.data.Item
import com.shuttu.ai.data.Reminders
import java.text.DateFormat
import java.util.Date

private val JarvisScheme = darkColorScheme(
    primary = Jarvis.Cyan,
    onPrimary = Jarvis.Background,
    secondary = Jarvis.CyanBright,
    background = Jarvis.Background,
    surface = Jarvis.Panel,
    onSurface = Jarvis.Text,
    onBackground = Jarvis.Text,
    outline = Jarvis.PanelEdge
)

@Composable
fun HomeScreen(app: MainActivity) {
    var tab by rememberSaveable { mutableStateOf(0) }
    MaterialTheme(colorScheme = JarvisScheme) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Jarvis.Background, Color(0xFF0A1628), Jarvis.Background))
            )
        ) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 14.dp)) {
                Header(app)
                TabRow(
                    selectedTabIndex = tab,
                    containerColor = Color.Transparent,
                    contentColor = Jarvis.Cyan,
                    indicator = { positions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(positions[tab]),
                            color = Jarvis.Cyan
                        )
                    }
                ) {
                    listOf("SHUTTU", "LISTS", "SETTINGS").forEachIndexed { i, t ->
                        Tab(tab == i, { tab = i }, text = {
                            Text(t, letterSpacing = 2.sp, fontSize = 12.sp,
                                color = if (tab == i) Jarvis.CyanBright else Jarvis.Muted)
                        })
                    }
                }
                when (tab) {
                    0 -> Talk(app)
                    1 -> Lists(app)
                    else -> SettingsTab(app)
                }
            }
        }
    }
}

@Composable
private fun Header(app: MainActivity) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("SHUTTU AI", color = Jarvis.CyanBright, fontWeight = FontWeight.Bold,
                fontSize = 20.sp, letterSpacing = 4.sp)
            Text("JARVIS MODE · v0.10.0", color = Jarvis.Muted, fontSize = 10.sp, letterSpacing = 3.sp)
        }
        // Live mood status chip
        Row(
            Modifier.clip(RoundedCornerShape(50))
                .background(app.mood.glow().copy(alpha = 0.14f))
                .border(1.dp, app.mood.glow().copy(alpha = 0.7f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(app.mood.glow()))
            Spacer(Modifier.width(8.dp))
            Text(if (app.speaking) "SPEAKING" else app.mood.label,
                color = app.mood.glow(), fontSize = 11.sp, letterSpacing = 1.sp)
        }
    }
}

@Composable
private fun HudPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(18.dp))
            .background(Jarvis.Panel.copy(alpha = 0.72f))
            .border(1.dp, Jarvis.PanelEdge, RoundedCornerShape(18.dp))
            .padding(12.dp)
    ) { content() }
}

@Composable
private fun Talk(app: MainActivity) {
    var text by rememberSaveable { mutableStateOf("") }
    val state = rememberLazyListState()
    LaunchedEffect(app.chat.size) { if (app.chat.isNotEmpty()) state.animateScrollToItem(app.chat.size - 1) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        HudPanel(Modifier.fillMaxWidth().weight(1.15f)) {
            ShuttuCharacter(
                app.mood,
                Modifier.fillMaxSize().clickable { app.listen() },
                talking = app.speaking
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(Modifier.fillMaxWidth().weight(1f), state,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(app.chat) { (user, message) ->
                Row(Modifier.fillMaxWidth(),
                    horizontalArrangement = if (user) Arrangement.End else Arrangement.Start) {
                    Box(
                        Modifier.fillMaxWidth(0.86f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (user) Jarvis.Cyan.copy(alpha = 0.16f)
                                else Jarvis.Panel.copy(alpha = 0.9f)
                            )
                            .border(
                                1.dp,
                                if (user) Jarvis.Cyan.copy(alpha = 0.55f) else Jarvis.PanelEdge,
                                RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Column {
                            Text(if (user) "YOU" else "SHUTTU",
                                color = if (user) Jarvis.Cyan else app.mood.glow(),
                                fontSize = 9.sp, letterSpacing = 2.sp)
                            Text(message, color = Jarvis.Text, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                { app.listen() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Jarvis.Cyan, contentColor = Jarvis.Background)
            ) { Text("🎤 Talk", fontWeight = FontWeight.Bold) }
            OutlinedButton({ app.overlay(true) }) { Text("Float", color = Jarvis.CyanBright) }
            OutlinedButton({ app.overlay(false) }) { Text("Hide", color = Jarvis.CyanBright) }
        }
        app.pendingWhatsApp?.let { p ->
            AlertDialog(
                onDismissRequest = { app.cancelWhatsApp() },
                title = { Text("WhatsApp അയക്കണോ?") },
                text = { Text("To: ${p.contact}\nMessage: ${p.message}\n\nConfirm ചെയ്താൽ WhatsApp തുറക്കും; Send നിങ്ങൾ തന്നെ tap ചെയ്യണം.") },
                confirmButton = { TextButton({ app.confirmWhatsApp() }) { Text("Confirm — open WhatsApp") } },
                dismissButton = { TextButton({ app.cancelWhatsApp() }) { Text("Cancel") } }
            )
        }
        app.pendingSaveNote?.let {
            AlertDialog(
                onDismissRequest = { app.cancelSaveNote() },
                title = { Text("Product details note ആയി save ചെയ്യണോ?") },
                text = { Text("Lists tab-ലെ notes-ൽ save ചെയ്യും.") },
                confirmButton = { TextButton({ app.confirmSaveNote() }) { Text("Save note") } },
                dismissButton = { TextButton({ app.cancelSaveNote() }) { Text("വേണ്ട") } }
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                text, { text = it }, Modifier.weight(1f),
                placeholder = { Text("Shuttu, innu mood sheriyalla…", color = Jarvis.Muted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Jarvis.Cyan,
                    unfocusedBorderColor = Jarvis.PanelEdge,
                    focusedTextColor = Jarvis.Text,
                    unfocusedTextColor = Jarvis.Text,
                    cursorColor = Jarvis.Cyan
                ),
                shape = RoundedCornerShape(14.dp)
            )
            TextButton({ app.send(text); text = "" }) {
                Text("SEND", color = Jarvis.Cyan, letterSpacing = 2.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.padding(top = 16.dp, bottom = 6.dp), color = Jarvis.Cyan,
        fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun Lists(app: MainActivity) {
    var version by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<Pair<String, Item>?>(null) }
    val names = listOf("reminders", "tasks", "shopping", "notes", "memory")
    val data = remember(version) { names.map { it to app.store.list(it) } }
    val recorder = remember { com.shuttu.ai.voice.Recorder(app) }
    var recording by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { recorder.close() } }
    val voiceNotes = remember(version, recording) { if (recording) emptyList() else recorder.notes() }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Button(
                {
                    if (recording) { recorder.stop(); recording = false }
                    else if (app.hasMic()) recording = recorder.start()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (recording) Color(0xFFEF4444) else Jarvis.Cyan,
                    contentColor = Jarvis.Background)
            ) { Text(if (recording) "■ Stop recording" else "● Record voice note") }
        }
        items(voiceNotes) { file ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(DateFormat.getDateTimeInstance().format(Date(file.nameWithoutExtension.toLong())),
                    Modifier.weight(1f), color = Jarvis.Text)
                TextButton({ recorder.play(file) }) { Text("Play", color = Jarvis.Cyan) }
                TextButton({ file.delete(); version++ }) { Text("Delete", color = Jarvis.Muted) }
            }
        }
        data.forEach { (name, list) ->
            item { SectionTitle(name.uppercase()) }
            if (list.isEmpty()) item { Text("Empty", color = Jarvis.Muted) }
            items(list) { item ->
                HudPanel(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val time = if (item.time > 0) "\n" + DateFormat.getDateTimeInstance().format(Date(item.time)) else ""
                        Text(item.text + time,
                            Modifier.weight(1f).clickable { if (name != "reminders") editing = name to item },
                            color = Jarvis.Text)
                        TextButton({
                            if (name == "reminders") Reminders.cancel(app, item) else app.store.remove(name, item.id)
                            version++
                        }) { Text("Delete", color = Jarvis.Muted) }
                    }
                }
            }
        }
    }
    editing?.let { (name, item) ->
        var value by remember(item.id) { mutableStateOf(item.text) }
        AlertDialog(
            onDismissRequest = { editing = null },
            text = { OutlinedTextField(value, { value = it }) },
            confirmButton = {
                TextButton({
                    app.store.save(name, app.store.list(name).map { if (it.id == item.id) it.copy(text = value) else it })
                    editing = null
                    version++
                }) { Text("Save") }
            }
        )
    }
}

@Composable
private fun SettingsTab(app: MainActivity) {
    var key by remember { mutableStateOf("") }
    var gmail by remember { mutableStateOf("") }
    var gmailSaved by remember { mutableStateOf(app.store.gmailToken.isNotBlank()) }
    var saved by remember { mutableStateOf(app.store.apiKey.isNotBlank()) }
    var model by remember { mutableStateOf(app.store.model) }
    var memory by remember { mutableStateOf(app.store.memoryOn) }
    var ml by remember { mutableStateOf(app.store.malayalam) }
    var emotion by remember { mutableStateOf(app.store.voiceEmotion) }
    var cloudVoice by remember { mutableStateOf(app.store.cloudVoice) }
    var cloudVoiceName by remember { mutableStateOf(GeminiTts.sanitizeVoice(app.store.cloudVoiceName)) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Jarvis.Cyan, unfocusedBorderColor = Jarvis.PanelEdge,
        focusedTextColor = Jarvis.Text, unfocusedTextColor = Jarvis.Text,
        focusedLabelColor = Jarvis.Cyan, unfocusedLabelColor = Jarvis.Muted,
        cursorColor = Jarvis.Cyan
    )
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { SectionTitle("CLOUD VOICE") }
        item { Toggle("Cloud voice — Gemini emotional voice (off = phone TTS)", cloudVoice) {
            cloudVoice = it; app.store.cloudVoice = it } }
        item {
            Text("Uses your Gemini key (below) with a mood style prompt, so സന്തോഷം/സങ്കടം/ദേഷ്യം/വാശി sound real. " +
                "Needs internet; offline, no key or free quota finished ആയാൽ phone TTS automatic ആയി വരും. " +
                "Cloud voice free quota ഉപയോഗിക്കും — heavy use-ൽ limit തീരാം.",
                color = Jarvis.Muted)
        }
        item { Text("Voice:", color = Jarvis.Muted) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GeminiTts.VOICES.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (name, character) ->
                            val selected = name == cloudVoiceName
                            OutlinedButton(
                                { cloudVoiceName = name; app.store.cloudVoiceName = name },
                                Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) Jarvis.Cyan else Jarvis.Panel)
                            ) {
                                Text("$name\n$character",
                                    color = if (selected) Jarvis.Background else Jarvis.Text,
                                    fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
        item { SectionTitle("VOICE EMOTION") }
        item {
            Text("Emotion intensity: ${(emotion * 100).toInt()}% — pitch, speed and volume change with Shuttu's mood.",
                color = Jarvis.Text)
        }
        item {
            Slider(
                value = emotion,
                onValueChange = { emotion = it; app.store.voiceEmotion = it },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = Jarvis.Cyan, activeTrackColor = Jarvis.Cyan,
                    inactiveTrackColor = Jarvis.PanelEdge)
            )
        }
        item { Text("Tap to hear each emotion:", color = Jarvis.Muted) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    listOf(Mood.HAPPY to "😊 സന്തോഷം", Mood.LAUGHING to "😂 ചിരി",
                        Mood.EXCITED to "🤩 Excited", Mood.SURPRISED to "😲 അത്ഭുതം"),
                    listOf(Mood.SAD to "🥲 സങ്കടം", Mood.ANGRY to "😡 ദേഷ്യം",
                        Mood.STUBBORN to "😤 വാശി", Mood.CALM to "😌 ശാന്തം")
                ).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (mood, label) ->
                            OutlinedButton(
                                { app.previewEmotion(mood) },
                                Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) { Text(label, color = mood.glow(), fontSize = 12.sp) }
                        }
                    }
                }
            }
        }
        item { SectionTitle("AI BRAIN") }
        item { Text(if (saved) "AI key: saved ✅" else "AI key: not set (offline commands only)", color = Jarvis.Text) }
        item { OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text("Gemini API key") },
            visualTransformation = PasswordVisualTransformation(), colors = fieldColors) }
        item {
            Row {
                Button({ if (key.isNotBlank()) { app.store.apiKey = key; key = ""; saved = true } },
                    colors = ButtonDefaults.buttonColors(containerColor = Jarvis.Cyan, contentColor = Jarvis.Background)
                ) { Text("Save key") }
                TextButton({ app.store.apiKey = ""; saved = false }) { Text("Remove", color = Jarvis.Muted) }
            }
        }
        item { SectionTitle("MAIL") }
        item { Text(if (gmailSaved) "Gmail token: saved ✅ (ഏകദേശം 1 മണിക്കൂർ validity)" else "Gmail token: not set (mail summary-ക്ക് വേണം)", color = Jarvis.Text) }
        item { OutlinedTextField(gmail, { gmail = it }, Modifier.fillMaxWidth(), label = { Text("Gmail OAuth token (gmail.readonly)") },
            visualTransformation = PasswordVisualTransformation(), colors = fieldColors) }
        item {
            Row {
                Button({ if (gmail.isNotBlank()) { app.store.gmailToken = gmail; gmail = ""; gmailSaved = true } },
                    colors = ButtonDefaults.buttonColors(containerColor = Jarvis.Cyan, contentColor = Jarvis.Background)
                ) { Text("Save token") }
                TextButton({ app.store.gmailToken = ""; gmailSaved = false }) { Text("Remove", color = Jarvis.Muted) }
            }
        }
        item { Text("Token: developers.google.com/oauthplayground → Gmail API v1 → gmail.readonly → authorize → Exchange authorization code for tokens → Access token copy ചെയ്യൂ. Token ആരുമായും share ചെയ്യരുത്; ഏകദേശം 1 മണിക്കൂറിൽ expire ആവും, അപ്പോൾ പുതിയത് paste ചെയ്യണം.", color = Jarvis.Muted) }
        item { OutlinedTextField(model, { model = it; app.store.model = it }, Modifier.fillMaxWidth(),
            label = { Text("Model") }, colors = fieldColors) }
        item { Toggle("Listen in Malayalam (off = English)", ml) { ml = it; app.store.malayalam = it } }
        item { Toggle("Memory", memory) { memory = it; app.store.memoryOn = it } }
        item { SectionTitle("WAKE WORD") }
        item { Text("Hey Shuttu wake word (uses the mic continuously and more battery)", color = Jarvis.Text) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ app.wake(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = Jarvis.Cyan, contentColor = Jarvis.Background)
                ) { Text("Start") }
                OutlinedButton({ app.wake(false) }) { Text("Stop", color = Jarvis.CyanBright) }
            }
        }
        item { OutlinedButton({ app.clearHistory() }) { Text("Clear conversation history", color = Jarvis.CyanBright) } }
        item { OutlinedButton({ app.appSettings() }) { Text("Permissions", color = Jarvis.CyanBright) } }
        item {
            Text("Privacy: the microphone is used after you tap, or continuously on-device while the wake word is on. With an AI key, your messages, memory and lists are sent to Google to answer you.\n\nSHUTTU AI 0.10.0 · Jarvis mode",
                color = Jarvis.Muted)
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Jarvis.Text)
        Switch(on, change, colors = SwitchDefaults.colors(
            checkedThumbColor = Jarvis.Background, checkedTrackColor = Jarvis.Cyan,
            uncheckedThumbColor = Jarvis.Muted, uncheckedTrackColor = Jarvis.PanelEdge))
    }
}
