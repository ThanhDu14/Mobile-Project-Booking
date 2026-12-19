package com.example.booking_app.feature.assistant

import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.assistant.data.DomainAssistantReader
import com.example.booking_app.feature.booking_management.domain.*
import io.mockk.*
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class AssistantBookingPeriodTest {
    private val repo = mockk<BookingManagementRepository>()
    private var uid = "player"
    private val session = mockk<SessionManager> { every { currentUid() } answers { uid } }
    // Monday 00:00 in Vietnam.
    private val monday = Instant.parse("2026-12-13T17:00:00Z").toEpochMilli()
    private val clock = mockk<AppClock> { every { now() } returns monday }
    private fun reader() = DomainAssistantReader(mockk(), repo, mockk(), session, clock, mockk(), mockk())
    private fun order(id: String, offset: Long, account: String = "player") = BookingDetail(
        id, account, "venue", VenueSnapshot("Sân $id", "", null), emptyList(),
        monday + offset, monday + offset + 3600000, RefundPolicy.Status.CONFIRMED,
        BookingFinance(100000, 0, 100000, 0, 0, 100000, RefundPolicy.PaymentMethod.AT_VENUE, PaymentStatus.UNPAID),
        createdAtMillis = monday, updatedAtMillis = monday
    )
    @Test fun vietnamWeekAndSecondPageExcludeOtherAccountsAndDuplicates() = runTest {
        coEvery { repo.getPage(any(), null, 10) } returns BookingPage(emptyList(), null)
        val first = order("monday", 0)
        coEvery { repo.getPage(BookingTab.UPCOMING, null, 10) } returns BookingPage(
            listOf(first, order("previous", -1), order("foreign", 1000, "other")), "p2")
        coEvery { repo.getPage(BookingTab.UPCOMING, "p2", 10) } returns BookingPage(
            listOf(first, order("sunday", 604799999), order("next", 604800000)), null)
        val result = reader().myBookings("THIS_WEEK")
        assertEquals(setOf("monday", "sunday"), result.cards.map { it.action?.bookingId }.toSet())
        assertEquals(2, result.cards.size)
        assertTrue(result.complete)
        assertFalse(result.text.contains("foreign"))
    }
    @Test fun upcomingShowsNearestFirstAndKeepsLinkToTheRest() = runTest {
        coEvery { repo.getPage(any(), null, 10) } returns BookingPage(
            listOf(order("late", 20000), order("first", 0), order("past", -2),
                order("third", 4000), order("second", 2000)), null)
        val result = reader().myBookings("UPCOMING")
        assertEquals(listOf("first","second","third"), result.cards.map { it.action?.bookingId })
        assertTrue(result.actions.any { it.kind.name == "OPEN_MY_BOOKINGS" })
    }
    @Test fun cursorLoopIsBoundedAndReportedAsPartial() = runTest {
        coEvery { repo.getPage(any(), any(), 10) } returns BookingPage(listOf(order("visible", 200)), "repeat")
        val result = reader().myBookings("TODAY")
        assertFalse(result.complete)
        assertEquals(1, result.cards.size)
        coVerify(atMost = 2) { repo.getPage(BookingTab.UPCOMING, any(), 10) }
    }
    @Test fun changingSessionDuringReadNeverReturnsCards() = runTest {
        coEvery { repo.getPage(any(), null, 10) } answers {
            uid = "other"
            BookingPage(listOf(order("private", 0)), null)
        }
        assertTrue(runCatching { reader().myBookings("TODAY") }.isFailure)
    }

    @Test fun dayPartsUseVietnamStartTimesAndExcludeCancelledSessions() = runTest {
        coEvery { repo.getPage(any(), null, 10) } returns BookingPage(emptyList(), null)
        val hour = 3600000L
        coEvery { repo.getPage(BookingTab.UPCOMING, null, 10) } returns BookingPage(
            listOf(order("am", 12*hour-1), order("pm", 12*hour), order("night", 18*hour),
                order("tomorrow", 24*hour), order("cancelled", 19*hour).copy(status = RefundPolicy.Status.CANCELLED)), null)
        for ((period, id) in mapOf("TODAY_MORNING" to "am", "TODAY_AFTERNOON" to "pm",
            "TODAY_EVENING" to "night", "TOMORROW_MORNING" to "tomorrow")) {
            assertEquals(id, reader().myBookings(period).cards.single().action?.bookingId)
        }
    }

    @Test fun exactDateUsesVietnamMidnight() = runTest {
        coEvery { repo.getPage(any(), null, 10) } returns BookingPage(
            listOf(order("before", 86399999), order("day", 86400000), order("after", 172800000)), null)
        val result = reader().myBookings("2026-12-15")
        assertEquals("day", result.cards.single().action?.bookingId)
        assertTrue(result.text.contains("15/12/2026"))
    }

    @Test fun recentUsesCreationTimeAndReturnsOnlyOneOrder() = runTest {
        coEvery { repo.getPage(any(), null, 10) } returns BookingPage(
            listOf(order("far", 99999), order("recent", 10000).copy(createdAtMillis = monday + 1)), null)
        assertEquals("recent", reader().myBookings("RECENT").cards.single().action?.bookingId)
    }

    @Test fun statusAndWeekBoundariesAreIndependentOfTab() = runTest {
        val day = 86400000L
        coEvery { repo.getPage(any(), null, 10) } returns BookingPage(listOf(
            order("fri", 5*day-1), order("sat", 5*day).copy(status = RefundPolicy.Status.PENDING),
            order("sun", 7*day-1), order("next", 7*day),
            order("later", 14*day).copy(status = RefundPolicy.Status.CANCELLED)), null)
        for ((query, expected) in mapOf("Lịch cuối tuần này" to listOf("sat","sun"),
            "Tuần sau mình có lịch không?" to listOf("next"), "Đơn chờ xác nhận" to listOf("sat"),
            "Xem đơn đã hủy" to listOf("later"), "Đơn đã hoàn thành" to emptyList())) {
            val period = requireNotNull(com.example.booking_app.feature.assistant.domain.AssistantFollowUp.bookingPeriod(query))
            assertEquals(query, expected, reader().myBookings(period).cards.map { it.action?.bookingId })
        }
    }
}
