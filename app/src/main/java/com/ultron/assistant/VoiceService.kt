package com.ultron.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings as SystemSettings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Foreground service that keeps restarting Android's speech recognizer and acts on
 * sentences containing "Ultron". This is not an offline hotword engine.
 */
class VoiceService : Service(), RecognitionListener {
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var recognizer: SpeechRecognizer? = null
    private lateinit var tts: TextToSpeech
    private var busy = false
    private var awakeUntil = 0L

    private val listen = Runnable {
        if (busy) return@Runnable
        recognizer?.cancel()
        recognizer?.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN"),
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts.language = Locale("hi", "IN")
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) = resume()
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) = resume()
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || !SpeechRecognizer.isRecognitionAvailable(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        val started = runCatching { showNotification() }.isSuccess
        if (!started) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { it.setRecognitionListener(this) }
            running = true
            main.post(listen)
        }
        // Android does not allow a microphone service to restart itself from the background.
        return START_NOT_STICKY
    }

    private fun showNotification() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Voice listening", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, VoiceService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("ULTRON is listening")
            .setContentText("Say \"Hey Ultron\"")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, notification)
        }
    }

    private fun again(delay: Long = 400) {
        main.removeCallbacks(listen)
        main.postDelayed(listen, delay)
    }

    private fun resume() {
        main.post {
            busy = false
            again()
        }
    }

    private fun say(text: String) {
        busy = true
        recognizer?.cancel()
        val spoken = text.take(TextToSpeech.getMaxSpeechInputLength() - 1)
        if (tts.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "reply") != TextToSpeech.SUCCESS) resume()
    }

    private fun handle(heard: String) {
        val rest = afterWake(heard) ?: heard.takeIf { System.currentTimeMillis() < awakeUntil }
        if (rest == null) return again()
        awakeUntil = 0
        status = "Heard: $heard"
        when (val command = parseCommand(rest)) {
            Command.Wake -> {
                awakeUntil = System.currentTimeMillis() + 15_000
                say("Haan boliye")
            }
            Command.Lock -> lock()
            is Command.Play -> play(command.query)
            is Command.Ask -> ask(command.text)
        }
    }

    private fun lock() {
        val policy = getSystemService(DevicePolicyManager::class.java)
        if (policy.isAdminActive(ComponentName(this, AdminReceiver::class.java))) {
            policy.lockNow()
            again(1500)
        } else {
            say("Lock permission on nahi hai")
        }
    }

    private fun play(query: String) {
        // Without this permission Android silently blocks opening an app from the background.
        if (!SystemSettings.canDrawOverlays(this)) return say("Display over other apps permission on kijiye")
        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            .putExtra(android.app.SearchManager.QUERY, query)
        if (runCatching { startActivity(intent) }.isFailure) return say("Koi music app nahi mila")
        // Give the music app time to start before the microphone opens again.
        again(8000)
    }

    private fun ask(text: String) {
        val settings = Settings(this)
        if (settings.token.isEmpty()) return say("Pehle settings mein password daaliye")
        busy = true
        recognizer?.cancel()
        scope.launch {
            var reply = ""
            try {
                streamReply(settings.server, settings.token, listOf(Message(true, text))) { reply += it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reply = "Server se jawab nahi mila"
            }
            say(reply.replace(Regex("[*#`_]"), ""))
        }
    }

    override fun onResults(results: Bundle?) {
        val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        // Prefer whichever guess contains the wake word.
        val best = heard.firstOrNull { afterWake(it) != null } ?: heard.firstOrNull()
        if (best == null) again() else handle(best)
    }

    override fun onError(error: Int) {
        if (busy) return
        when (error) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> stopSelf()
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> again()
            else -> {
                status = "Speech error $error, retrying"
                again(3000)
            }
        }
    }

    override fun onReadyForSpeech(params: Bundle?) { status = "Listening" }
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}

    override fun onDestroy() {
        running = false
        status = ""
        main.removeCallbacksAndMessages(null)
        scope.cancel()
        recognizer?.destroy()
        tts.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "voice"
        private const val ACTION_STOP = "com.ultron.assistant.STOP"
        var running by mutableStateOf(false)
            private set
        var status by mutableStateOf("")
            private set
    }
}
