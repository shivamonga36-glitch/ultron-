package com.ultron.assistant

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ChatViewModel(app: Application) : AndroidViewModel(app) {
    val settings = Settings(app)
    val messages = mutableStateListOf<Message>()
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var hunter by mutableStateOf(false)
        private set
    var speaking by mutableStateOf(false)
        private set
    private val voice = Voice(app) { speaking = it }
    private var job: Job? = null

    fun send(text: String): Boolean {
        if (busy || text.isBlank()) return false
        voice.stop()
        val switchTo = modeCommand(text)
        if (switchTo != null) {
            hunter = switchTo
            error = null
            val answer = if (hunter) "Shikari haazir hai, boss. Kiska kaam tamaam karna hai?"
                else "Main wapas aa gaya, boss. Bolo, aage kya karna hai?"
            messages.add(Message(true, text.trim()))
            messages.add(Message(false, answer))
            voice.speak(answer, hunter)
            return true
        }
        if (settings.token.isEmpty()) {
            error = "Open Settings and enter your access password first."
            return false
        }
        error = null
        busy = true
        messages.add(Message(true, text.trim()))
        val history = messages.toList()
        job = viewModelScope.launch {
            var reply = ""
            try {
                val mode = if (hunter) "shikari" else "boss"
                streamReply(settings.server, settings.token, history, mode) { piece ->
                    if (reply.isEmpty()) messages.add(Message(false, piece))
                    reply += piece
                    messages[messages.lastIndex] = Message(false, reply)
                }
                voice.speak(reply, hunter)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Could not reach the server"
            } finally {
                busy = false
            }
        }
        return true
    }

    fun stop() {
        job?.cancel()
        voice.stop()
        busy = false
    }

    fun hush() = voice.stop()

    override fun onCleared() = voice.shutdown()

    fun clear() {
        stop()
        messages.clear()
        error = null
    }
}
