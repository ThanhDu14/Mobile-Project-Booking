package com.example.booking_app.feature.assistant.data

import com.example.booking_app.core.assistant.*
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.booking_management.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

internal class DomainAssistantPolicyReader(
    private val bookings: BookingManagementRepository,
    private val session: SessionManager,
    private val clock: AppClock
) {
    suspend fun quote(id: String): AssistantPresentation {
        val uid = session.currentUid()
        val unavailable = AssistantPresentation.create("Chưa thể ước tính hoàn tiền. Hãy kiểm tra trong Lịch đặt.",
            actions = listOf(AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)), checkedAtMillis = clock.now(),
            sourceVersion = "060", complete = true)
        if (uid == null || !id.matches(Regex("[A-Za-z0-9_-]{1,128}"))) return unavailable
        return try {
            withTimeoutOrNull(7500) {
                val row = bookings.getBookingFromServer(id) ?: return@withTimeoutOrNull unavailable
                if (row.userId != uid || row.bookingId != id || session.currentUid() != uid) return@withTimeoutOrNull unavailable
                val estimate = bookings.estimateQuote(id)
                val fresh = bookings.getBookingFromServer(id)
                if (fresh != row || session.currentUid() != uid || estimate.paidAmount != row.finance.paidAmount)
                    return@withTimeoutOrNull unavailable
                PolicyAssistantUseCase.present(row, estimate, clock.now())
            } ?: unavailable
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            unavailable
        }
    }
}
