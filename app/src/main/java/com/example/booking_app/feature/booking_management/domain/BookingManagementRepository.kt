package com.example.booking_app.feature.booking_management.domain

import kotlinx.coroutines.flow.Flow

interface BookingManagementRepository {
    suspend fun getRangePage(range: BookingRange, cursor: String?): BookingRangePage =
        throw UnsupportedOperationException("Range queries unavailable")
    suspend fun getPage(tab: BookingTab, cursor: String?, pageSize: Int): BookingPage
    /** Emits when a tab's membership or ordering may have changed. Discard loaded pages and
     * cursors and reload from the first page; this is not a stream of individual page updates.
     * Changes that move a booking between tabs must invalidate both affected tabs.
     */
    fun observeTabInvalidations(tab: BookingTab): Flow<Unit>
    fun observeBooking(bookingId: String): Flow<BookingDetail?>
    /** Revalidate a saved assistant action against server data rather than an offline snapshot. */
    suspend fun getBookingFromServer(bookingId: String): BookingDetail? = throw UnsupportedOperationException("Server booking read unavailable")
    fun observeGroup(recurringGroupId: String): Flow<RecurringBookingGroup?>
    /** A non-authoritative estimate, never an input to cancellation. */
    suspend fun estimateQuote(bookingId: String): RefundPolicyQuote
    suspend fun cancelBooking(request: CancelBookingRequest): CancellationResult
    suspend fun cancelRemainingGroup(request: CancelGroupRequest): CancellationResult
    fun observeTabCounts(): Flow<Map<BookingTab, Int>> = kotlinx.coroutines.flow.flowOf(emptyMap())
}

/** Epoch milliseconds, inclusive start and exclusive end. */
data class BookingRange(val from: Long, val until: Long) {
    init { require(until > from && Math.subtractExact(until, from) <= 366L * 86400000) }
}

/** A session may have a payment status without an allocated share of the group invoice. */
data class BookingRangeRow(
    val bookingId: String, val userId: String, val venueId: String, val venueName: String,
    val startAtMillis: Long, val createdAtMillis: Long, val updatedAtMillis: Long,
    val status: RefundPolicy.Status, val paymentStatus: PaymentStatus, val finance: BookingFinance?
) {
    constructor(row: BookingDetail) : this(row.bookingId, row.userId, row.venueId, row.venueSnapshot.name,
        row.startAtMillis, row.createdAtMillis, row.updatedAtMillis, row.status, row.finance.paymentStatus, row.finance)
}
data class BookingRangePage(val bookings: List<BookingRangeRow>, val nextCursor: String?)
