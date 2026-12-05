package com.example.booking_app.feature.notification.data

import com.example.booking_app.core.network.awaitWithTimeout
import com.example.booking_app.feature.notification.domain.Notification
import com.example.booking_app.feature.notification.domain.NotificationCursor
import com.example.booking_app.feature.notification.domain.NotificationPage
import com.example.booking_app.feature.notification.domain.NotificationPreview
import com.example.booking_app.feature.notification.domain.NotificationRepository
import com.example.booking_app.feature.notification.domain.NotificationType
import com.example.booking_app.core.session.SessionManager
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import java.time.Instant
import java.time.format.DateTimeParseException
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class FirestoreNotificationRepository @Inject constructor(
    private val session: SessionManager,
    private val firestore: FirebaseFirestore,
) : NotificationRepository {
    private sealed interface Cursor : NotificationCursor {
        val uid: String
    }

    private data class SnapshotCursor(override val uid: String, val snapshot: DocumentSnapshot) : Cursor

    private data class MixedCursor(
        override val uid: String,
        val timestamps: StreamCursor = StreamCursor(),
        val legacy: StreamCursor = StreamCursor(),
    ) : Cursor

    private data class StreamCursor(
        val after: DocumentSnapshot? = null,
        val exhausted: Boolean = false,
    ) {
        fun advance(fetched: List<DocumentSnapshot>, shown: Set<String>): StreamCursor {
            val consumed = fetched.filter { it.id in shown }
            return StreamCursor(
                after = consumed.lastOrNull() ?: after,
                exhausted = fetched.size < PAGE_SIZE && consumed.size == fetched.size,
            )
        }
    }

    private fun uid(): String = checkNotNull(session.currentUid()) { "Authentication required" }
    private fun inbox(uid: String) = firestore.collection("users").document(uid).collection("notifications")
    private fun ensureSession(expected: String) { check(uid() == expected) { "Account changed" } }

    override suspend fun loadById(id: String): Notification? {
        require(id.isNotBlank() && '/' !in id)
        val uid = uid()
        val doc = inbox(uid).document(id).get(Source.SERVER).awaitWithTimeout()
        ensureSession(uid)
        return if (doc.exists()) doc.toNotification() else null
    }

    override suspend fun loadPushPreview(id: String): NotificationPreview? {
        val uid = uid()
        val item = loadById(id) ?: return null
        val saved = NotificationPreview(item.title, item.body)
        if (NotificationType.fromStoredValue(item.type) != NotificationType.CHAT_MESSAGE) return saved

        val chatId = item.data["chatId"] as? String ?: return saved
        val messageId = item.data["messageId"] as? String ?: return saved
        if (chatId.isBlank() || '/' in chatId || messageId.isBlank() || '/' in messageId) return saved
        // Firestore Rules authorize a server read of this exact message for the current chat member.
        val chatRef = firestore.collection("chats").document(chatId)
        val (chat, message) = coroutineScope {
            val chat = async { chatRef.get(Source.SERVER).awaitWithTimeout() }
            val message = chatRef.collection("messages").document(messageId).get(Source.SERVER).awaitWithTimeout()
            chat.await() to message
        }
        ensureSession(uid)
        if (!chat.exists() || chat.getString("status") == "DELETED" || !message.exists() || message.getString("status") != "NORMAL") {
            return NotificationPreview(item.title, "")
        }
        val body = message.getString("text").orEmpty().trim()
        return NotificationPreview(item.title, body, imageOnly = body.isEmpty() && !message.getString("imagePath").isNullOrEmpty())
    }

    override suspend fun loadPage(after: NotificationCursor?): NotificationPage {
        val uid = uid()
        if (after != null) require(after is Cursor && after.uid == uid)
        val ordered = inbox(uid).orderBy(CREATED_AT, Query.Direction.DESCENDING)
        if (after is MixedCursor) return loadMixedPage(ordered, after)

        val limited = ordered.limit(PAGE_SIZE)
        val query = if (after is SnapshotCursor) limited.startAfter(after.snapshot) else limited
        val docs = query.get(Source.SERVER).awaitWithTimeout().documents
        ensureSession(uid)
        val full = docs.size == PAGE_SIZE.toInt()
        if (after == null && docs.any { it.get(CREATED_AT) is String }) {
            // Firestore puts strings ahead of timestamps in descending order. Merge both streams by time.
            val (legacy, timestamps) = docs.partition { it.get(CREATED_AT) is String }
            val additional = if (full) readStream(
                ordered, MIN_TIMESTAMP, StreamCursor(timestamps.lastOrNull()), PAGE_SIZE - timestamps.size,
            ) else emptyList()
            ensureSession(uid)
            return mergePage(MixedCursor(uid), timestamps + additional, legacy)
        }
        return NotificationPage(docs.map { it.toNotification() }, if (full) SnapshotCursor(uid, docs.last()) else null)
    }

    private suspend fun loadMixedPage(ordered: Query, cursor: MixedCursor): NotificationPage {
        val (timestamps, legacy) = coroutineScope {
            val timestamps = async { readStream(ordered, MIN_TIMESTAMP, cursor.timestamps) }
            val legacy = readStream(ordered, "", cursor.legacy)
            timestamps.await() to legacy
        }
        ensureSession(cursor.uid)
        return mergePage(cursor, timestamps, legacy)
    }

    private fun mergePage(
        cursor: MixedCursor,
        timestamps: List<DocumentSnapshot>,
        legacy: List<DocumentSnapshot>,
    ): NotificationPage {
        val page = (timestamps + legacy)
            .map { it to it.createdAt() }
            .sortedByDescending { (_, time) -> time }
            .take(PAGE_SIZE.toInt())
        val ids = page.map { (doc, _) -> doc.id }.toSet()
        val next = cursor.copy(
            timestamps = cursor.timestamps.advance(timestamps, ids),
            legacy = cursor.legacy.advance(legacy, ids),
        )
        return NotificationPage(
            page.map { (doc, time) -> doc.toNotification(time) },
            next.takeUnless { it.timestamps.exhausted && it.legacy.exhausted },
        )
    }

    private suspend fun readStream(
        ordered: Query,
        lowerBound: Any,
        cursor: StreamCursor,
        limit: Long = PAGE_SIZE,
    ): List<DocumentSnapshot> {
        if (cursor.exhausted) return emptyList()

        // Firestore's inequality matches only values of the bound's type.
        val limited = ordered.whereGreaterThanOrEqualTo(CREATED_AT, lowerBound).limit(limit)
        val query = cursor.after?.let { limited.startAfter(it) } ?: limited
        return query.get(Source.SERVER).awaitWithTimeout().documents
    }

    private fun DocumentSnapshot.createdAt(): Instant = when (val value = get(CREATED_AT)) {
        is Timestamp -> Instant.ofEpochSecond(value.seconds, value.nanoseconds.toLong())
        is String -> try {
            Instant.parse(value)
        } catch (_: DateTimeParseException) {
            Instant.EPOCH
        }
        else -> Instant.EPOCH
    }

    private fun DocumentSnapshot.toNotification(time: Instant = createdAt()) = Notification(
        id = id,
        type = getString("type").orEmpty(),
        title = getString("title").orEmpty(),
        body = getString("body").orEmpty(),
        data = (get("data") as? Map<*, *>)?.entries
            ?.mapNotNull { (key, value) -> (key as? String)?.let { it to value } }?.toMap().orEmpty(),
        isRead = getBoolean("isRead") == true,
        createdAtMillis = time.toEpochMilli(),
    )

    override suspend fun markRead(id: String) {
        require(id.isNotBlank() && '/' !in id)
        val uid = uid()
        inbox(uid).document(id).update("isRead", true).awaitWithTimeout()
        ensureSession(uid)
    }

    override suspend fun markAllRead() {
        val uid = uid()
        var last: DocumentSnapshot? = null
        do {
            ensureSession(uid)
            var query = inbox(uid).orderBy(CREATED_AT, Query.Direction.DESCENDING).limit(PAGE_SIZE)
            last?.let { query = query.startAfter(it) }
            val docs = query.get(Source.SERVER).awaitWithTimeout().documents
            ensureSession(uid)
            val unread = docs.filter { it.getBoolean("isRead") != true }
            if (unread.isNotEmpty()) {
                val batch = firestore.batch()
                unread.forEach { batch.update(it.reference, "isRead", true) }
                batch.commit().awaitWithTimeout()
            }
            last = docs.lastOrNull()
        } while (docs.size == PAGE_SIZE.toInt())
        ensureSession(uid)
    }

    private companion object {
        const val CREATED_AT = "createdAt"
        const val PAGE_SIZE = 30L
        val MIN_TIMESTAMP = Timestamp(-62_135_596_800L, 0) // Firestore's year 0001 lower bound.
    }
}
