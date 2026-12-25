package com.example.booking_app.feature.booking.ui

import com.example.booking_app.feature.booking.data.mapper.RecurringBookingMapper
import com.example.booking_app.feature.booking.domain.model.RecurringHoldResult
import com.example.booking_app.feature.booking.domain.model.RecurringSession
import com.example.booking_app.feature.booking.domain.model.RecurringSessionStatus
import com.example.booking_app.feature.booking.domain.usecase.CalculateRecurringPriceUseCase
import com.example.booking_app.feature.payment.ui.OrderItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RecurringPaymentTest {
    private val calculator = CalculateRecurringPriceUseCase()
    private val sessions = List(4) { i ->
        val date = LocalDate.of(2026, 11, 27).plusWeeks(i.toLong())
        RecurringSession(
            date = date, startTime = "1800", endTime = "1900",
            courtId = "court_$i", courtName = "Sân $i", slotIds = listOf("s$i", "t$i"),
            price = 120_000L
        )
    }

    @Test fun skipDoesNotIncreaseCountSubtotalOrDeposit() {
        val skip = sessions.first().copy(status = RecurringSessionStatus.MUST_SKIP, price = 900_000L)
        val excluded = skip.copy(status = RecurringSessionStatus.EXCLUDED)
        val summary = calculator.calculateSummary(sessions + skip + excluded)
        assertEquals(sessions, summary.validSessions)
        assertEquals(480_000L, summary.subtotalAmount)
        assertEquals(144_000L, summary.depositAmount)
        assertEquals(List(4) { 36_000L }, RecurringBookingMapper.sessionDeposits(summary))
        assertFalse(calculator.calculateSummary(sessions.drop(1) + skip).canProceed)
    }

    @Test fun groupRoundsOnceAndBothScreensKeepActualPricesAndExpiry() {
        val rows = sessions.mapIndexed { i, s -> s.copy(price = 151_000L + 2000L * i) }
        val summary = calculator.calculateSummary(rows)
        val deposits = RecurringBookingMapper.sessionDeposits(summary)
        assertEquals(185_000L, deposits.sum())
        val dtos = rows.mapIndexed { i, session ->
            RecurringBookingMapper.toBookingSessionDto(session, "g", "u", "v", depositAmount = deposits[i])
        }
        assertEquals(summary.depositAmount, dtos.sumOf { it.depositAmount })
        assertEquals(45_000L, RecurringBookingMapper.toBookingSessionDto(rows.first(), "g", "u", "v").depositAmount)
        val skip = sessions.first().copy(status = RecurringSessionStatus.MUST_SKIP)
        val args = recurringPaymentArgs(RecurringHoldResult.Success("g", 1234L), "v", "Venue", rows.reversed() + skip)
        assertEquals(1234L, args.holdExpiresAtMillis)
        assertEquals(rows.flatMap { it.slotIds }, args.slotIds.toList())
        assertEquals(summary.subtotalAmount, args.subtotalAmount)
        assertEquals(summary.depositAmount, args.depositAmount)
        assertEquals(rows.map(SessionRow::from), args.courtDetails.map(SessionRow::fromDetail))
        assertTrue(OrderItems.from(args).first().contains("Sân 0"))
    }
}
