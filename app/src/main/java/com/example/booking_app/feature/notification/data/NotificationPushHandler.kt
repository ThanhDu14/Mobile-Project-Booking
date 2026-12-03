package com.example.booking_app.feature.notification.data

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.session.SessionState
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Shared dispatch path for FCM service and local payload injection tests. */
class NotificationPushHandler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val session: SessionManager,
    private val channels: NotificationChannels,
    private val renderer: NotificationPushRenderer,
) {
    suspend fun handle(data: Map<String, String>, hasNotificationBlock: Boolean = false): Boolean {
        if (hasNotificationBlock) return false
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        val uid = session.awaitPushUid() ?: return false
        val push = NotificationPushPolicy.parse(data, uid, manager.areNotificationsEnabled()) ?: return false
        channels.ensureCreated()
        if (manager.getNotificationChannel(NotificationChannels.GENERAL_ID)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val notification = renderer.build(push)
        if (session.currentUid() != push.recipientUid || !manager.areNotificationsEnabled()) return false
        return try {
            manager.notify("notification:${push.recipientUid}:${push.notificationId}", 0, notification)
            true
        } catch (_: SecurityException) { false }
    }
}

// A data message can start the process before FirebaseSessionManager restores its session.
// Wait only for the existing bootstrap and still require a settled, matching account.
internal suspend fun SessionManager.awaitPushUid(): String? {
    if (sessionState.value == SessionState.Loading) {
        withTimeoutOrNull(3_000) { sessionState.first { it != SessionState.Loading } } ?: return null
    }
    return currentUid()
}
