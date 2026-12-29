package com.shuttu.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.shuttu.ai.character.ShuttuCharacter
import com.shuttu.ai.data.Item
import com.shuttu.ai.data.Reminders
import java.text.DateFormat
import java.util.Date

private val Night = Color(0xFF090D18)
private val Panel = Color(0xFF141B2B)
private val Panel2 = Color(0xFF1B2639)
private val Cyan = Color(0xFF79E5E8)
private val Lavender = Color(0xFFB7A6FF)
private val Muted = Color(0xFF9AA8BC)
private val MainText = Color(0xFFF2F6FC)

@Composable
fun HomeScreen(app: MainActivity) {
    var tab by rememberSaveable { mutableStateOf(0) }
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan, secondary = Lavender, background = Night,
            surface = Panel, onPrimary = Night, onBackground = MainText,
            onSurface = MainText, surfaceVariant = Panel2
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = Night) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("SHUTTU", fontSize = 21.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                        Text("YOUR PERSONAL AI COMPANION", color = Muted, fontSize = 9.sp, letterSpacing = 1.5.sp)
                    }
                    Surface(color = Panel, shape = CircleShape) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF68DDAA)))
                            Spacer(Modifier.width(7.dp))
                            Text(if (app.mood == com.shuttu.ai.character.Mood.LISTENING) "MIC ON" else "READY", color = Color(0xFFB9EED7), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Box(Modifier.weight(1f)) {
                    when (tab) { 0 -> Talk(app); 1 -> Lists(app); else -> SettingsTab(app) }
                }
                NavigationBar(containerColor = Night, tonalElevation = 0.dp) {
                    listOf("✦" to "Companion", "▤" to "My space", "⚙" to "Settings").forEachIndexed { i, pair ->
                        NavigationBarItem(
                            selected = tab == i, onClick = { tab = i },
                            icon = { Text(pair.first, fontSize = 19.sp) }, label = { Text(pair.second, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Cyan, selectedTextColor = Cyan, indicatorColor = Panel2, unselectedIconColor = Muted, unselectedTextColor = Muted)
                        )
                    }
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
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Card(Modifier.fillMaxWidth().height(286.dp), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1D3150), Color(0xFF171B31), Panel)))) {
                Column(Modifier.align(Alignment.TopStart).padding(18.dp)) {
                    Text("YOUR COMPANION", color = Cyan, fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Text("Hey, I'm Shuttu.", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text("I'm here. What's on your mind?", color = Muted, fontSize = 12.sp)
                }
                ShuttuCharacter(app.mood, Modifier.fillMaxSize().padding(top = 42.dp, bottom = 4.dp).clickable { app.listen() })
                Surface(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp), color = Color(0xAA0B1220), shape = CircleShape) {
                    Text("✧  " + app.mood.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }, Modifier.padding(horizontal = 14.dp, vertical = 7.dp), color = Cyan, fontSize = 11.sp)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("CONVERSATION", color = Muted, fontSize = 10.sp, letterSpacing = 1.7.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(app.chat.size.toString() + " messages", color = Muted, fontSize = 10.sp)
        }
        if (app.chat.isEmpty()) {
            Card(Modifier.fillMaxWidth().weight(1f), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("✦", color = Cyan, fontSize = 26.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Start a conversation", fontWeight = FontWeight.SemiBold)
                    Text("Tap the microphone or type a message below.", color = Muted, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = state, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(app.chat) { (user, message) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (user) Arrangement.End else Arrangement.Start) {
                        Surface(color = if (user) Color(0xFF253C50) else Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.widthIn(max = 310.dp)) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(if (user) "YOU" else "SHUTTU", color = if (user) Cyan else Lavender, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Spacer(Modifier.height(3.dp))
                                Text(message, color = MainText, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.weight(1f), placeholder = { Text("Message Shuttu…", color = Muted, fontSize = 13.sp) }, shape = RoundedCornerShape(18.dp), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Cyan, unfocusedBorderColor = Panel2, focusedContainerColor = Panel, unfocusedContainerColor = Panel))
            Spacer(Modifier.width(8.dp))
            FilledIconButton(onClick = { app.listen() }, modifier = Modifier.size(52.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Cyan, contentColor = Night)) { Text("🎙", fontSize = 21.sp) }
            Spacer(Modifier.width(5.dp))
            FilledIconButton(onClick = { if (text.isNotBlank()) { app.send(text.trim()); text = "" } }, modifier = Modifier.size(52.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Lavender, contentColor = Night)) { Text("➤", fontSize = 20.sp) }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 7.dp), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = { app.overlay(true) }) { Text("＋ Floating companion", color = Muted, fontSize = 11.sp) }
            TextButton(onClick = { app.overlay(false) }) { Text("Hide companion", color = Muted, fontSize = 11.sp) }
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
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("YOUR SPACE", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Text("Everything you asked me to keep.", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { if (recording) { recorder.stop(); recording = false } else if (app.hasMic()) recording = recorder.start() }, colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Night)) { Text(if (recording) "■  Stop recording" else "●  Record a voice note") }
        }
        items(voiceNotes) { file ->
            Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(DateFormat.getDateTimeInstance().format(Date(file.nameWithoutExtension.toLong())), Modifier.weight(1f), color = MainText)
                    TextButton({ recorder.play(file) }) { Text("Play") }
                    TextButton({ file.delete(); version++ }) { Text("Delete") }
                }
            }
        }
        data.forEach { (name, list) ->
            item { Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name.replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.weight(1f)); Text(list.size.toString(), color = Muted, fontSize = 12.sp)
            } }
            if (list.isEmpty()) item { Text("Nothing saved here yet.", color = Muted, fontSize = 12.sp) }
            items(list) { item ->
                Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { if (name != "reminders") editing = name to item }) {
                            Text(item.text, color = MainText)
                            if (item.time > 0) Text(DateFormat.getDateTimeInstance().format(Date(item.time)), color = Muted, fontSize = 11.sp)
                        }
                        TextButton(onClick = { if (name == "reminders") Reminders.cancel(app, item) else app.store.remove(name, item.id); version++ }) { Text("Delete", color = Color(0xFFFF9B9B)) }
                    }
                }
            }
        }
    }
    editing?.let { (name, item) ->
        var value by remember(item.id) { mutableStateOf(item.text) }
        AlertDialog(onDismissRequest = { editing = null }, text = { OutlinedTextField(value, { value = it }) }, confirmButton = {
            TextButton({ app.store.save(name, app.store.list(name).map { if (it.id == item.id) it.copy(text = value) else it }); editing = null; version++ }) { Text("Save") }
        }, containerColor = Panel)
    }
}

@Composable
private fun SettingsTab(app: MainActivity) {
    var key by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(app.store.apiKey.isNotBlank()) }
    var model by remember { mutableStateOf(app.store.model) }
    var memory by remember { mutableStateOf(app.store.memoryOn) }
    var ml by remember { mutableStateOf(app.store.malayalam) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("PREFERENCES", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold); Text("Make Shuttu yours.", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        item { SettingCard("Voice", "Gemini neural voice, with the phone voice as backup. It uses the API key below.") {
            var neural by remember { mutableStateOf(app.store.neuralVoice) }
            var name by remember { mutableStateOf(app.store.voiceName) }
            var tts by remember { mutableStateOf(app.store.voiceModel) }
            var status by remember { mutableStateOf(app.store.voiceStatus) }
            Toggle("Neural expressive voice", neural) { neural = it; app.store.neuralVoice = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Leda", "Kore", "Aoede").forEach { v ->
                    FilterChip(selected = name == v, onClick = { name = v; app.store.voiceName = v }, label = { Text(v) })
                }
            }
            OutlinedTextField(tts, { tts = it; app.store.voiceModel = it }, Modifier.fillMaxWidth(), label = { Text("Voice model") })
            Row {
                Button({ app.testVoice() }) { Text("Test voice") }
                TextButton({ status = app.store.voiceStatus }) { Text("Check result") }
            }
            Text(status, color = Muted, fontSize = 11.sp)
        } }
        item { SettingCard("Language", "Choose the speech recognition language") { Toggle("Malayalam (off = English)", ml) { ml = it; app.store.malayalam = it } } }
        item { SettingCard("AI connection", if (saved) "API key saved securely on this device" else "Offline commands are available without a key") {
            OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text("Gemini API key") }, visualTransformation = PasswordVisualTransformation())
            Row {
                Button({ if (key.isNotBlank()) { app.store.apiKey = key; key = ""; saved = true } }, colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Night)) { Text("Save key") }
                TextButton({ app.store.apiKey = ""; saved = false }) { Text("Remove") }
            }
            OutlinedTextField(model, { model = it; app.store.model = it }, Modifier.fillMaxWidth(), label = { Text("AI model") })
        } }
        item { SettingCard("Memory & privacy", "Control what Shuttu remembers") {
            Toggle("Memory", memory) { memory = it; app.store.memoryOn = it }
            Text("Your microphone is used when you tap Talk or enable the wake word. With an AI key, messages, enabled memory, saved lists and reply text are sent to Google to generate replies and speech.", color = Muted, fontSize = 11.sp)
            OutlinedButton({ app.clearHistory() }) { Text("Clear conversation history") }
        } }
        item { SettingCard("Wake word & permissions", "Hands-free access and floating companion") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ app.wake(true) }, colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Night)) { Text("Start Hey Shuttu") }
                OutlinedButton({ app.wake(false) }) { Text("Stop") }
            }
            OutlinedButton({ app.allowContacts() }) { Text("Allow contacts (for WhatsApp by name)") }
            OutlinedButton({ app.appSettings() }) { Text("App permissions") }
        } }
        item { Text("SHUTTU AI  •  V1 REDESIGN PREVIEW", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(vertical = 12.dp)) }
    }
}

@Composable
private fun SettingCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(subtitle, color = Muted, fontSize = 11.sp)
            content()
        }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 13.sp)
        Switch(checked = on, onCheckedChange = change)
    }
}
