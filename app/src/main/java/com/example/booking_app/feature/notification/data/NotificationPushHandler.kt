package com.example.booking_app.feature.notification.data

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import androidx.core.app.NotificationManagerCompat
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.session.SessionState
import com.example.booking_app.feature.notification.domain.NotificationRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Shared dispatch path for FCM service and local payload injection tests. */
@Singleton
class NotificationPushHandler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val session: SessionManager,
    private val channels: NotificationChannels,
    private val renderer: NotificationPushRenderer,
    private val inbox: NotificationRepository,
) {
    fun start(scope: CoroutineScope) {
        scope.launch {
            session.sessionState.collect { state ->
                if (state != SessionState.Loading) cancelPreviousAccountNotifications()
            }
        }
    }

    suspend fun handle(data: Map<String, String>, hasNotificationBlock: Boolean = false): Boolean {
        if (hasNotificationBlock) return false
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        val uid = session.awaitPushUid() ?: return false
        val push = NotificationPushPolicy.parse(data, uid, manager.areNotificationsEnabled()) ?: return false
        channels.ensureCreated()
        if (manager.getNotificationChannel(NotificationChannels.GENERAL_ID)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val preview = try {
            withTimeoutOrNull(PREVIEW_TIMEOUT_MS) { inbox.loadPushPreview(push.notificationId) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        return post(push, renderer.build(push, preview), manager)
    }

    @Synchronized
    private fun post(push: NotificationPush, notification: Notification, manager: NotificationManagerCompat): Boolean {
        if (session.currentUid() != push.recipientUid || !manager.areNotificationsEnabled()) return false
        return try {
            manager.notify(accountTagPrefix(push.recipientUid) + push.notificationId, 0, notification)
            true
        } catch (_: SecurityException) { false }
    }

    @Synchronized
    private fun cancelPreviousAccountNotifications() {
        val activePrefix = session.currentUid()?.let(::accountTagPrefix)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.activeNotifications.forEach { item ->
            val tag = item.tag ?: return@forEach
            if (tag.startsWith(TAG_PREFIX) && (activePrefix == null || !tag.startsWith(activePrefix))) {
                manager.cancel(tag, item.id)
            }
        }
    }

    private fun accountTagPrefix(uid: String) = "$TAG_PREFIX${Uri.encode(uid)}:"

    private companion object {
        const val PREVIEW_TIMEOUT_MS = 2_000L
        const val TAG_PREFIX = "notification:"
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
