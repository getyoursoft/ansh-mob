package com.ansh.ai.platform.voice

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
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ansh.ai.NativeMainActivity
import com.ansh.ai.R
import com.ansh.ai.notifications.NotificationTemplates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Compliant `FOREGROUND_SERVICE_MICROPHONE` host that keeps ANSH Gemini Live voice
 * active when the user minimizes ANSH or switches to YouTube, WhatsApp, or Chrome.
 */
class AnshVoiceForegroundService : Service() {

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            AnshVoiceHub.stopActiveVoice()
            _running.value = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            _running.value = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (!startForegroundCompat()) {
            _running.value = false
            stopSelf()
            return START_NOT_STICKY
        }
        _running.value = true
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(): Boolean = runCatching {
        val stopPi = PendingIntent.getService(
            this,
            9201,
            Intent(this, AnshVoiceForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val openPi = PendingIntent.getActivity(
            this,
            9202,
            Intent(this, NativeMainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(NotificationTemplates.EXTRA_ROUTE, "voice")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ansh)
            .setColor(ContextCompat.getColor(this, R.color.ansh_accent))
            .setContentTitle("ANSH Live Voice")
            .setContentText("Listening in background — tap Stop anytime")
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

    override fun onDestroy() {
        _running.value = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "ANSH Live Voice", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Keeps Gemini Live voice active while ANSH runs in the background."
                setShowBadge(false)
            },
        )
    }

    companion object {
        const val CHANNEL_ID = "ansh_live_voice_fg"
        const val NOTIF_ID = 8203
        const val ACTION_STOP = "com.ansh.ai.voice.STOP_FG"

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        fun start(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(
                    context.applicationContext,
                    Intent(context.applicationContext, AnshVoiceForegroundService::class.java),
                )
            }
        }

        fun stop(context: Context) {
            _running.value = false
            runCatching {
                context.applicationContext.stopService(
                    Intent(context.applicationContext, AnshVoiceForegroundService::class.java),
                )
            }
        }
    }
}
