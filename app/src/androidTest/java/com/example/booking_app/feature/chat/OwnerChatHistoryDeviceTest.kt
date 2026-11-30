package com.example.booking_app.feature.chat

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.booking_app.core.session.AppRole
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.session.SessionState
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.chat.data.ChatActionApi
import com.example.booking_app.feature.chat.data.ChatOutbox
import com.example.booking_app.feature.chat.data.FirestoreChatRepository
import com.example.booking_app.feature.chat.domain.model.ChatMessage
import com.example.booking_app.feature.notification.NotificationTestActivity
import com.example.booking_app.feature.notification.NotificationUiFixture
import com.example.booking_app.feature.notification.domain.NotificationPage
import com.example.booking_app.testing.EmulatorAdmin
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

@HiltAndroidTest
class OwnerChatHistoryDeviceTest {
    @get:Rule val hilt = HiltAndroidRule(this)
    @Inject lateinit var actionApi: ChatActionApi
    @Inject lateinit var outbox: ChatOutbox
    @Inject lateinit var clock: AppClock

    @Test
    fun sameTimestampPagesAndLargeReconnectBatchKeepEveryMessage(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assumeTrue("Requires isolated demo package and USB reverse", context.packageName.endsWith(".adminlocal"))
        hilt.inject()
        val options = FirebaseApp.getInstance().options
        val project = checkNotNull(options.projectId)
        check(project.startsWith("demo-"))
        val testId = UUID.randomUUID().toString()
        val app = FirebaseApp.initializeApp(context, options, "chat-history-$testId")
        val auth = FirebaseAuth.getInstance(app).apply { useEmulator("127.0.0.1", 9099) }
        val db = FirebaseFirestore.getInstance(app).apply { useEmulator("127.0.0.1", 8080) }
        val seed = EmulatorAdmin(project, "127.0.0.1:8080")
        val chat = "chats/history_$testId"
        val time = Instant.parse("2026-11-30T00:00:00Z")
        val ids = (0 until 65).map { "page-%02d".format(java.util.Locale.ROOT, it) }
        val arrivals = (0 until 35).map { "new-%02d".format(java.util.Locale.ROOT, it) }
        NotificationUiFixture.reset()
        NotificationUiFixture.response.complete(NotificationPage(emptyList(), null))
        val activity = ActivityScenario.launch(NotificationTestActivity::class.java)
        try {
            withTimeout(90_000) {
                val user = auth.createUserWithEmailAndPassword("history-$testId@example.test", "Chat-Test-Only").await().user!!
                val uid = user.uid
                val session = object : SessionManager {
                    override val sessionState = MutableStateFlow<SessionState>(SessionState.SignedIn(uid, AppRole.OWNER, true))
                    override val isGuest = MutableStateFlow(false)
                    override fun currentUid() = auth.currentUser?.uid
                    override fun currentAppRole() = AppRole.OWNER
                    override suspend fun refresh(forceTokenRefresh: Boolean) = Unit
                    override suspend fun signOut() = auth.signOut()
                }
                seed.put("users/$uid", mapOf("role" to "OWNER", "accountStatus" to "ACTIVE"))
                seed.put(chat, mapOf("type" to "DIRECT", "status" to "ACTIVE", "memberIds" to listOf(uid, "demo-player")))
                fun seedMessage(id: String, createdAt: Instant) {
                    seed.put("$chat/messages/$id", mapOf("senderId" to "demo-player", "text" to id, "status" to "NORMAL", "createdAt" to createdAt))
                }
                ids.forEach { seedMessage(it, time) }
                android.util.Log.i("OwnerChatHistory", "Seeded 65 records")
                val repo = FirestoreChatRepository(db, actionApi, outbox, session, clock)
                val chatId = chat.substringAfter('/')
                val updates = Channel<List<ChatMessage>>(Channel.UNLIMITED)
                val collector = launch(start = CoroutineStart.UNDISPATCHED) { repo.observeMessages(chatId).collect { updates.send(it) } }
                try {
                    val initial = withTimeout(20_000) {
                        var page = updates.receive()
                        while (page.size < 30) page = updates.receive()
                        page
                    }
                    assertEquals(ids.takeLast(30), initial.map { it.id })
                    android.util.Log.i("OwnerChatHistory", "Received initial page from SDK")
                    suspend fun page(anchor: ChatMessage) = repo.loadOlder(chatId, checkNotNull(anchor.createdAt), anchor.id).getOrThrow()
                    val second = page(initial.first())
                    val third = page(second.first())
                    assertEquals(ids, (third + second + initial).map { it.id })
                    assertEquals(emptyList<ChatMessage>(), page(third.first()))
                    android.util.Log.i("OwnerChatHistory", "All 65 persisted IDs found across three pages")

                    db.disableNetwork().await()
                    arrivals.forEach { seedMessage(it, time.plusSeconds(1)) }
                    db.enableNetwork().await()
                    var live = updates.receive()
                    while (live.none { it.id == arrivals.last() }) live = updates.receive()
                    assertEquals(ids.takeLast(30) + arrivals, live.map { it.id })
                    assertEquals(100, (third + second + live).map { it.id }.distinct().size)
                    android.util.Log.i("OwnerChatHistory", "65 paginated messages + 35 after reconnect, 100 distinct document IDs")
                } finally {
                    collector.cancel()
                }
            }
        } finally {
            (ids + arrivals).forEach { seed.delete("$chat/messages/$it") }
            seed.delete(chat)
            auth.currentUser?.let { user ->
                seed.delete("users/${user.uid}")
                user.delete().await()
            }
            db.terminate().await()
            app.delete()
            activity.close()
        }
    }
}
