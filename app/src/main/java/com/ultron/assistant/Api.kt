package com.ultron.assistant

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class Message(val fromUser: Boolean, val text: String)

/** Sends the conversation to the ULTRON backend and reports each streamed piece of the reply. */
suspend fun streamReply(
    server: String,
    token: String,
    history: List<Message>,
    mode: String,
    onText: suspend (String) -> Unit,
) = withContext(Dispatchers.IO) {
    var recent = history.takeLast(30)
    while (recent.size > 1 && recent.sumOf { it.text.length } > 24000) recent = recent.drop(1)
    val messages = JSONArray()
    recent.forEach {
        messages.put(JSONObject().put("role", if (it.fromUser) "user" else "model").put("text", it.text))
    }
    val connection = URL("${server.trimEnd('/')}/api/chat").openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 15_000
        connection.readTimeout = 60_000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.outputStream.use { it.write(JSONObject().put("messages", messages).put("mode", mode).toString().toByteArray()) }

        val status = connection.responseCode
        if (status != 200) {
            val body = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val reason = runCatching { JSONObject(body).getString("error") }.getOrDefault("Server error")
            throw IOException("$reason ($status)")
        }
        var received = false
        connection.inputStream.bufferedReader().use { reader ->
            while (true) {
                val line = reader.readLine() ?: break
                coroutineContext.ensureActive()
                if (!line.startsWith("data:")) continue
                val parts = JSONObject(line.removePrefix("data:").trim())
                    .optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts") ?: continue
                for (i in 0 until parts.length()) {
                    val part = parts.getJSONObject(i)
                    val text = part.optString("text")
                    if (text.isNotEmpty() && !part.optBoolean("thought")) {
                        received = true
                        withContext(Dispatchers.Main) { onText(text) }
                    }
                }
            }
        }
        if (!received) throw IOException("The AI returned no text")
    } finally {
        connection.disconnect()
    }
}
