package com.ultron.assistant

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Reads replies aloud. Shikari mode uses a lower, slower voice. */
class Voice(context: Context, private val onSpeaking: (Boolean) -> Unit) {
    private var ready = false
    private val main = Handler(Looper.getMainLooper())
    private val tts = TextToSpeech(context) { ready = it == TextToSpeech.SUCCESS }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = report(true)
            override fun onDone(id: String?) = report(false)
            override fun onStop(id: String?, interrupted: Boolean) = report(false)

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) = report(false)
        })
    }

    private fun report(speaking: Boolean) {
        main.post { onSpeaking(speaking) }
    }

    fun speak(text: String, hunter: Boolean) {
        if (!ready) return
        tts.language = Locale.forLanguageTag("hi-IN")
        tts.setPitch(if (hunter) 0.55f else 1.05f)
        tts.setSpeechRate(if (hunter) 0.9f else 1.05f)
        val clean = text.replace(Regex("[*#`_]"), "").take(TextToSpeech.getMaxSpeechInputLength() - 1)
        tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "reply")
    }

    fun stop() {
        tts.stop()
        onSpeaking(false)
    }

    fun shutdown() {
        tts.shutdown()
    }
}

private const val END = """[\s.!?।]*$"""
private val HUNTER = Regex("""^\s*(shikari|शिकारी)(\s+(mode|मोड|ko bulao|को बुलाओ))?""" + END, RegexOption.IGNORE_CASE)
private val NORMAL = Regex(
    """^\s*((ultron|अल्ट्रॉन)\s+(wapas|वापस)(\s+(aao|आओ))?|(normal|नॉर्मल)\s+(mode|मोड))""" + END,
    RegexOption.IGNORE_CASE,
)

/** true = switch to Shikari, false = back to normal, null = not a mode command. */
fun modeCommand(text: String): Boolean? = when {
    HUNTER.matches(text) -> true
    NORMAL.matches(text) -> false
    else -> null
}
