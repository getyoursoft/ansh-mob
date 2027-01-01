package com.ansh.ai.platform.wake

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ansh.ai.NativeMainActivity
import com.ansh.ai.R
import com.ansh.ai.notifications.NotificationTemplates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Real foreground keyword-spotting wake-word service for ANSH custom wake phrases:
 * `"Ansh"`, `"Hey Ansh"`, `"Listen"`, `"Suno"`, and `"AI"` (plus Hindi `"अंश"`, `"सुनो"`).
 *
 * Honesty note: the legacy bundled ONNX model (`hey_jarvis.onnx`) ONLY recognizes
 * "Hey Jarvis" phonemes. This service uses Android's SpeechRecognizer in a compliant
 * foreground microphone service so custom ANSH phrases genuinely trigger Gemini Live.
 */
class AnshWakeWordService : Service() {

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var restartScheduled = false
    private var lastTriggerMs = 0L

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfClean()
            return START_NOT_STICKY
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            stopSelfClean()
            return START_NOT_STICKY
        }
        if (!startForegroundCompat()) {
            stopSelfClean()
            return START_NOT_STICKY
        }
        if (!active) {
            active = true
            _running.value = true
            startListeningLoop()
        }
        return START_STICKY
    }

    private fun startForegroundCompat(): Boolean = runCatching {
        val stopIntent = Intent(this, AnshWakeWordService::class.java).apply { action = ACTION_STOP }
        val stopPi = PendingIntent.getService(
            this,
            9101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val openIntent = Intent(this, NativeMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationTemplates.EXTRA_ROUTE, "automation")
        }
        val openPi = PendingIntent.getActivity(
            this,
            9102,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ansh)
            .setColor(ContextCompat.getColor(this, R.color.ansh_accent))
            .setContentTitle("ANSH is listening")
            .setContentText("Say “Ansh”, “Hey Ansh”, “Listen”, “Suno” or “AI”")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPi)
            .addAction(0, "Stop", stopPi)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        true
    }.getOrDefault(false)

    private fun startListeningLoop() {
        if (!active) return
        main.post {
            if (!active) return@post
            destroyRecognizer()
            if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                stopSelfClean()
                return@post
            }
            val sr = runCatching { SpeechRecognizer.createSpeechRecognizer(this) }.getOrNull()
            if (sr == null) {
                scheduleRestart(1_200L)
                return@post
            }
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit

                override fun onPartialResults(partialResults: Bundle?) {
                    checkMatches(partialResults)
                }

                override fun onResults(results: Bundle?) {
                    if (!checkMatches(results)) {
                        scheduleRestart(250L)
                    }
                }

                override fun onError(error: Int) {
                    val delayMs = when (error) {
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1_200L
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> 1_500L
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            stopSelfClean()
                            return
                        }
                        else -> 400L
                    }
                    scheduleRestart(delayMs)
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            runCatching { sr.startListening(intent) }.onFailure {
                scheduleRestart(1_000L)
            }
        }
    }

    private fun checkMatches(bundle: Bundle?): Boolean {
        val list = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: return false
        val hit = list.firstOrNull { matchesWakePhrase(it) } ?: return false
        val now = System.currentTimeMillis()
        if (now - lastTriggerMs < COOLDOWN_MS) return false
        lastTriggerMs = now
        playCue()
        // Stop recognizer immediately so Gemini Live gets exclusive microphone access.
        destroyRecognizer()
        val open = Intent(this, NativeMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationTemplates.EXTRA_ROUTE, "voice")
            putExtra(EXTRA_WAKE_TRIGGERED, true)
            putExtra(EXTRA_WAKE_PHRASE, hit)
        }
        // Android 10-15 BAL may block background startActivity; always post a tappable cue notification too.
        val opened = runCatching { startActivity(open); true }.getOrDefault(false)
        if (!opened) {
            postWakeTriggerNotification(open, hit)
        }
        // Start Gemini Live straight from our active foreground-mic service so wake works while minimized!
        val hasGeminiKey = runCatching {
            !com.ansh.ai.data.repository.SecretKeyRepository(this).readForRequest("geminiKey").isNullOrBlank()
        }.getOrDefault(false)
        if (hasGeminiKey) {
            runCatching {
                val prefs = com.ansh.ai.data.preferences.AnshPreferences(this)
                val engine = com.ansh.ai.platform.voice.AnshVoiceHub.getOrCreate(this)
                engine.setMuted(false)
                engine.startLiveSession(prefs.speechLanguage, streamMic = true)
            }
        } else {
            // Keep wake loop alive if key isn't configured yet and the user didn't jump into the UI.
            scheduleRestart(COOLDOWN_MS)
        }
        return true
    }

    private fun postWakeTriggerNotification(openIntent: Intent, phrase: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(WAKE_HIT_CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(WAKE_HIT_CHANNEL_ID, "ANSH Wake Triggers", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Alerts when ANSH hears your wake word while minimized."
                },
            )
        }
        val pi = PendingIntent.getActivity(
            this,
            9109,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(this, WAKE_HIT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ansh)
            .setColor(ContextCompat.getColor(this, R.color.ansh_accent))
            .setContentTitle("ANSH is listening")
            .setContentText("Heard \"$phrase\" — tap to open live view")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { nm.notify(WAKE_HIT_NOTIF_ID, n) }
    }

    private fun scheduleRestart(delayMs: Long) {
        if (!active || restartScheduled) return
        restartScheduled = true
        main.postDelayed({
            restartScheduled = false
            if (active) startListeningLoop()
        }, delayMs)
    }

    private fun destroyRecognizer() {
        val sr = recognizer
        recognizer = null
        if (sr != null) {
            runCatching { sr.cancel() }
            runCatching { sr.destroy() }
        }
    }

    private fun playCue() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 65)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP, 80)
            main.postDelayed({ runCatching { tg.release() } }, 180L)
        }
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(35, 110))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(35)
            }
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "ANSH Wake Word", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Active while listening for Ansh, Hey Ansh, Listen, Suno or AI."
                setShowBadge(false)
            },
        )
    }

    private fun stopSelfClean() {
        active = false
        _running.value = false
        main.removeCallbacksAndMessages(null)
        destroyRecognizer()
        stopSelf()
    }

    override fun onDestroy() {
        active = false
        _running.value = false
        main.removeCallbacksAndMessages(null)
        destroyRecognizer()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "ansh_custom_wakeword"
        const val WAKE_HIT_CHANNEL_ID = "ansh_wake_trigger"
        const val NOTIF_ID = 8202
        const val WAKE_HIT_NOTIF_ID = 8203
        const val ACTION_STOP = "com.ansh.ai.wake.STOP"
        const val EXTRA_WAKE_TRIGGERED = "com.ansh.ai.EXTRA_WAKE_TRIGGERED"
        const val EXTRA_WAKE_PHRASE = "com.ansh.ai.EXTRA_WAKE_PHRASE"
        private const val COOLDOWN_MS = 3_500L

        val SUPPORTED_PHRASES = listOf("Ansh", "Hey Ansh", "Listen", "Suno", "AI")

        private val PHRASE_REGEX = Regex(
            "\\b(hey\\s+ansh|hi\\s+ansh|ok\\s+ansh|ansh|ans|listen|suno(\\s+ai|\\s+ansh)?|ai)\\b|अंश|सुनो|हे\\s+अंश",
            RegexOption.IGNORE_CASE,
        )

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        fun matchesWakePhrase(text: String): Boolean =
            PHRASE_REGEX.containsMatchIn(text.trim())

        fun start(context: Context) {
            val intent = Intent(context, AnshWakeWordService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, AnshWakeWordService::class.java).apply { action = ACTION_STOP }
            runCatching { context.startService(intent) }
            runCatching { context.stopService(Intent(context, AnshWakeWordService::class.java)) }
        }
    }
}
