package com.ansh.ai.notifications

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.ansh.ai.NativeMainActivity
import com.ansh.ai.R

/**
 * Pure builders for native Android notification templates:
 * - Collapsed & expanded (`BigTextStyle`)
 * - `BigPictureStyle` (real bitmap only, graceful fallback)
 * - `CallStyle` (legitimate call states only)
 * - Progress (determinate & indeterminate + cancel action)
 * - Actions (`Open`, `Dismiss`, `Mark as done`, `Cancel`) + `RemoteInput` inline reply
 *
 * Uses the monochrome dot-matrix "A" icon (`R.drawable.ic_stat_ansh`) and ANSH amber accent.
 */
object NotificationTemplates {
    const val GROUP_KEY = "com.ansh.ai.NOTIFICATIONS"
    const val KEY_REPLY_TEXT = "ansh_inline_reply_text"

    private fun accentColor(context: Context): Int =
        ContextCompat.getColor(context, R.color.ansh_accent)

    private fun openAppIntent(context: Context, requestCode: Int, targetRoute: String = "chat"): PendingIntent {
        val intent = Intent(context, NativeMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ROUTE, targetRoute)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun actionReceiverIntent(
        context: Context,
        requestCode: Int,
        action: String,
        notificationId: Int,
        mutableForRemoteInput: Boolean = false,
    ): PendingIntent {
        val intent = Intent(context, NotificationActions::class.java).apply {
            this.action = action
            putExtra(NotificationActions.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(NotificationActions.EXTRA_ACTION_TOKEN, "$action:$notificationId:${System.currentTimeMillis() / 5_000}")
        }
        val mutability = if (mutableForRemoteInput && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_IMMUTABLE
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or mutability,
        )
    }

    /** Collapsed + expanded BigText reply notification with inline RemoteInput reply and real actions. */
    fun assistantReply(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        allowInlineReply: Boolean = true,
    ): Notification {
        val shortPreview = if (message.length > 90) message.take(87) + "..." else message
        val builder = NotificationCompat.Builder(context, NotificationChannels.REPLIES)
            .setSmallIcon(R.drawable.ic_stat_ansh)
            .setColor(accentColor(context))
            .setContentTitle(title)
            .setContentText(shortPreview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setGroup(GROUP_KEY)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openAppIntent(context, notificationId + 10, "chat"))
            .addAction(
                R.drawable.ic_stat_ansh,
                "Mark done",
                actionReceiverIntent(context, notificationId + 11, NotificationActions.ACTION_MARK_DONE, notificationId),
            )
            .addAction(
                0,
                "Dismiss",
                actionReceiverIntent(context, notificationId + 12, NotificationActions.ACTION_DISMISS, notificationId),
            )

        if (allowInlineReply) {
            val remoteInput = RemoteInput.Builder(KEY_REPLY_TEXT)
                .setLabel("Reply to ANSH...")
                .build()
            val replyAction = NotificationCompat.Action.Builder(
                R.drawable.ic_stat_ansh,
                "Reply",
                actionReceiverIntent(
                    context,
                    notificationId + 13,
                    NotificationActions.ACTION_REPLY,
                    notificationId,
                    mutableForRemoteInput = true,
                ),
            )
                .addRemoteInput(remoteInput)
                .setAllowGeneratedReplies(true)
                .build()
            builder.addAction(replyAction)
        }
        return builder.build()
    }

    /** BigPictureStyle notification — falls back gracefully to BigTextStyle when [image] is null. */
    fun pictureUpdate(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        image: Bitmap?,
    ): Notification {
        val style = if (image != null) {
            NotificationCompat.BigPictureStyle()
                .bigPicture(image)
                .bigLargeIcon(null as Bitmap?)
                .setSummaryText(body)
        } else {
            NotificationCompat.BigTextStyle().bigText(body)
        }
        return NotificationCompat.Builder(context, NotificationChannels.ALERTS)
            .setSmallIcon(R.drawable.ic_stat_ansh)
            .setColor(accentColor(context))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(style)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setGroup(GROUP_KEY)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, notificationId + 20, "home"))
            .addAction(
                0,
                "Open",
                openAppIntent(context, notificationId + 21, "home"),
            )
            .build()
    }

    /** Determinate / indeterminate progress notification with real cancellation support. */
    fun taskProgress(
        context: Context,
        notificationId: Int,
        title: String,
        detail: String,
        progress: Int,
        max: Int,
        indeterminate: Boolean,
        finished: Boolean = false,
        failed: Boolean = false,
    ): Notification {
        val builder = NotificationCompat.Builder(context, NotificationChannels.PROGRESS)
            .setSmallIcon(R.drawable.ic_stat_ansh)
            .setColor(accentColor(context))
            .setContentTitle(title)
            .setContentText(detail)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setGroup(GROUP_KEY)
            .setOnlyAlertOnce(true)
            .setOngoing(!finished && !failed)
            .setAutoCancel(finished || failed)
            .setContentIntent(openAppIntent(context, notificationId + 30, "automation"))

        if (!finished && !failed) {
            builder.setProgress(max.coerceAtLeast(0), progress.coerceIn(0, max.coerceAtLeast(1)), indeterminate)
            builder.addAction(
                0,
                "Cancel",
                actionReceiverIntent(context, notificationId + 31, NotificationActions.ACTION_CANCEL_TASK, notificationId),
            )
        } else {
            builder.setProgress(0, 0, false)
        }
        return builder.build()
    }

    /**
     * Native `CallStyle` template for legitimate incoming or ongoing call states only.
     * Never invoked for simulated/fake calls.
     */
    fun callNotification(
        context: Context,
        notificationId: Int,
        callerName: String,
        isIncoming: Boolean,
        answerIntent: PendingIntent?,
        declineOrHangUpIntent: PendingIntent,
    ): Notification {
        val person = Person.Builder()
            .setName(callerName)
            .setImportant(true)
            .build()
        val style = if (isIncoming && answerIntent != null) {
            NotificationCompat.CallStyle.forIncomingCall(person, declineOrHangUpIntent, answerIntent)
        } else {
            NotificationCompat.CallStyle.forOngoingCall(person, declineOrHangUpIntent)
        }
        return NotificationCompat.Builder(context, NotificationChannels.CALLS)
            .setSmallIcon(R.drawable.ic_stat_ansh)
            .setColor(accentColor(context))
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setContentIntent(openAppIntent(context, notificationId + 40, "voice"))
            .build()
    }

    const val EXTRA_ROUTE = "com.ansh.ai.EXTRA_ROUTE"
}
