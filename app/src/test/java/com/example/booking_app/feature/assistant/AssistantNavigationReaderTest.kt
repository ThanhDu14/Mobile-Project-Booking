package com.example.booking_app.feature.assistant

import com.example.booking_app.core.assistant.*
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.assistant.data.DomainAssistantReader
import com.example.booking_app.feature.assistant.data.NavigationAssistantReader
import com.example.booking_app.feature.assistant.domain.AssistantPatch
import com.example.booking_app.feature.booking.domain.model.*
import com.example.booking_app.feature.booking.domain.repository.BookingRepository
import com.example.booking_app.feature.booking.ui.*
import com.example.booking_app.feature.booking_management.domain.BookingDetail
import com.example.booking_app.feature.booking_management.domain.BookingManagementRepository
import com.example.booking_app.feature.courtdetail.domain.VenueDetailRepository
import com.example.booking_app.feature.courtdetail.domain.model.VenueAvailability
import com.example.booking_app.feature.search.domain.CourtSearchPage
import com.example.booking_app.feature.search.domain.CourtSearchRepository
import com.example.booking_app.feature.search.domain.model.HomeVenue
import io.mockk.*
import java.time.Instant
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class AssistantNavigationReaderTest {
    @Test fun `manual navigation has no fabricated venue availability money or booking facts`() = runTest {
        val reader = NavigationAssistantReader()
        val search = reader.search(AssistantPatch(venueQuery = "Cơ sở A", date = "2026-12-10"))
        assertEquals(AssistantActionKind.OPEN_SEARCH, search.actions.single().kind)
        assertTrue(search.cards.isEmpty()); assertFalse(search.complete); assertNull(search.checkedAtMillis)
        val bookings = reader.myBookings("THIS_WEEK")
        assertEquals(AssistantActionKind.OPEN_MY_BOOKINGS, bookings.actions.single().kind)
        assertTrue(bookings.cards.isEmpty()); assertFalse(bookings.complete)
        assertFalse(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_BOOKING_DETAIL, bookingId = "untrusted")))
        assertFalse(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_BOOKING_GRID, venueId = "untrusted")))
    }

    @Test fun `fifteen card safety cases guard account switch, duplicate names, stale quotes and locked courts`() = runTest {
        val now = Instant.parse("2026-12-13T10:00:00Z").toEpochMilli()
        var currentUid: String? = "player-a"
        val searches = mockk<CourtSearchRepository>()
        val bookings = mockk<BookingManagementRepository>()
        val venues = mockk<VenueDetailRepository>()
        val booking = mockk<BookingRepository>()
        val session = mockk<SessionManager> { every { currentUid() } answers { currentUid } }
        val clock = mockk<AppClock> { every { now() } returns now }
        val reader = DomainAssistantReader(searches, bookings, venues, session, clock, booking, mockk())

        val futureDate = "20261215"
        val window = BookingSearchWindow.parse(futureDate, "1800", "1900")!!
        val activeVenue = HomeVenue("v1", "Cơ sở A", "Quận 12", null, 80000L, 4.8, 5, matchedCourtId = "c1", window = window, windowPricePerHour = 80000L)
        coEvery { venues.fetchStatusFromServer("v1") } returns VenueAvailability.ACTIVE
        coEvery { venues.fetchStatusFromServer("v-locked") } returns VenueAvailability.SUSPENDED
        every { searches.search(any(), null) } returns flowOf(CourtSearchPage(listOf(activeVenue), complete = true, capped = false))
        coEvery { booking.getVenueInfo("v1", forceRefresh = true) } returns Result.success(VenueInfo("v1", "Cơ sở A", "", "Quận 12", "0500", "2400", acceptsRecurring = true))
        coEvery { booking.getVenueInfo("v-no-rec", forceRefresh = true) } returns Result.success(VenueInfo("v-no-rec", "Cơ sở B", "", "Quận 12", "0500", "2400", acceptsRecurring = false))
        coEvery { venues.fetchStatusFromServer("v-no-rec") } returns VenueAvailability.ACTIVE
        val ownBooking = mockk<BookingDetail> { every { userId } returns "player-a" }
        val foreignBooking = mockk<BookingDetail> { every { userId } returns "player-b" }
        coEvery { bookings.getBookingFromServer("b-own") } returns ownBooking
        coEvery { bookings.getBookingFromServer("b-foreign") } returns foreignBooking

        val court = Court("c1", "Sân 1", "", true, 1)
        val s1 = TimeSlot("s1", "c1", futureDate, "1800", "1830", 40000L, SlotStatus.AVAILABLE)
        val s2 = TimeSlot("s2", "c1", futureDate, "1830", "1900", 40000L, SlotStatus.AVAILABLE)
        val grid = BookingSlotUiState(
            courts = listOf(court), selectedDate = window.date,
            matrixRows = listOf(SlotMatrixRow("18:00", "1800", listOf(s1)), SlotMatrixRow("18:30", "1830", listOf(s2)))
        )

        // 1-2: Search & MyBookings always safe native targets; OPEN_GUIDE rejected by DomainAssistantReader
        assertTrue(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_SEARCH)))
        assertFalse(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_GUIDE, guideTopic = "QR")))
        // 3: Valid OPEN_VENUE
        assertTrue(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = "v1")))
        // 4: Locked venue rejected
        assertFalse(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = "v-locked")))
        // 5: Valid OPEN_BOOKING_GRID with verified court and hourly quote
        assertTrue(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_BOOKING_GRID, venueId = "v1", date = futureDate, startTime = "1800", endTime = "1900", courtId = "c1", matchedCourtName = "Sân 1", matchedVenueName = "Cơ sở A", quotedHourly = 80000L)))
        // 6: Old card compatibility (null courtId opens grid without pre-selecting a court)
        assertTrue(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_BOOKING_GRID, venueId = "v1", date = futureDate, startTime = "1800", endTime = "1900")))
        val venueOnly = AssistantAction(AssistantActionKind.OPEN_BOOKING_GRID, venueId = "v1",
            date = futureDate, startTime = "1800", endTime = "1900", matchedVenueName = "Cơ sở A")
        assertTrue(reader.validateAction(venueOnly))
        every { searches.search(any(), null) } returns flowOf(CourtSearchPage(emptyList(), complete = true, capped = false))
        assertFalse(reader.validateAction(venueOnly))
        every { searches.search(any(), null) } returns flowOf(CourtSearchPage(listOf(activeVenue.copy(id = "v2")), complete = true, capped = false))
        assertFalse(reader.validateAction(venueOnly))
        // 7: Past card rejected
        assertFalse(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_BOOKING_GRID, venueId = "v1", date = "20261210", startTime = "1800", endTime = "1900")))
        // 8: Duplicate court names / duplicate venues rejected
        every { searches.search(any(), null) } returns flowOf(CourtSearchPage(listOf(activeVenue, activeVenue.copy(id = "v2")), complete = true, capped = false))
        assertFalse(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_BOOKING_GRID, venueId = "v1", date = futureDate, startTime = "1800", endTime = "1900", courtId = "c1", matchedCourtName = "Sân 1", matchedVenueName = "Cơ sở A", quotedHourly = 80000L)))
        assertNull(grid.copy(courts = listOf(court, court)).assistantProposal(window, "c1", 80000L))
        // 9: Price changed flags proposal for re-confirmation
        assertTrue(grid.copy(matrixRows = listOf(SlotMatrixRow("18:00", "1800", listOf(s1)), SlotMatrixRow("18:30", "1830", listOf(s2.copy(price = 55000L))))).assistantProposal(window, "c1", 80000L)!!.priceChanged)
        // 10: Missing slot rejected
        assertNull(grid.copy(matrixRows = grid.matrixRows.take(1)).assistantProposal(window, "c1", 80000L))
        // 11: Existing hold or prior selection blocks auto-proposal
        assertNull(grid.copy(matrixRows = listOf(SlotMatrixRow("18:00", "1800", listOf(s1)), SlotMatrixRow("18:30", "1830", listOf(s2.copy(status = SlotStatus.HELD))))).assistantProposal(window, "c1", 80000L))
        assertNull(grid.copy(selectedSlots = listOf(s1)).assistantProposal(window, "c1", 80000L))
        // 12: Locked/inactive court rejected
        assertNull(grid.copy(courts = listOf(court.copy(isActive = false))).assistantProposal(window, "c1", 80000L))
        // 13: Recurring check verifies venue supports recurring
        assertTrue(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_RECURRING_BOOKING, venueId = "v1")))
        assertFalse(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_RECURRING_BOOKING, venueId = "v-no-rec")))
        // 14: Own vs foreign booking detail
        assertTrue(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_BOOKING_DETAIL, bookingId = "b-own")))
        assertFalse(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_BOOKING_DETAIL, bookingId = "b-foreign")))
        // 15: Account switch invalidates previously owned booking card and signed-out user cannot open grid
        currentUid = "player-b"
        assertFalse(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_BOOKING_DETAIL, bookingId = "b-own")))
        currentUid = null
        assertFalse(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_BOOKING_GRID, venueId = "v1", date = futureDate, startTime = "1800", endTime = "1900")))
        // Invalid AssistantAction window invariant
        assertTrue(runCatching { AssistantAction(AssistantActionKind.OPEN_BOOKING_GRID, venueId = "v1", date = futureDate, startTime = "2000", endTime = "1900") }.isFailure)
    }
}
