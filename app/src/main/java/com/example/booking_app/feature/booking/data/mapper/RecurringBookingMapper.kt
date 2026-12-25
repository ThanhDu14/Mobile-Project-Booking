package com.example.booking_app.feature.booking.data.mapper

import com.example.booking_app.feature.booking.data.model.BookingSessionDto
import com.example.booking_app.feature.booking.data.model.RecurringGroupDto
import com.example.booking_app.feature.booking.domain.model.RecurringConfig
import com.example.booking_app.feature.booking.domain.model.RecurringSession
import com.example.booking_app.feature.booking.domain.model.RecurringSessionStatus
import com.example.booking_app.feature.booking.domain.model.RecurringSummary
import com.example.booking_app.feature.payment.domain.PaymentCalculator
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.UUID

object RecurringBookingMapper {

    val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")

    fun toRecurringGroupDto(
        recurringGroupId: String,
        config: RecurringConfig,
        venueName: String,
        sessions: List<RecurringSession>,
        summary: RecurringSummary,
        userId: String,
        requestId: String,
        holdExpiresAtMillis: Long,
        createdAtMillis: Long = System.currentTimeMillis()
    ): RecurringGroupDto {
        val validSessions = sessions.filter(RecurringSession::isIncluded)
        val startDateStr = validSessions.minOfOrNull { it.date }?.format(DATE_FORMATTER) ?: ""
        val endDateStr = validSessions.maxOfOrNull { it.date }?.format(DATE_FORMATTER) ?: ""

        return RecurringGroupDto(
            id = recurringGroupId,
            userId = userId,
            venueId = config.venueId,
            venueName = venueName,
            daysOfWeek = config.daysOfWeek,
            startTime = config.startTime,
            endTime = config.endTime,
            startDate = startDateStr,
            endDate = endDateStr,
            totalSessions = summary.validSessions.size,
            subtotal = summary.subtotalAmount,
            discount = 0L,
            total = summary.subtotalAmount,
            depositAmount = summary.depositAmount,
            paymentStatus = "PENDING",
            status = "HOLD",
            holdExpiresAt = Timestamp(Date(holdExpiresAtMillis)),
            requestId = requestId,
            createdAt = Timestamp(Date(createdAtMillis))
        )
    }

    /** Làm tròn cọc một lần cho nhóm, bù phần lẻ từ buổi cuối như máy chủ 050. */
    fun sessionDeposits(summary: RecurringSummary): List<Long> {
        val prices = summary.validSessions.map { it.price }
        val subtotal = summary.subtotalAmount
        val deposit = summary.depositAmount
        if (deposit == 0L) return prices.map { 0L }
        require(deposit in 1..subtotal && prices.sum() == subtotal && prices.all { it >= 0 })
        val shares = prices.map { (it.toBigInteger() * deposit.toBigInteger() / subtotal.toBigInteger()).toLong() }.toMutableList()
        var left = deposit - shares.sum()
        for (i in shares.indices.reversed()) {
            if (left == 0L) break
            val extra = minOf(left, prices[i] - shares[i])
            shares[i] += extra
            left -= extra
        }
        return shares
    }

    fun toBookingSessionDto(
        session: RecurringSession,
        recurringGroupId: String,
        userId: String,
        venueId: String,
        bookingId: String = UUID.randomUUID().toString(),
        depositAmount: Long = PaymentCalculator.deposit(session.price)
    ): BookingSessionDto {
        return BookingSessionDto(
            id = bookingId,
            recurringGroupId = recurringGroupId,
            userId = userId,
            venueId = venueId,
            courtId = session.courtId,
            courtName = session.courtName,
            date = session.date.format(DATE_FORMATTER),
            startTime = session.startTime,
            endTime = session.endTime,
            slotIds = session.slotIds,
            status = "HOLD",
            price = session.price,
            depositAmount = depositAmount
        )
    }

    fun toDomainSession(dto: BookingSessionDto, surfaceType: String = ""): RecurringSession {
        val date = LocalDate.parse(dto.date, DATE_FORMATTER)
        val status = when (dto.status.uppercase()) {
            "HOLD", "HELD" -> RecurringSessionStatus.HELD
            "MUST_SKIP" -> RecurringSessionStatus.MUST_SKIP
            "EXCLUDED" -> RecurringSessionStatus.EXCLUDED
            "SUGGEST_CHANGE_COURT" -> RecurringSessionStatus.SUGGEST_CHANGE_COURT
            else -> RecurringSessionStatus.AVAILABLE
        }
        return RecurringSession(
            date = date,
            dayOfWeek = date.dayOfWeek.value,
            startTime = dto.startTime,
            endTime = dto.endTime,
            courtId = dto.courtId,
            courtName = dto.courtName,
            surfaceType = surfaceType,
            slotIds = dto.slotIds,
            price = dto.price,
            status = status,
            originalCourtId = dto.courtId,
            suggestedCourts = emptyList(),
            isExcluded = status == RecurringSessionStatus.EXCLUDED
        )
    }
}
