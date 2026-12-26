package com.example.booking_app.feature.booking.ui

import com.example.booking_app.core.navigation.HoldToPaymentArgs
import com.example.booking_app.feature.booking.domain.model.RecurringHoldResult
import com.example.booking_app.feature.booking.domain.model.RecurringSession
import com.example.booking_app.feature.booking.domain.model.RecurringSessionStatus
import com.example.booking_app.feature.payment.domain.PaymentCalculator
import java.time.format.DateTimeFormatter

internal enum class SessionBadge(val label: String) {
    NONE(""), CONFLICT("Trùng lịch"), CHANGED("Đã đổi sân")
}

internal data class SessionRow(val date: String, val court: String, val price: Long, val badge: SessionBadge) {
    companion object {
        private val format = DateTimeFormatter.ofPattern("dd/MM/yyyy")
        fun from(session: RecurringSession): SessionRow {
            val day = if (session.dayOfWeek == 7) "CN" else "T${session.dayOfWeek + 1}"
            val badge = when {
                session.status == RecurringSessionStatus.SUGGEST_CHANGE_COURT -> SessionBadge.CONFLICT
                session.isCourtChanged -> SessionBadge.CHANGED
                else -> SessionBadge.NONE
            }
            return SessionRow("$day ${session.date.format(format)}", session.courtName, session.price, badge)
        }

        fun fromDetail(detail: String): SessionRow {
            val fields = detail.split('|')
            return SessionRow(fields[3], fields[1], fields[5].toLong(), SessionBadge.valueOf(fields[0]))
        }
    }
}

internal fun recurringPaymentArgs(
    hold: RecurringHoldResult.Success,
    venueId: String,
    venueName: String,
    sessions: List<RecurringSession>
): HoldToPaymentArgs {
    val held = sessions.filter(RecurringSession::isIncluded).sortedBy { it.date }
    val subtotal = held.sumOf { it.price }
    fun time(hhmm: String) = "${hhmm.take(2)}:${hhmm.takeLast(2)}"
    return HoldToPaymentArgs(
        bookingId = hold.recurringGroupId,
        venueId = venueId,
        venueName = venueName.ifEmpty { "Cơ sở cầu lông" },
        isRecurring = true,
        totalSessions = held.size,
        subtotalAmount = subtotal,
        slotIds = held.flatMap { it.slotIds }.toTypedArray(),
        holdExpiresAtMillis = hold.holdExpiresAtMillis,
        depositAmount = PaymentCalculator.deposit(subtotal),
        // Cùng định dạng OrderItems với đặt lẻ. Không chia đều tổng để suy diễn giá buổi.
        courtDetails = held.map { session ->
            val row = SessionRow.from(session)
            val hours = "${time(session.startTime)} – ${time(session.endTime)}"
            listOf(row.badge.name, row.court, session.surfaceType, row.date, hours, row.price.toString())
                .joinToString("|") { it.replace('|', '│') }
        }.toTypedArray()
    )
}
