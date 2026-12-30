package com.example.booking_app.feature.booking_management.data

import com.example.booking_app.core.network.FunctionErrors
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.feature.booking.data.time.ServerTimeOffsetProvider
import com.example.booking_app.feature.booking_management.domain.*
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class PlayerCancelBookingWire(
    val bookingId: String? = null,
    val recurringGroupId: String? = null,
    val reason: String,
    val requestId: String
)

@Serializable
private data class PlayerCancelBookingResponse(
    val refundAmount: Long,
    val penaltyAmount: Long,
    val success: Boolean
)

@Singleton
class FirestoreBookingManagementRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val session: SessionManager,
    private val serverTimeOffsetProvider: ServerTimeOffsetProvider,
    private val supabase: SupabaseClient,
    private val functionErrors: FunctionErrors
) : BookingManagementRepository {
    private fun statuses(tab: BookingTab) = when (tab) {
        BookingTab.HOLD -> listOf("HOLD")
        BookingTab.PENDING -> listOf("PENDING")
        BookingTab.UPCOMING -> listOf("CONFIRMED")
        BookingTab.COMPLETED -> listOf("COMPLETED", "NO_SHOW")
        BookingTab.CANCELLED -> listOf("CANCELLED", "REJECTED")
    }
    private fun query(uid: String, tab: BookingTab): Query {
        val sort = bookingSort(tab)
        return firestore.collection("bookings")
            .whereEqualTo("userId", uid).whereIn("status", statuses(tab))
            .orderBy(sort.field, sort.direction)
            .orderBy(FieldPath.documentId(), sort.direction)
    }

    override suspend fun getRangePage(range: BookingRange, cursor: String?): BookingRangePage {
        val uid = requireNotNull(session.currentUid())
        val prefix = "${uid.length}:$uid:${range.from}:${range.until}:"
        var query = firestore.collection("bookings")
            .whereEqualTo("userId", uid)
            .whereGreaterThanOrEqualTo("startAt", Timestamp(java.util.Date(range.from)))
            .whereLessThan("startAt", Timestamp(java.util.Date(range.until)))
            .orderBy("startAt").orderBy(FieldPath.documentId())
        if (cursor != null) {
            require(cursor.startsWith(prefix))
            val (seconds, nanos, id) = cursor.removePrefix(prefix).split(':', limit = 3)
            query = query.startAfter(Timestamp(seconds.toLong(), nanos.toInt()), id)
        }
        // One lookahead document distinguishes exactly 200 sessions from a truncated report.
        val snapshot = query.limit(51L).get(Source.SERVER).await()
        check(session.currentUid() == uid && isAuthoritativeSnapshot(snapshot.metadata.isFromCache, snapshot.metadata.hasPendingWrites()))
        val docs = snapshot.documents.take(50)
        val rows = docs.map { BookingManagementMapper.rangeRow(it.id, requireNotNull(it.data), uid) }
        val next = if (snapshot.size() > 50) {
            val last = docs.last()
            val at = requireNotNull(last.getTimestamp("startAt"))
            "$prefix${at.seconds}:${at.nanoseconds}:${last.id}"
        } else null
        return BookingRangePage(rows, next)
    }

    override suspend fun getPage(tab: BookingTab, cursor: String?, pageSize: Int): BookingPage {
        require(pageSize in 1..100)
        val uid = requireNotNull(session.currentUid()) { "Sign in required" }
        var q = query(uid, tab)
        if (cursor != null) {
            val decoded = BookingPageCursor.decode(cursor, tab, uid)
            q = q.startAfter(decoded.timestamp, decoded.id)
        }
        val (docs, isAuthoritative) = try {
            val res = q.limit((pageSize + 1).toLong()).get(Source.SERVER).await()
            Pair(res.documents, isAuthoritativeSnapshot(res.metadata.isFromCache, res.metadata.hasPendingWrites()))
        } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
            if (e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                val fallbackRes = firestore.collection("bookings")
                    .whereEqualTo("userId", uid)
                    .get(Source.SERVER)
                    .await()
                val targetStatuses = statuses(tab)
                val sort = bookingSort(tab)
                if (tab == BookingTab.HOLD) {
                    serverTimeOffsetProvider.ensureSynced()
                }
                val nowFallback = serverTimeOffsetProvider.now()
                var filtered = fallbackRes.documents.filter { doc ->
                    val statusStr = doc.getString("status") ?: return@filter false
                    if (statusStr !in targetStatuses) return@filter false
                    val data = doc.data ?: return@filter false
                    val detail = try {
                        BookingManagementMapper.map(doc.id, data, uid)
                    } catch (_: Exception) {
                        null
                    } ?: return@filter false
                    if (tab == BookingTab.HOLD && detail.status == RefundPolicy.Status.HOLD) {
                        val expires = detail.holdExpiresAtMillis
                        if (expires == null || expires <= nowFallback) return@filter false
                    }
                    true
                }.sortedWith(Comparator { d1, d2 ->
                    val t1 = (d1.get(sort.field) as? Timestamp)?.seconds ?: 0L
                    val t2 = (d2.get(sort.field) as? Timestamp)?.seconds ?: 0L
                    val cmp = if (sort.direction == Query.Direction.DESCENDING) t2.compareTo(t1) else t1.compareTo(t2)
                    if (cmp != 0) cmp else {
                        if (sort.direction == Query.Direction.DESCENDING) d2.id.compareTo(d1.id) else d1.id.compareTo(d2.id)
                    }
                })
                if (cursor != null) {
                    val decoded = BookingPageCursor.decode(cursor, tab, uid)
                    val idx = filtered.indexOfFirst { it.id == decoded.id }
                    if (idx >= 0 && idx + 1 < filtered.size) {
                        filtered = filtered.subList(idx + 1, filtered.size)
                    } else {
                        filtered = emptyList()
                    }
                }
                Pair(filtered, isAuthoritativeSnapshot(fallbackRes.metadata.isFromCache, fallbackRes.metadata.hasPendingWrites()))
            } else {
                throw e
            }
        }
        check(isAuthoritative) {
            "Booking data is not confirmed by the server"
        }
        check(session.currentUid() == uid) { "Session changed" }
        val page = docs.take(pageSize)
        if (tab == BookingTab.HOLD) {
            serverTimeOffsetProvider.ensureSynced()
        }
        val now = serverTimeOffsetProvider.now()
        val bookings = page.mapNotNull { doc ->
            try {
                val detail = BookingManagementMapper.map(doc.id, requireNotNull(doc.data), uid)
                if (tab == BookingTab.HOLD && detail.status == RefundPolicy.Status.HOLD) {
                    val expires = detail.holdExpiresAtMillis
                    if (expires == null || expires <= now) null else detail
                } else detail
            } catch (_: Exception) {
                null
            }
        }
        val nextCursor = if (docs.size > pageSize) {
            val last = page.last()
            // get() thay vì getTimestamp(): một đơn có trường sắp xếp sai kiểu (từng bị lưu dạng chuỗi) chỉ làm
            // dừng phân trang, không làm hỏng cả tab.
            val timestamp = last.get(bookingSort(tab).field) as? Timestamp
            if (timestamp != null) {
                BookingPageCursor(timestamp, last.id).encode(tab, uid)
            } else null
        } else null
        return BookingPage(bookings, nextCursor)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeTabInvalidations(tab: BookingTab): Flow<Unit> {
        return session.sessionState.map { session.currentUid() }.distinctUntilChanged().flatMapLatest { uid ->
            if (uid == null) flowOf(Unit) else callbackFlow {
                // Snapshot đầu tiên chỉ là dữ liệu hiện có (màn hình vừa tải trang đầu rồi); snapshot xác nhận từ
                // server không kèm thay đổi cũng bỏ qua. Trước đây mỗi lần mở tab tải trang đầu 2–3 lần và danh
                // sách nhảy về đầu dù không đơn nào đổi.
                var initial = true
                val registration = firestore.collection("bookings")
                    .whereEqualTo("userId", uid)
                    .addSnapshotListener { snapshot, error ->
                        if (session.currentUid() != uid || error != null || snapshot == null) return@addSnapshotListener
                        if (initial) {
                            initial = false
                            return@addSnapshotListener
                        }
                        if (snapshot.documentChanges.isNotEmpty()) trySend(Unit)
                    }
                awaitClose { registration.remove() }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeTabCounts(): Flow<Map<BookingTab, Int>> {
        return session.sessionState.map { session.currentUid() }.distinctUntilChanged().flatMapLatest { uid ->
            if (uid == null) flowOf(emptyMap()) else callbackFlow {
                val registration = firestore.collection("bookings")
                    .whereEqualTo("userId", uid)
                    .addSnapshotListener { snapshot, error ->
                        if (session.currentUid() == uid) {
                            if (error != null) {
                                // Ignore error
                            } else if (snapshot != null) {
                                val now = serverTimeOffsetProvider.now()
                                var holdCount = 0
                                var pendingCount = 0
                                var upcomingCount = 0
                                var completedCount = 0
                                var cancelledCount = 0

                                for (doc in snapshot.documents) {
                                    val data = doc.data ?: continue
                                    val detail = try {
                                        BookingManagementMapper.map(doc.id, data, uid)
                                    } catch (_: Exception) {
                                        null
                                    } ?: continue

                                    when (detail.status) {
                                        RefundPolicy.Status.HOLD -> {
                                            val expiresAt = detail.holdExpiresAtMillis
                                            if (expiresAt != null && expiresAt > now) {
                                                holdCount++
                                            }
                                        }
                                        RefundPolicy.Status.PENDING -> pendingCount++
                                        RefundPolicy.Status.CONFIRMED -> upcomingCount++
                                        RefundPolicy.Status.COMPLETED, RefundPolicy.Status.NO_SHOW -> completedCount++
                                        RefundPolicy.Status.CANCELLED, RefundPolicy.Status.REJECTED -> cancelledCount++
                                        RefundPolicy.Status.EXPIRED -> Unit
                                    }
                                }
                                trySend(
                                    mapOf(
                                        BookingTab.HOLD to holdCount,
                                        BookingTab.PENDING to pendingCount,
                                        BookingTab.UPCOMING to upcomingCount,
                                        BookingTab.COMPLETED to completedCount,
                                        BookingTab.CANCELLED to cancelledCount
                                    )
                                )
                            }
                        }
                    }
                awaitClose { registration.remove() }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeBooking(bookingId: String): Flow<BookingDetail?> {
        require(bookingId.isNotBlank() && '/' !in bookingId)
        return session.sessionState.map { session.currentUid() }.distinctUntilChanged().flatMapLatest { uid ->
            if (uid == null) flowOf(null) else callbackFlow {
                val registration = firestore.collection("bookings").document(bookingId).addSnapshotListener { snapshot, error ->
                    if (session.currentUid() == uid) {
                        if (error != null) {
                            close(error)
                        } else if (snapshot == null || !snapshot.exists()) {
                            trySend(null)
                        } else {
                            try {
                                val detail = BookingManagementMapper.map(snapshot.id, requireNotNull(snapshot.data), uid)
                                trySend(detail)
                            } catch (_: Exception) {
                                trySend(null)
                            }
                        }
                    }
                }
                awaitClose { registration.remove() }
            }
        }
    }

    override suspend fun getBookingFromServer(bookingId: String): BookingDetail? {
        require(bookingId.matches(Regex("[A-Za-z0-9_-]{1,128}")))
        val uid = requireNotNull(session.currentUid())
        val doc = firestore.collection("bookings").document(bookingId).get(Source.SERVER).await()
        check(session.currentUid() == uid && isAuthoritativeSnapshot(doc.metadata.isFromCache, doc.metadata.hasPendingWrites()))
        if (!doc.exists()) return null
        return BookingManagementMapper.map(doc.id, requireNotNull(doc.data), uid).takeIf { it.userId == uid }
    }

    override fun observeGroup(recurringGroupId: String): Flow<RecurringBookingGroup?> = callbackFlow {
        require(recurringGroupId.matches(Regex("[A-Za-z0-9_-]{1,128}")))
        val uid = requireNotNull(session.currentUid())
        val group = firestore.collection("recurringGroups").document(recurringGroupId).get(Source.SERVER).await()
        check(group.getString("userId") == uid && group.getString("status") == "DONE")
        val expected = requireNotNull(group.getLong("totalSessions"))
        val venueId = requireNotNull(group.getString("venueId"))
        val paidIds = group.get("paymentSessionIds") as? List<*>
        val registration = firestore.collection("bookings")
            .whereEqualTo("userId", uid).whereEqualTo("recurringGroupId", recurringGroupId)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error)
                } else if (snapshot != null && isAuthoritativeSnapshot(snapshot.metadata.isFromCache, snapshot.metadata.hasPendingWrites())) {
                    runCatching {
                        check(session.currentUid() == uid && snapshot.size().toLong() == expected)
                        val rows = snapshot.documents.map {
                            BookingManagementMapper.map(it.id, requireNotNull(it.data), uid)
                        }.sortedBy { it.startAtMillis }
                        check(rows.all { it.venueId == venueId && it.recurringGroupId == recurringGroupId })
                        if (paidIds != null) check(paidIds.size == rows.size && rows.all { it.bookingId in paidIds })
                        trySend(RecurringBookingGroup(recurringGroupId, rows))
                    }.onFailure { close(it) }
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun estimateQuote(bookingId: String): RefundPolicyQuote {
        require(bookingId.isNotBlank())
        val uid = requireNotNull(session.currentUid()) { "Sign in required" }
        val doc = firestore.collection("bookings").document(bookingId).get(Source.SERVER).await()
        check(isAuthoritativeSnapshot(doc.metadata.isFromCache, doc.metadata.hasPendingWrites())) {
            "Booking data is not confirmed by the server"
        }
        val detail = BookingManagementMapper.map(doc.id, requireNotNull(doc.data), uid)
        serverTimeOffsetProvider.ensureSynced()
        val now = serverTimeOffsetProvider.now()
        val minutesUntilStart = (detail.startAtMillis - now) / 60_000L
        val isEarly = minutesUntilStart >= 240L
        val isEligible = (detail.status == RefundPolicy.Status.PENDING || detail.status == RefundPolicy.Status.CONFIRMED) &&
            detail.checkedInAtMillis == null &&
            now < detail.startAtMillis
        val result = if (isEligible) {
            RefundPolicy.calculate(
                status = detail.status,
                paymentMethod = detail.finance.paymentMethod,
                paidAmount = detail.finance.paidAmount,
                nowMillis = now,
                startMillis = detail.startAtMillis,
                checkedIn = detail.checkedInAtMillis != null
            )
        } else null

        val explanation = when {
            !isEligible -> "Đơn đặt sân hiện tại không đủ điều kiện hủy."
            detail.status == RefundPolicy.Status.PENDING -> "Đơn đang chờ duyệt: hoàn lại 100% số tiền đã trả."
            isEarly -> "Hủy trước 4 giờ: chủ sân hoàn lại 100% số tiền đã chuyển khoản."
            detail.finance.paymentMethod == RefundPolicy.PaymentMethod.TRANSFER_DEPOSIT -> "Hủy trễ (dưới 4 giờ): mất 100% số tiền đã cọc."
            detail.finance.paymentMethod == RefundPolicy.PaymentMethod.TRANSFER_FULL -> "Hủy trễ (dưới 4 giờ): phạt 30% số tiền đã trả, chủ sân hoàn lại phần còn lại."
            else -> "Hủy trước giờ chơi: không phát sinh hoàn tiền."
        }

        return RefundPolicyQuote(
            isEligibleForCancel = isEligible,
            isEarlyCancel = isEarly,
            minutesUntilStart = minutesUntilStart,
            paidAmount = detail.finance.paidAmount,
            penaltyAmount = result?.penaltyAmount ?: 0L,
            refundAmount = result?.refundAmount ?: 0L,
            policyExplanation = explanation
        )
    }

    override suspend fun cancelBooking(request: CancelBookingRequest): CancellationResult {
        require(request.bookingId.isNotBlank()) { "Mã đơn không được để trống" }
        require(request.reason.isNotBlank()) { "Lý do hủy không được để trống" }
        require(request.requestId.isNotBlank()) { "Mã yêu cầu không được để trống" }

        return cancel(PlayerCancelBookingWire(bookingId = request.bookingId, reason = request.reason, requestId = request.requestId))
    }

    override suspend fun cancelRemainingGroup(request: CancelGroupRequest): CancellationResult {
        require(request.recurringGroupId.isNotBlank() && request.reason.isNotBlank() && request.requestId.isNotBlank())
        return cancel(PlayerCancelBookingWire(recurringGroupId = request.recurringGroupId, reason = request.reason, requestId = request.requestId))
    }

    private suspend fun cancel(body: PlayerCancelBookingWire): CancellationResult =
        functionErrors.invokeWithAuthRetry {
            val res = supabase.functions.invoke("player-cancel-booking", body = body)
            val responseText = res.bodyAsText()
            val parsed = Json { ignoreUnknownKeys = true }.decodeFromString<PlayerCancelBookingResponse>(responseText)
            check(parsed.success && parsed.refundAmount >= 0L && parsed.penaltyAmount >= 0L)
            CancellationResult(
                refundAmount = parsed.refundAmount,
                penaltyAmount = parsed.penaltyAmount
            )
        }
}
