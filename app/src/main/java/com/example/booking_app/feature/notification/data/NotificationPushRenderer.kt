package com.example.booking_app.feature.notification.data

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.example.booking_app.MainActivity
import com.example.booking_app.R
import com.example.booking_app.feature.notification.domain.NotificationPreview
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class NotificationPushRenderer @Inject constructor(@ApplicationContext private val context: Context) {
    fun build(push: NotificationPush, preview: NotificationPreview? = null): Notification {
        val uri = Uri.Builder().scheme("smashnow").authority("notifications").appendPath(push.recipientUid).appendPath(push.notificationId).build()
        val pending = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java).apply {
            data = uri
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val appName = context.getString(R.string.app_name)
        val genericBody = context.getString(R.string.notification_push_generic)
        val previewBody = if (preview?.imageOnly == true) context.getString(R.string.chat_preview_image) else preview?.body.orEmpty()
        val title = preview?.title.orEmpty().ifBlank { appName }
        val body = previewBody.ifBlank { genericBody }
        fun builder(title: String, body: String) = NotificationCompat.Builder(context, NotificationChannels.GENERAL_ID)
            .setSmallIcon(R.drawable.ic_notifications_none_24).setContentTitle(title).setContentText(body)

        val notification = builder(title, body)
            .setPublicVersion(builder(appName, genericBody).build())
            .setAutoCancel(true)
            .setContentIntent(pending)
        if (title != appName || body != genericBody) {
            // SECRET hides the whole preview even when Android allows private lock-screen content.
            notification.setVisibility(NotificationCompat.VISIBILITY_SECRET)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        } else {
            notification.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        }
        return notification.build()
    }
}
