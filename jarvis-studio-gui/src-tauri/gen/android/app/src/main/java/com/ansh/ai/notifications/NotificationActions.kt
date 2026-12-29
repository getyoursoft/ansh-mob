package com.ansh.ai.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.ansh.ai.data.preferences.AnshPreferences
import com.ansh.ai.data.repository.ChatRepository
import com.jarvis.phone.AnshNativeFacade
import java.util.Collections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles native notification actions (`RemoteInput` inline reply, Mark done, Dismiss, Cancel).
 * `exported="false"` in AndroidManifest.xml so only our own notifications can invoke it.
 */
class NotificationActions : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (notificationId < 0) return

        // Guard against duplicate deliveries of the exact same action token.
        val token = intent.getStringExtra(EXTRA_ACTION_TOKEN)
        if (!token.isNullOrBlank()) {
            synchronized(handledTokens) {
                if (!handledTokens.add(token)) return
                if (handledTokens.size > 64) {
                    val iterator = handledTokens.iterator()
                    if (iterator.hasNext()) {
                        iterator.next()
                        iterator.remove()
                    }
                }
            }
        }

        when (action) {
            ACTION_DISMISS, ACTION_MARK_DONE -> {
                AnshNotificationManager.cancel(context, notificationId)
            }
            ACTION_CANCEL_TASK -> {
                AnshNativeFacade.triggerEmergencyStop()
                AnshNotificationManager.postTaskProgress(
                    context = context,
                    notificationId = notificationId,
                    title = "ANSH",
                    detail = "Stopped by user.",
                    progress = 0,
                    max = 100,
                    indeterminate = false,
                    failed = true,
                )
            }
            ACTION_REPLY -> {
                val replyText = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(NotificationTemplates.KEY_REPLY_TEXT)
                    ?.toString()
                    ?.trim()
                    .orEmpty()
                if (replyText.isEmpty()) return

                val pending = goAsync()
                scope.launch {
                    try {
                        val prefs = AnshPreferences(context)
                        val repo = ChatRepository(context, prefs)
                        val result = repo.sendMessage(replyText)
                        if (result.isError) {
                            AnshNotificationManager.postAssistantReply(
                                context = context,
                                notificationId = notificationId,
                                title = "ANSH · Retry needed",
                                message = result.content.lineSequence().take(2).joinToString(" "),
                                allowInlineReply = true,
                            )
                        } else {
                            AnshNotificationManager.postAssistantReply(
                                context = context,
                                notificationId = notificationId,
                                title = if (result.providerLabel.isNotBlank()) "ANSH · ${result.providerLabel}" else "ANSH",
                                message = result.content,
                                allowInlineReply = true,
                            )
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_REPLY = "com.ansh.ai.notification.ACTION_REPLY"
        const val ACTION_DISMISS = "com.ansh.ai.notification.ACTION_DISMISS"
        const val ACTION_MARK_DONE = "com.ansh.ai.notification.ACTION_MARK_DONE"
        const val ACTION_CANCEL_TASK = "com.ansh.ai.notification.ACTION_CANCEL_TASK"
        const val EXTRA_NOTIFICATION_ID = "com.ansh.ai.notification.EXTRA_NOTIFICATION_ID"
        const val EXTRA_ACTION_TOKEN = "com.ansh.ai.notification.EXTRA_ACTION_TOKEN"

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val handledTokens: MutableSet<String> = Collections.synchronizedSet(LinkedHashSet())
    }
}
