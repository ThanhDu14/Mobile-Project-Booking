package com.example.booking_app.feature.assistant

import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.assistant.data.*
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.booking_management.domain.*
import io.mockk.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

internal const val NOW = 1800000000000L
internal fun sampleOrder(id: String = "one") = BookingDetail(
    id, "player", "venue", VenueSnapshot("CLB A", "", null), emptyList(), NOW + 3600000, NOW + 7200000,
    RefundPolicy.Status.CONFIRMED, BookingFinance(120000, 20000, 100000, 30000, 30000, 70000,
        RefundPolicy.PaymentMethod.TRANSFER_DEPOSIT, PaymentStatus.DEPOSITED),
    createdAtMillis = NOW, updatedAtMillis = NOW
)

class AssistantReportTest {
    private val repo = mockk<BookingManagementRepository>()
    private val session = mockk<SessionManager> { every { currentUid() } returns "player" }
    private val clock = mockk<AppClock> { every { now() } returns NOW }
    private fun read() = DomainAssistantMyBookingsReader(repo, session, clock)

    @Test fun calendarBoundariesAndLeapYear() {
        assertEquals(BookingRange(NOW - 30L * 86400000, NOW), MyBookingsAssistantUseCase.range(null, NOW))
        val query = MyBookingsAssistantUseCase.period("Báo cáo từ 01/01/2024 đến 31/12/2024")
        val range = MyBookingsAssistantUseCase.range(query, NOW)
        assertEquals(366L * 86400000, range.until - range.from)
        assertThrows(IllegalArgumentException::class.java) { MyBookingsAssistantUseCase.range("2024-01-01/2025-01-01", NOW) }
    }

    @Test fun fourPagesAtMostAndOnlyExactEndIsComplete() = runTest {
        for (size in listOf(0, 1, 49, 50, 51, 99, 100, 101, 149, 150, 151, 199, 200, 201, 500)) {
            var calls = 0
            coEvery { repo.getRangePage(any(), any()) } answers {
                calls++
                val offset = secondArg<String?>()?.toInt() ?: 0
                BookingRangePage((offset until minOf(size, offset + 50)).map { BookingRangeRow(sampleOrder("s$it")) },
                    (offset + 50).takeIf { it < size }?.toString())
            }
            val result = read().read(BookingRange(NOW, NOW + 86400000))
            assertEquals(size <= 200, result.complete)
            assertEquals(minOf(size, 200), result.rows.size)
            assertTrue(calls in 1..4)
        }
    }

    @Test fun refreshDropsOldCursorAndTimeoutKeepsOnlyCheckedRows() = runTest {
        val row = BookingRangeRow(sampleOrder())
        coEvery { repo.getRangePage(any(), null) } returns BookingRangePage(listOf(row), "after")
        coEvery { repo.getRangePage(any(), "after") } coAnswers { kotlinx.coroutines.delay(12000); error("timeout") }
        val range = BookingRange(NOW, NOW + 86400000)
        val report = read().read(range)
        assertFalse(report.complete)
        assertEquals(listOf(row), report.rows)
        coEvery { repo.getRangePage(any(), null) } returns BookingRangePage(emptyList(), null)
        assertTrue(read().read(range).rows.isEmpty())
    }

    @Test fun partialReportNeverDisplaysAFullRangeTotalOrClaimsEmpty() = runTest {
        val reader = DomainAssistantReader(mockk(), repo, mockk(), session, clock, mockk(), mockk())
        coEvery { repo.getRangePage(any(), null) } returns BookingRangePage(
            listOf(BookingRangeRow(sampleOrder()), BookingRangeRow(sampleOrder("other").copy(userId = "other"))), "cursor")
        coEvery { repo.getRangePage(any(), "cursor") } throws java.io.IOException()
        val result = reader.myBookings("UPCOMING")
        assertFalse(result.complete)
        assertTrue(result.text.contains("Kết quả đang hiển thị"))
        assertEquals("one", result.cards.single().action?.bookingId)
        assertFalse(result.text.contains("Không có đơn"))
        assertTrue(reader.myBookings("2024-01-01/2025-01-01").text.contains("366"))
        coVerify(exactly = 2) { repo.getRangePage(any(), any()) }
    }

    @Test fun allocatedSessionsAreCountedOnceAndUnavailableAmountsStayUnknown() {
        val row = BookingRangeRow(sampleOrder().copy(recurringGroupId = "weekly"))
        val text = BookingReportCalculator.money(listOf(row, row))
        listOf(120000L, 100000L, 30000L, 70000L).forEach { assertTrue(text.contains(AssistantDisplay.money(it))) }
        assertTrue(BookingReportCalculator.money(listOf(row, row.copy(bookingId = "other", finance = null))).contains("chưa rõ"))
        val refund = row.copy(finance = row.finance!!.copy(paymentStatus = PaymentStatus.REFUNDED, refundAmount = 23000))
        assertTrue(BookingReportCalculator.money(listOf(refund)).contains(AssistantDisplay.money(23000)))
        val large = row.copy(finance = requireNotNull(row.finance).copy(paidAmount = Long.MAX_VALUE))
        assertTrue(BookingReportCalculator.money(listOf(large, row.copy(bookingId = "other"))).contains("chưa rõ"))
    }
}
