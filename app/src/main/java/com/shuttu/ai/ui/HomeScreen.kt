package com.shuttu.ai.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.shuttu.ai.MainActivity
import com.shuttu.ai.character.ShuttuCharacter
import com.shuttu.ai.data.Item
import com.shuttu.ai.data.Reminders
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeScreen(app: MainActivity) {
    var tab by rememberSaveable { mutableStateOf(0) }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 12.dp)) {
                TabRow(tab) {
                    listOf("Shuttu", "Lists", "Settings").forEachIndexed { i, t ->
                        Tab(tab == i, { tab = i }, text = { Text(t) })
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
private fun Talk(app: MainActivity) {
    var text by rememberSaveable { mutableStateOf("") }
    val state = rememberLazyListState()
    LaunchedEffect(app.chat.size) { if (app.chat.isNotEmpty()) state.animateScrollToItem(app.chat.size - 1) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        ShuttuCharacter(app.mood, Modifier.fillMaxWidth().weight(1f).clickable { app.listen() })
        LazyColumn(Modifier.fillMaxWidth().weight(1f), state) {
            items(app.chat) { (user, message) ->
                Text((if (user) "You: " else "Shuttu: ") + message, Modifier.padding(vertical = 4.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ app.listen() }) { Text("🎤 Talk") }
            OutlinedButton({ app.overlay(true) }) { Text("Float") }
            OutlinedButton({ app.overlay(false) }) { Text("Hide") }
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
            OutlinedTextField(text, { text = it }, Modifier.weight(1f), placeholder = { Text("mail vannu / product research …") })
            TextButton({ app.send(text); text = "" }) { Text("Send") }
        }
    }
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
            Button({
                if (recording) { recorder.stop(); recording = false }
                else if (app.hasMic()) recording = recorder.start()
            }) { Text(if (recording) "■ Stop recording" else "● Record voice note") }
        }
        items(voiceNotes) { file ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(DateFormat.getDateTimeInstance().format(Date(file.nameWithoutExtension.toLong())), Modifier.weight(1f))
                TextButton({ recorder.play(file) }) { Text("Play") }
                TextButton({ file.delete(); version++ }) { Text("Delete") }
            }
        }
        data.forEach { (name, list) ->
            item { Text(name.uppercase(), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium) }
            if (list.isEmpty()) item { Text("Empty") }
            items(list) { item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val time = if (item.time > 0) "\n" + DateFormat.getDateTimeInstance().format(Date(item.time)) else ""
                    Text(item.text + time, Modifier.weight(1f).clickable { if (name != "reminders") editing = name to item })
                    TextButton({
                        if (name == "reminders") Reminders.cancel(app, item) else app.store.remove(name, item.id)
                        version++
                    }) { Text("Delete") }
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
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(if (saved) "AI key: saved ✅" else "AI key: not set (offline commands only)") }
        item { OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text("Gemini API key") }, visualTransformation = PasswordVisualTransformation()) }
        item {
            Row {
                Button({ if (key.isNotBlank()) { app.store.apiKey = key; key = ""; saved = true } }) { Text("Save key") }
                TextButton({ app.store.apiKey = ""; saved = false }) { Text("Remove") }
            }
        }
        item { Text(if (gmailSaved) "Gmail token: saved ✅ (ഏകദേശം 1 മണിക്കൂർ validity)" else "Gmail token: not set (mail summary-ക്ക് വേണം)") }
        item { OutlinedTextField(gmail, { gmail = it }, Modifier.fillMaxWidth(), label = { Text("Gmail OAuth token (gmail.readonly)") }, visualTransformation = PasswordVisualTransformation()) }
        item {
            Row {
                Button({ if (gmail.isNotBlank()) { app.store.gmailToken = gmail; gmail = ""; gmailSaved = true } }) { Text("Save token") }
                TextButton({ app.store.gmailToken = ""; gmailSaved = false }) { Text("Remove") }
            }
        }
        item { Text("Token: developers.google.com/oauthplayground → Gmail API v1 → gmail.readonly → authorize → Exchange authorization code for tokens → Access token copy ചെയ്യൂ. Token ആരുമായും share ചെയ്യരുത്; ഏകദേശം 1 മണിക്കൂറിൽ expire ആവും, അപ്പോൾ പുതിയത് paste ചെയ്യണം.") }
        item { OutlinedTextField(model, { model = it; app.store.model = it }, Modifier.fillMaxWidth(), label = { Text("Model") }) }
        item { Toggle("Listen in Malayalam (off = English)", ml) { ml = it; app.store.malayalam = it } }
        item { Toggle("Memory", memory) { memory = it; app.store.memoryOn = it } }
        item { Text("Hey Shuttu wake word (uses the mic continuously and more battery)") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ app.wake(true) }) { Text("Start") }
                OutlinedButton({ app.wake(false) }) { Text("Stop") }
            }
        }
        item { OutlinedButton({ app.clearHistory() }) { Text("Clear conversation history") } }
        item { OutlinedButton({ app.appSettings() }) { Text("Permissions") } }
        item { Text("Privacy: the microphone is used after you tap, or continuously on-device while the wake word is on. With an AI key, your messages, memory and lists are sent to Google to answer you.\n\nSHUTTU AI 0.8.0") }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(on, change)
    }
}
