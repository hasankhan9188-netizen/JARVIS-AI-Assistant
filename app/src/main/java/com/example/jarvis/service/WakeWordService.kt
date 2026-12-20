package com.example.jarvis.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "WakeWordService"
const val WAKE_CHANNEL_ID = "jarvis_wake_word_channel"
private const val WAKE_NOTIFICATION_ID = 4107
const val ACTION_START_WAKE = "com.example.jarvis.action.START_WAKE"
const val ACTION_STOP_WAKE = "com.example.jarvis.action.STOP_WAKE"
const val EXTRA_WAKE_TRIGGERED = "extra_wake_triggered"

object WakeWordDetector {
    private val WAKE_PHRASES = listOf(
        "hello jarvis",
        "hey jarvis",
        "hi jarvis",
        "ok jarvis",
        "okay jarvis",
        "wake up jarvis",
        "हेलो जार्विस",
        "हैलो जार्विस",
        "हे जार्विस",
        "नमस्ते जार्विस",
        "हाय जार्विस",
        "jarvis"
    )

    fun matchesWakePhrase(rawText: String): Boolean {
        val cleaned = rawText.trim().lowercase(Locale.ROOT)
        if (cleaned.isEmpty()) return false
        return WAKE_PHRASES.any { phrase ->
            cleaned.contains(phrase)
        }
    }

    /**
     * If the user says "Hello JARVIS open YouTube", returns "open YouTube".
     * Returns empty string if only the wake phrase was spoken.
     */
    fun extractTrailingCommand(rawText: String): String {
        val lower = rawText.trim().lowercase(Locale.ROOT)
        for (phrase in WAKE_PHRASES.sortedByDescending { it.length }) {
            val idx = lower.indexOf(phrase)
            if (idx >= 0) {
                return rawText.trim().substring(idx + phrase.length).trim(' ', ',', '.', '!', '?')
            }
        }
        return ""
    }
}

object WakeWordState {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _statusText = MutableStateFlow("Inactive")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private val _wakeEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val wakeEvents: SharedFlow<String> = _wakeEvents.asSharedFlow()

    internal fun setRunning(running: Boolean, status: String) {
        _isRunning.value = running
        _statusText.value = status
    }

    internal fun emitWake(trailingCommand: String) {
        _wakeEvents.tryEmit(trailingCommand)
    }
}

class WakeWordService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var shouldListen = false
    private var consecutiveErrors = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_WAKE) {
            stopServiceGracefully("Stopped by user")
            return START_NOT_STICKY
        }

        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMicPermission) {
            WakeWordState.setRunning(false, "Microphone permission required")
            stopSelf()
            return START_NOT_STICKY
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            WakeWordState.setRunning(false, "Speech recognition unavailable on this device")
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification("Listening for \"Hello JARVIS\"…")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                WAKE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(WAKE_NOTIFICATION_ID, notification)
        }

        shouldListen = true
        consecutiveErrors = 0
        WakeWordState.setRunning(true, "Listening for \"Hello JARVIS\"")
        scheduleListenLoop(delayMs = 200L)
        return START_STICKY
    }

    private fun scheduleListenLoop(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (shouldListen) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }

    private val restartRunnable = Runnable {
        if (!shouldListen) return@Runnable
        startRecognitionCycle()
    }

    private fun startRecognitionCycle() {
        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(applicationContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit

                    override fun onPartialResults(partialResults: Bundle?) {
                        val text = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (WakeWordDetector.matchesWakePhrase(text)) {
                            handleWakeDetected(text)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        consecutiveErrors = 0
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val matched = matches.firstOrNull { WakeWordDetector.matchesWakePhrase(it) }
                        if (matched != null) {
                            handleWakeDetected(matched)
                        } else {
                            scheduleListenLoop(delayMs = 400L)
                        }
                    }

                    override fun onError(error: Int) {
                        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            stopServiceGracefully("Microphone permission revoked")
                            return
                        }
                        if (error == SpeechRecognizer.ERROR_AUDIO) {
                            stopServiceGracefully("Microphone in use by another app")
                            return
                        }
                        consecutiveErrors = (consecutiveErrors + 1).coerceAtMost(8)
                        val delay = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 600L
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> 3_000L
                            else -> (800L * consecutiveErrors).coerceAtMost(5_000L)
                        }
                        scheduleListenLoop(delayMs = delay)
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Wake-word recognizer cycle failed", e)
            scheduleListenLoop(delayMs = 2_500L)
        }
    }

    private fun handleWakeDetected(spokenText: String) {
        val trailing = WakeWordDetector.extractTrailingCommand(spokenText)
        Log.i(TAG, "Wake phrase detected: trailing='$trailing'")

        // Temporarily pause background recognition so the foreground voice capture owns the mic cleanly
        shouldListen = false
        mainHandler.removeCallbacks(restartRunnable)
        try {
            recognizer?.cancel()
            recognizer?.destroy()
            recognizer = null
        } catch (_: Exception) {
        }

        WakeWordState.emitWake(trailing)
        WakeWordState.setRunning(true, "Wake word detected — activating JARVIS")

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_WAKE_TRIGGERED, true)
        }
        try {
            startActivity(launchIntent)
        } catch (e: Exception) {
            Log.w(TAG, "Could not bring Activity to front from background", e)
        }

        // Resume background watch after giving active command listener a brief window
        shouldListen = true
        scheduleListenLoop(delayMs = 6_000L)
    }

    private fun stopServiceGracefully(reason: String) {
        shouldListen = false
        mainHandler.removeCallbacks(restartRunnable)
        try {
            recognizer?.cancel()
            recognizer?.destroy()
            recognizer = null
        } catch (_: Exception) {
        }
        WakeWordState.setRunning(false, reason)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        shouldListen = false
        mainHandler.removeCallbacks(restartRunnable)
        try {
            recognizer?.destroy()
            recognizer = null
        } catch (_: Exception) {
        }
        if (WakeWordState.isRunning.value) {
            WakeWordState.setRunning(false, "Stopped")
        }
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                WAKE_CHANNEL_ID,
                getString(R.string.wake_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.wake_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            10,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, WakeWordService::class.java).apply {
            action = ACTION_STOP_WAKE
        }
        val stopPending = PendingIntent.getService(
            this,
            11,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, WAKE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("J.A.R.V.I.S. Wake Word Active")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, "Stop Listening", stopPending)
            .build()
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_START_WAKE
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_STOP_WAKE
            }
            context.startService(intent)
        }
    }
}
