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
    private var job: Job? = null

    fun send(text: String): Boolean {
        if (busy || text.isBlank()) return false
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
                streamReply(settings.server, settings.token, history) { piece ->
                    if (reply.isEmpty()) messages.add(Message(false, piece))
                    reply += piece
                    messages[messages.lastIndex] = Message(false, reply)
                }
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
        busy = false
    }

    fun clear() {
        stop()
        messages.clear()
        error = null
    }
}
