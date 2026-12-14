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

private val SENTENCE_END = Regex("""[.!?।](?=\s)""")

class ChatViewModel(app: Application) : AndroidViewModel(app) {
    val settings = Settings(app)
    val messages = mutableStateListOf<Message>()
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var mode by mutableStateOf(Mode.ULTRON)
        private set
    /** Counts mode changes so the screen can play the intro once for each. */
    var switches by mutableStateOf(0)
        private set
    var speaking by mutableStateOf(false)
        private set
    private val voice = Voice(app) { speaking = it }
    private var job: Job? = null

    fun send(text: String): Boolean {
        if (busy || text.isBlank()) return false
        voice.stop()
        val called = Mode.entries.firstOrNull { it.calledBy(text) }
        if (called != null) {
            messages.add(Message(true, text.trim()))
            switchTo(called)
            return true
        }
        val wanted = Command.parse(text)
        if (wanted != null) {
            messages.add(Message(true, text.trim()))
            val done = perform(getApplication<Application>(), wanted, fromBackground = false)
            messages.add(Message(false, done))
            voice.speak(done, mode)
            return true
        }
        if (settings.apiKey.isEmpty()) {
            error = "Settings kholo aur free Gemini key paste karo."
            return false
        }
        error = null
        busy = true
        messages.add(Message(true, text.trim()))
        val history = messages.toList()
        job = viewModelScope.launch {
            var reply = ""
            var spoken = 0
            try {
                val asked = mode
                streamReply(settings.apiKey, history, asked.persona) { piece ->
                    if (reply.isEmpty()) messages.add(Message(false, piece))
                    reply += piece
                    messages[messages.lastIndex] = Message(false, reply)
                    // Speak each finished sentence without waiting for the whole reply.
                    val end = SENTENCE_END.findAll(reply, spoken).lastOrNull()?.range?.last
                    if (end != null) {
                        voice.speak(reply.substring(spoken, end + 1), asked, add = true)
                        spoken = end + 1
                    }
                }
                if (reply.substring(spoken).isNotBlank()) voice.speak(reply.substring(spoken), asked, add = true)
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

    fun switchTo(next: Mode) {
        stop()
        error = null
        mode = next
        switches++
        messages.add(Message(false, next.greeting))
        voice.speak(next.greeting, next)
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
