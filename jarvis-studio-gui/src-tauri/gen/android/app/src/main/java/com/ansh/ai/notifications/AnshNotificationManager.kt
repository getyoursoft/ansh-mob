package com.ansh.ai.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** Central entry point enforcing channels, Android 13+ permission checks, and lifecycle hygiene. */
object AnshNotificationManager {
    const val ID_REPLY = 8101
    const val ID_PICTURE = 8102
    const val ID_PROGRESS = 8103
    const val ID_CALL = 8104

    fun canPost(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun initialize(context: Context) {
        NotificationChannels.ensureAll(context)
    }

    fun postAssistantReply(
        context: Context,
        notificationId: Int = ID_REPLY,
        title: String = "ANSH",
        message: String,
        allowInlineReply: Boolean = true,
    ): Boolean {
        if (!canPost(context)) return false
        NotificationChannels.ensureAll(context)
        val notification = NotificationTemplates.assistantReply(
            context = context,
            notificationId = notificationId,
            title = title,
            message = message,
            allowInlineReply = allowInlineReply,
        )
        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }

    fun postPictureUpdate(
        context: Context,
        title: String,
        body: String,
        image: Bitmap?,
        notificationId: Int = ID_PICTURE,
    ): Boolean {
        if (!canPost(context)) return false
        NotificationChannels.ensureAll(context)
        val notification = NotificationTemplates.pictureUpdate(
            context = context,
            notificationId = notificationId,
            title = title,
            body = body,
            image = image,
        )
        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }

    fun postTaskProgress(
        context: Context,
        title: String,
        detail: String,
        progress: Int,
        max: Int = 100,
        indeterminate: Boolean = false,
        finished: Boolean = false,
        failed: Boolean = false,
        notificationId: Int = ID_PROGRESS,
    ): Boolean {
        if (!canPost(context)) return false
        NotificationChannels.ensureAll(context)
        val notification = NotificationTemplates.taskProgress(
            context = context,
            notificationId = notificationId,
            title = title,
            detail = detail,
            progress = progress,
            max = max,
            indeterminate = indeterminate,
            finished = finished,
            failed = failed,
        )
        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }

    /** Posts a native CallStyle notification ONLY for legitimate active/incoming calls. */
    fun postCall(
        context: Context,
        callerName: String,
        isIncoming: Boolean,
        answerIntent: PendingIntent?,
        declineOrHangUpIntent: PendingIntent,
        notificationId: Int = ID_CALL,
    ): Boolean {
        if (!canPost(context)) return false
        NotificationChannels.ensureAll(context)
        val notification = NotificationTemplates.callNotification(
            context = context,
            notificationId = notificationId,
            callerName = callerName,
            isIncoming = isIncoming,
            answerIntent = answerIntent,
            declineOrHangUpIntent = declineOrHangUpIntent,
        )
        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }

    fun cancel(context: Context, notificationId: Int) {
        runCatching { NotificationManagerCompat.from(context).cancel(notificationId) }
    }
}
