package com.ultron.assistant

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Reads replies aloud, with a different pitch and speed for each mode. */
class Voice(private val context: Context, private val onSpeaking: (Boolean) -> Unit) {
    private var ready = false
    private val main = Handler(Looper.getMainLooper())
    // Google's engine has the most natural Hindi voices; Android falls back to the default if absent.
    private val tts = TextToSpeech(context, { ready = it == TextToSpeech.SUCCESS }, "com.google.android.tts")
    private val saved get() = context.getSharedPreferences("voice", Context.MODE_PRIVATE)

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

    /** [add] queues after what is already being spoken instead of cutting it off. */
    fun speak(text: String, mode: Mode, add: Boolean = false) {
        if (!ready) return
        tts.language = Locale.forLanguageTag("hi-IN")
        saved.getString("name", null)?.let { name ->
            hindiVoices().firstOrNull { it.name == name }?.let { tts.voice = it }
        }
        tts.setPitch(mode.pitch)
        tts.setSpeechRate(mode.rate)
        val clean = text.replace(Regex("[*#`_]"), "").take(TextToSpeech.getMaxSpeechInputLength() - 1)
        tts.speak(clean, if (add) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH, null, "reply")
    }

    private fun hindiVoices() = runCatching { tts.voices }.getOrNull().orEmpty()
        .filter { it.locale.language == "hi" && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
        .sortedBy { it.name }

    /** Saves the next installed Hindi voice and speaks a sample. Returns a label, or null if none. */
    fun nextVoice(): String? {
        if (!ready) return null
        val voices = hindiVoices()
        if (voices.isEmpty()) return null
        val index = (voices.indexOfFirst { it.name == saved.getString("name", null) } + 1) % voices.size
        saved.edit().putString("name", voices[index].name).apply()
        speak("Boss, main Ultron hoon. Kya yeh awaz theek hai?", Mode.ULTRON)
        return "Voice ${index + 1} of ${voices.size}"
    }

    fun stop() {
        tts.stop()
        onSpeaking(false)
    }

    fun shutdown() {
        tts.shutdown()
    }
}
