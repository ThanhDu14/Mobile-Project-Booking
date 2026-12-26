package com.example.booking_app.feature.assistant.data

import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.assistant.domain.AssistantReport
import com.example.booking_app.feature.booking_management.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

internal class DomainAssistantMyBookingsReader(
    private val repo: BookingManagementRepository,
    private val session: SessionManager,
    private val clock: AppClock
) {
    suspend fun read(range: BookingRange): AssistantReport {
        val uid = requireNotNull(session.currentUid())
        val rows = linkedMapOf<String, BookingRangeRow>()
        val seen = mutableSetOf<String>()
        var cursor: String? = null
        val complete = withTimeoutOrNull(8000L) {
            repeat(4) {
                check(session.currentUid() == uid)
                val page = try {
                    repo.getRangePage(range, cursor)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (rows.isEmpty()) throw e
                    return@withTimeoutOrNull false
                }
                check(session.currentUid() == uid)
                require(page.bookings.size <= 50)
                for (row in page.bookings) {
                    if (row.userId != uid || row.startAtMillis !in range.from until range.until) continue
                    val old = rows[row.bookingId]
                    if (old == null || row.updatedAtMillis > old.updatedAtMillis) rows[row.bookingId] = row
                }
                val next = page.nextCursor ?: return@withTimeoutOrNull true
                if (!seen.add(next)) return@withTimeoutOrNull false
                cursor = next
            }
            false
        }
        check(session.currentUid() == uid && (complete != null || rows.isNotEmpty()))
        return AssistantReport(rows.values.toList(), complete == true, clock.now(), range)
    }
}
