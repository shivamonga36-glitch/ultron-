package com.ultron.assistant

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Reads replies aloud, with a different pitch and speed for each mode. */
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

    /** [add] queues after what is already being spoken instead of cutting it off. */
    fun speak(text: String, mode: Mode, add: Boolean = false) {
        if (!ready) return
        tts.language = Locale.forLanguageTag("hi-IN")
        tts.setPitch(mode.pitch)
        tts.setSpeechRate(mode.rate)
        val clean = text.replace(Regex("[*#`_]"), "").take(TextToSpeech.getMaxSpeechInputLength() - 1)
        tts.speak(clean, if (add) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH, null, "reply")
    }

    fun stop() {
        tts.stop()
        onSpeaking(false)
    }

    fun shutdown() {
        tts.shutdown()
    }
}
