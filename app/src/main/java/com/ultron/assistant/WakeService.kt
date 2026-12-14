package com.ultron.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import org.vosk.android.RecognitionListener as WakeListener

/**
 * Listens for "Hey ULTRON" on the phone itself (Vosk, no internet, nothing leaves the phone),
 * then uses Android's speech recognition for the one command that follows.
 */
class WakeService : Service(), WakeListener {
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var model: Model? = null
    private var wake: SpeechService? = null
    private var command: SpeechRecognizer? = null
    private var voice: Voice? = null
    private var alive = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (running) return START_STICKY
        try {
            val note = notification("\"Hey Ultron\" sun raha hoon")
            if (Build.VERSION.SDK_INT >= 30) startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            else startForeground(1, note)
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        voice = Voice(this) {}
        StorageService.unpack(this, "model-en-in", "model", { loaded ->
            model = loaded
            listenForWake()
        }, { stopSelf() })
        return START_STICKY
    }

    private fun notification(text: String): Notification {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("wake", "Hey Ultron", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(
            this, 1, Intent(this, WakeService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, "wake")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("ULTRON")
            .setContentText(text)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Band karo", stop).build())
            .setOngoing(true)
            .build()
    }

    private fun listenForWake() {
        val loaded = model ?: return
        if (!alive) return
        runCatching {
            // "Ultron" is not in the small model's dictionary, so match the words it sounds like.
            val words = """["hey ultra", "hey ultra on", "hey all turn", "hey ultron", "[unk]"]"""
            wake = SpeechService(Recognizer(loaded, 16000f, words), 16000f).also { it.startListening(this) }
        }.onFailure { main.postDelayed({ listenForWake() }, 3000) }
    }

    private fun stopWake() {
        wake?.stop()
        wake?.shutdown()
        wake = null
    }

    private fun check(json: String?, key: String) {
        val heard = runCatching { JSONObject(json.orEmpty()).optString(key) }.getOrDefault("")
        if (wake != null && (heard.contains("hey ultra") || heard.contains("hey all turn"))) {
            stopWake()
            ToneGenerator(AudioManager.STREAM_MUSIC, 80).also { tone ->
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
                main.postDelayed({ tone.release() }, 400)
            }
            main.postDelayed({ listenForCommand() }, 350)
        }
    }

    override fun onPartialResult(hypothesis: String?) = check(hypothesis, "partial")
    override fun onResult(hypothesis: String?) = check(hypothesis, "text")
    override fun onFinalResult(hypothesis: String?) {}
    override fun onTimeout() {}
    override fun onError(exception: Exception?) {
        stopWake()
        main.postDelayed({ listenForWake() }, 3000)
    }

    private fun listenForCommand() {
        if (!alive) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return answer("Is phone mein speech service nahi mili.")
        command = SpeechRecognizer.createSpeechRecognizer(this).also {
            it.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    val said = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    endCommand()
                    if (said == null) listenForWake() else handle(said)
                }

                override fun onError(error: Int) {
                    endCommand()
                    listenForWake()
                }

                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            it.startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN"),
            )
        }
    }

    private fun endCommand() {
        command?.destroy()
        command = null
    }

    private fun handle(said: String) {
        val wanted = Command.parse(said)
        if (wanted != null) return answer(perform(this, wanted, fromBackground = true))
        val key = Settings(this).apiKey
        if (key.isEmpty()) return answer("Boss, app ki Settings mein Gemini key daalo.")
        scope.launch {
            var reply = ""
            runCatching {
                streamReply(key, listOf(Message(true, said)), Mode.ULTRON.persona) { reply += it }
            }
            answer(reply.ifBlank { "Jawab nahi mil paya, boss." })
        }
    }

    /** Speaks, then waits long enough not to hear itself before listening again. */
    private fun answer(text: String) {
        if (!alive) return
        voice?.speak(text, Mode.ULTRON)
        main.postDelayed({ listenForWake() }, (1200L + text.length * 70L).coerceAtMost(20_000L))
    }

    override fun onDestroy() {
        alive = false
        running = false
        main.removeCallbacksAndMessages(null)
        scope.cancel()
        stopWake()
        endCommand()
        voice?.shutdown()
        super.onDestroy()
    }

    companion object {
        const val STOP = "com.ultron.assistant.STOP"
        var running by mutableStateOf(false)
            private set
    }
}
