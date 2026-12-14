package com.ultron.assistant

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedButton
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
    // Saved so that rotating the phone does not replay an intro.
    var introSeen by rememberSaveable { mutableStateOf(model.switches) }
    Box(Modifier.fillMaxSize().background(Black).safeDrawingPadding().imePadding()) {
        if (settingsOpen) {
            BackHandler { settingsOpen = false }
            SettingsScreen(model.settings) { settingsOpen = false }
        } else {
            ChatScreen(model) { settingsOpen = true }
        }
        if (model.switches != introSeen) Intro(model.mode) { introSeen = model.switches }
    }
}

@Composable
private fun ChatScreen(model: ChatViewModel, openSettings: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    val last = model.messages.lastOrNull()
    val context = LocalContext.current
    // Android's own speech screen records the voice, so the app needs no microphone permission.
    val listener = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val said = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (said != null && !model.send(said)) input = said
    }
    val talk = {
        model.hush()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
        try {
            listener.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Voice input is not available on this phone", Toast.LENGTH_LONG).show()
        }
    }
    LaunchedEffect(model.messages.size, last?.text?.length) {
        // Large offset keeps the end of a long streaming reply visible.
        if (model.messages.isNotEmpty()) list.scrollToItem(model.messages.lastIndex, 100_000)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(model.mode.title, color = Color.White, fontSize = 22.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = model::clear) { Text("New", color = Red) }
            TextButton(onClick = openSettings) { Text("Settings", color = Red) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Mode.entries.forEach { mode ->
                val selected = mode == model.mode
                OutlinedButton(
                    onClick = { if (!selected) model.switchTo(mode) },
                    border = BorderStroke(if (selected) 2.dp else 1.dp, mode.color),
                ) { Text(mode.title, color = if (selected) Color.White else mode.color, fontSize = 12.sp) }
            }
        }
        if (model.messages.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                AiCore(240.dp, model.mode, model.speaking)
                Text("Bolo boss, kya karna hai?", color = Color.Gray)
            }
        } else {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AiCore(130.dp, model.mode, model.speaking)
            }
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
            TextButton(onClick = talk, enabled = !model.busy) { Text("Mic", color = Red) }
            Button(onClick = { if (model.busy) model.stop() else if (model.send(input)) input = "" }) {
                Text(if (model.busy) "Stop" else "Send")
            }
        }
    }
}

@Composable
private fun SettingsScreen(settings: Settings, done: () -> Unit) {
    var apiKey by remember { mutableStateOf(settings.apiKey) }
    val links = LocalUriHandler.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings", color = Color.White, fontSize = 22.sp)
        Button(onClick = { links.openUri("https://aistudio.google.com/apikey") }) { Text("1. Free key banao") }
        OutlinedTextField(apiKey, { apiKey = it }, Modifier.fillMaxWidth(),
            label = { Text("2. Key yahan paste karo") },
            singleLine = true, visualTransformation = PasswordVisualTransformation())
        Button(enabled = apiKey.isNotBlank(), onClick = {
            settings.apiKey = apiKey.trim()
            done()
        }) { Text("3. Save") }
        BackgroundSettings()
    }
}
