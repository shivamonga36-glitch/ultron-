package com.ultron.assistant

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun UltronApp(model: ChatViewModel = viewModel()) {
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var voiceOpen by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Black).safeDrawingPadding().imePadding()) {
        if (voiceOpen) {
            BackHandler { voiceOpen = false }
            VoiceScreen { voiceOpen = false }
        } else if (settingsOpen) {
            BackHandler { settingsOpen = false }
            SettingsScreen(model.settings) { settingsOpen = false }
        } else {
            ChatScreen(model, { voiceOpen = true }) { settingsOpen = true }
        }
    }
}

@Composable
private fun ChatScreen(model: ChatViewModel, openVoice: () -> Unit, openSettings: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    val last = model.messages.lastOrNull()
    LaunchedEffect(model.messages.size, last?.text?.length) {
        // Large offset keeps the end of a long streaming reply visible.
        if (model.messages.isNotEmpty()) list.scrollToItem(model.messages.lastIndex, 100_000)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ULTRON", color = Color.White, fontSize = 22.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = openVoice) { Text("Voice", color = Red) }
            TextButton(onClick = model::clear) { Text("New", color = Red) }
            TextButton(onClick = openSettings) { Text("Settings", color = Red) }
        }
        if (model.messages.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                AiCore()
                Text("How can I help?", color = Color.Gray)
            }
        } else {
            LazyColumn(Modifier.weight(1f), state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(model.messages) { message ->
                    Box(
                        Modifier.fillMaxWidth(),
                        contentAlignment = if (message.fromUser) Alignment.CenterEnd else Alignment.CenterStart,
                    ) {
                        SelectionContainer {
                            Text(
                                message.text, color = Color.White,
                                modifier = Modifier
                                    .background(
                                        if (message.fromUser) Color(0xFF5A0610) else Color(0xFF161616),
                                        RoundedCornerShape(16.dp),
                                    )
                                    .padding(12.dp),
                            )
                        }
                    }
                }
            }
        }
        if (model.busy) Text("Thinking…", color = Color.Gray, fontSize = 12.sp)
        model.error?.let { Text(it, color = Color(0xFFFF6B6B), fontSize = 13.sp) }
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.take(8000) },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Message ULTRON") },
                maxLines = 4,
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { if (model.busy) model.stop() else if (model.send(input)) input = "" }) {
                Text(if (model.busy) "Stop" else "Send")
            }
        }
    }
}

@Composable
private fun SettingsScreen(settings: Settings, done: () -> Unit) {
    var server by rememberSaveable { mutableStateOf(settings.server) }
    var token by remember { mutableStateOf(settings.token) }
    val valid = server.trim().startsWith("https://") && token.trim().length >= 24
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Settings", color = Color.White, fontSize = 22.sp)
        OutlinedTextField(server, { server = it }, Modifier.fillMaxWidth(),
            label = { Text("Server address") }, singleLine = true)
        OutlinedTextField(token, { token = it }, Modifier.fillMaxWidth(),
            label = { Text("Access password (ULTRON_ACCESS_TOKEN)") },
            singleLine = true, visualTransformation = PasswordVisualTransformation())
        Button(enabled = valid, onClick = {
            settings.server = server.trim()
            settings.token = token.trim()
            done()
        }) { Text("Save") }
    }
}
