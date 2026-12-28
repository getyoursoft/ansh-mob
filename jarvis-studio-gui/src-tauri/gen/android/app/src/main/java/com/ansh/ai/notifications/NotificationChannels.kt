package com.ansh.ai.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/** Registers all native ANSH notification channels with explicit Android importance levels. */
object NotificationChannels {
    const val ASSISTANT = "ansh_assistant"
    const val REPLIES = "ansh_replies"
    const val PROGRESS = "ansh_progress"
    const val ALERTS = "ansh_alerts"
    const val CALLS = "ansh_calls"

    fun ensureAll(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                ASSISTANT,
                "ANSH Assistant",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Assistant summaries, reminders, and quick actions."
            },
            NotificationChannel(
                REPLIES,
                "ANSH Replies",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Direct AI responses with inline reply support."
            },
            NotificationChannel(
                PROGRESS,
                "ANSH Background Progress",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Progress updates for downloads and background operations."
                setShowBadge(false)
            },
            NotificationChannel(
                ALERTS,
                "ANSH Alerts & Images",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Rich alerts and image notifications."
            },
            NotificationChannel(
                CALLS,
                "ANSH Calls",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Legitimate incoming and ongoing call notifications only."
            },
        )
        nm.createNotificationChannels(channels)
    }
}
