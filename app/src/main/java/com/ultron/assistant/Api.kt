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

private val MODELS = listOf("gemini-3.5-flash-lite", "gemini-3.8-flash")
private const val RULES = "Call the user boss. Reply in the user's language (Hindi, Hinglish or English). " +
    "Your reply is read aloud, so keep it short unless asked for detail, with no emoji or markdown. " +
    "If you do not know something, say so. Never pretend you did something on the phone when you did not."

/** Sends the conversation straight to Google's Gemini and reports each streamed piece of the reply. */
suspend fun streamReply(
    apiKey: String,
    history: List<Message>,
    persona: String,
    onText: suspend (String) -> Unit,
) = withContext(Dispatchers.IO) {
    var recent = history.takeLast(30)
    while (recent.size > 1 && recent.sumOf { it.text.length } > 24000) recent = recent.drop(1)
    recent = recent.dropWhile { !it.fromUser }
    val contents = JSONArray()
    recent.forEach {
        contents.put(
            JSONObject().put("role", if (it.fromUser) "user" else "model")
                .put("parts", JSONArray().put(JSONObject().put("text", it.text))),
        )
    }
    val system = "$persona $RULES"
    val body = JSONObject()
        .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
        .put("contents", contents)
    // Least thinking each model supports, so the first words arrive sooner.
    fun request(level: String) = body
        .put("generationConfig", JSONObject().put("thinkingConfig", JSONObject().put("thinkingLevel", level)))
        .toString().toByteArray()

    var connection = open(MODELS[0], apiKey, request("minimal"))
    try {
        // The smaller model has its own free limit, so it is worth one more try.
        if (connection.responseCode in listOf(404, 429, 503)) {
            connection.disconnect()
            connection = open(MODELS[1], apiKey, request("low"))
        }
        val status = connection.responseCode
        if (status != 200) {
            val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val reason = runCatching { JSONObject(detail).getJSONObject("error").getString("message") }
                .getOrDefault("AI service error")
            throw IOException(
                if (status == 429) "Free limit khatam. Thodi der baad try karo." else "$reason ($status)",
            )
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

private fun open(model: String, apiKey: String, body: ByteArray): HttpURLConnection {
    val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:streamGenerateContent?alt=sse"
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.requestMethod = "POST"
    connection.connectTimeout = 15_000
    connection.readTimeout = 60_000
    connection.doOutput = true
    connection.setRequestProperty("Content-Type", "application/json")
    connection.setRequestProperty("x-goog-api-key", apiKey)
    connection.outputStream.use { it.write(body) }
    return connection
}
