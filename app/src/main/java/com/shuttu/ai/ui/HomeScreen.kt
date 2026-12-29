package com.shuttu.ai.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shuttu.ai.character.Mood
import com.shuttu.ai.character.ShuttuCharacter

@Composable
fun HomeScreen() {
    var mood by rememberSaveable { mutableStateOf(Mood.IDLE) }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("SHUTTU", style = MaterialTheme.typography.headlineMedium)
                ShuttuCharacter(
                    mood,
                    Modifier.weight(1f).fillMaxWidth().clickable { mood = Mood.LISTENING }
                )
                Text(mood.name.replace('_', ' '))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Mood.entries) { m ->
                        FilterChip(selected = m == mood, onClick = { mood = m }, label = { Text(m.name) })
                    }
                }
            }
        }
    }
}
