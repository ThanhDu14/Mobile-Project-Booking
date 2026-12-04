package com.example.booking_app.feature.notification

import android.app.Notification
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.booking_app.R
import com.example.booking_app.feature.notification.data.*
import com.example.booking_app.feature.notification.domain.NotificationPreview
import org.junit.Assert.*
import org.junit.Test

class NotificationPushRendererTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    @Test fun privateAndPublicContentAreGenericAndTapIsImmutable() {
        assertTrue(context.packageName.endsWith(".adminlocal"))
        val notification = NotificationPushRenderer(context).build(NotificationPush("alice", "one"))
        assertEquals(NotificationChannels.GENERAL_ID, notification.channelId)
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        for (version in listOf(notification, notification.publicVersion)) {
            assertEquals(context.getString(R.string.app_name), version.extras.getString(Notification.EXTRA_TITLE))
            assertEquals("Bạn có thông báo mới", version.extras.getString(Notification.EXTRA_TEXT))
        }
        if (android.os.Build.VERSION.SDK_INT >= 31) assertTrue(notification.contentIntent.isImmutable)
        notification.contentIntent.cancel()
    }
    @Test fun distinctInboxAndAccountHaveDistinctTapIntents() {
        val renderer = NotificationPushRenderer(context)
        val one = renderer.build(NotificationPush("alice", "one")).contentIntent
        val two = renderer.build(NotificationPush("alice", "two")).contentIntent
        val other = renderer.build(NotificationPush("bob", "one")).contentIntent
        assertNotEquals(one, two); assertNotEquals(one, other)
        listOf(one, two, other).forEach { it.cancel() }
    }

    @Test fun previewShowsTitleAndExpandableBodyAndIsHiddenOnSecureLockScreen() {
        val preview = NotificationPreview("Đặt sân thành công", "Sân 2, 19:00–20:00")
        val notification = NotificationPushRenderer(context).build(NotificationPush("alice", "one"), preview)
        try {
            assertEquals(Notification.VISIBILITY_SECRET, notification.visibility)
            assertEquals(preview.title, notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
            assertEquals(preview.body, notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
            assertEquals(preview.body, notification.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString())
            assertEquals(context.getString(R.string.app_name), notification.publicVersion.extras.getString(Notification.EXTRA_TITLE))
            assertEquals("Bạn có thông báo mới", notification.publicVersion.extras.getString(Notification.EXTRA_TEXT))
            assertFalse(notification.publicVersion.extras.containsKey(Notification.EXTRA_BIG_TEXT))
        } finally {
            notification.contentIntent.cancel()
        }
    }

    @Test fun photoOnlyChatUsesLocalizedAttachmentText() {
        val preview = NotificationPreview("Tin nhắn mới", "", imageOnly = true)
        val notification = NotificationPushRenderer(context).build(NotificationPush("alice", "photo"), preview)
        try {
            assertEquals(context.getString(R.string.chat_preview_image), notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        } finally {
            notification.contentIntent.cancel()
        }
    }
}
