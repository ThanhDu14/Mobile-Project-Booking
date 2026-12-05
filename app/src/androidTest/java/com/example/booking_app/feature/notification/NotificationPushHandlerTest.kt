package com.example.booking_app.feature.notification

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.test.core.app.ApplicationProvider
import com.example.booking_app.core.session.*
import com.example.booking_app.feature.notification.data.*
import com.example.booking_app.feature.notification.domain.NotificationCursor
import com.example.booking_app.feature.notification.domain.NotificationPage
import com.example.booking_app.feature.notification.domain.NotificationPreview
import com.example.booking_app.feature.notification.domain.NotificationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Injects data into the exact service handler; does not use the FCM transport. */
class NotificationPushHandlerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private class Session(var uid: String?) : SessionManager {
        override val sessionState = MutableStateFlow<SessionState>(SessionState.SignedOut(null))
        override val isGuest = MutableStateFlow(false)
        override suspend fun refresh(forceTokenRefresh: Boolean) {}
        override suspend fun signOut() { uid = null }
        override fun currentUid() = uid
        override fun currentAppRole() = AppRole.PLAYER
    }

    private fun handler(session: Session, preview: suspend (String) -> NotificationPreview? = { null }): NotificationPushHandler {
        val inbox = object : NotificationRepository {
            override suspend fun loadPushPreview(id: String) = preview(id)
            override suspend fun loadPage(after: NotificationCursor?) = NotificationPage(emptyList(), null)
            override suspend fun markRead(id: String) = error("Posting must not mark a notification read")
            override suspend fun markAllRead() = error("Posting must not mark notifications read")
        }
        return NotificationPushHandler(context, session, NotificationChannels(context), NotificationPushRenderer(context), inbox)
    }

    @Test fun injectedPayloadPostsGenericContentAndRejectsOtherAccountLogoutAndNotificationBlock() = runBlocking {
        assertTrue(context.packageName.endsWith(".adminlocal"))
        assumeTrue(NotificationManagerCompat.from(context).areNotificationsEnabled())
        val session = Session("local-handler")
        val handler = handler(session)
        val data = mapOf("recipientUid" to "local-handler", "notificationId" to "local-one")
        val tag = "notification:local-handler:local-one"
        try {
            assertFalse(handler.handle(data, true))
            assertFalse(handler.handle(data + ("recipientUid" to "other-account")))
            assertTrue(handler.handle(data))
            val deadline = android.os.SystemClock.uptimeMillis() + 3000
            while (manager.activeNotifications.none { it.tag == tag } && android.os.SystemClock.uptimeMillis() < deadline) Thread.sleep(30)
            val posted = manager.activeNotifications.single { it.tag == tag }.notification
            assertEquals("Bạn có thông báo mới", posted.extras.getString(Notification.EXTRA_TEXT))
            assertEquals("Bạn có thông báo mới", posted.publicVersion.extras.getString(Notification.EXTRA_TEXT))
            session.uid = "other-account"
            assertFalse(handler.handle(data))
            session.uid = null
            assertFalse(handler.handle(data))
            assertFalse(handler.handle(mapOf("recipientUid" to "local-handler", "notificationId" to "../bad")))
        } finally { manager.cancel(tag, 0) }
    }
    @Test fun deniedPermissionDoesNotPostInjectedPayload() = runBlocking {
        assumeTrue(!NotificationManagerCompat.from(context).areNotificationsEnabled())
        val session = Session("local-handler")
        val handler = handler(session) { error("Posting without OS permission must not read the inbox") }
        assertFalse(handler.handle(mapOf("recipientUid" to "local-handler", "notificationId" to "denied")))
        assertTrue(manager.activeNotifications.none { it.tag == "notification:local-handler:denied" })
    }

    @Test fun acceptedPreviewIsPostedThenRemovedWhenAccountChanges() = runBlocking {
        assumeTrue(NotificationManagerCompat.from(context).areNotificationsEnabled())
        val uid = "preview-account"
        val tag = "notification:$uid:detail"
        val otherTag = "notification:next-account:keep"
        val session = Session(uid)
        session.sessionState.value = SessionState.SignedIn(uid, AppRole.PLAYER, true)
        val scope = CoroutineScope(coroutineContext + Job())
        val preview = NotificationPreview("Đặt sân thành công", "Chi tiết đơn")
        val handler = handler(session) { id ->
            assertEquals("detail", id)
            preview
        }
        try {
            handler.start(scope)
            assertTrue(handler.handle(mapOf("recipientUid" to uid, "notificationId" to "detail")))
            val posted = manager.activeNotifications.single { it.tag == tag }.notification
            assertEquals(Notification.VISIBILITY_SECRET, posted.visibility)
            assertEquals(preview.body, posted.extras.getCharSequence(Notification.EXTRA_TEXT).toString())

            session.uid = "next-account"
            val next = handler(session) { preview }
            assertTrue(next.handle(mapOf("recipientUid" to "next-account", "notificationId" to "keep")))
            session.sessionState.value = SessionState.SignedIn("next-account", AppRole.PLAYER, true)
            val deadline = android.os.SystemClock.uptimeMillis() + 3000
            while (manager.activeNotifications.any { it.tag == tag } && android.os.SystemClock.uptimeMillis() < deadline) delay(30)
            assertTrue(manager.activeNotifications.none { it.tag == tag })
            assertTrue(manager.activeNotifications.any { it.tag == otherTag })
        } finally {
            scope.cancel()
            manager.cancel(tag, 0)
            manager.cancel(otherTag, 0)
        }
    }

    @Test fun previewLoadFailuresFallBackAndChangedSessionsDoNotPost() = runBlocking {
        assumeTrue(NotificationManagerCompat.from(context).areNotificationsEnabled())
        val uid = "preview-account"
        val failedTag = "notification:$uid:offline"
        val session = Session(uid)
        try {
            val offline = handler(session) { throw java.io.IOException("Offline") }
            assertTrue(offline.handle(mapOf("recipientUid" to uid, "notificationId" to "offline")))
            val generic = manager.activeNotifications.single { it.tag == failedTag }.notification
            assertEquals("Bạn có thông báo mới", generic.extras.getString(Notification.EXTRA_TEXT))
            val switched = handler(session) {
                session.uid = "next-account"
                NotificationPreview("Old title", "Old body")
            }
            assertFalse(switched.handle(mapOf("recipientUid" to uid, "notificationId" to "stale")))
            assertTrue(manager.activeNotifications.none { it.tag == "notification:$uid:stale" })
        } finally {
            manager.cancel(failedTag, 0)
        }
    }
}
