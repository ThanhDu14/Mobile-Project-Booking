package com.example.booking_app.feature.assistant

import com.example.booking_app.core.assistant.*
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.assistant.data.DomainAssistantReader
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.booking_management.domain.BookingManagementRepository
import com.example.booking_app.feature.booking_management.domain.BookingPage
import com.example.booking_app.feature.courtdetail.domain.VenueDetailRepository
import com.example.booking_app.feature.courtdetail.domain.model.VenueAvailability
import com.example.booking_app.feature.search.domain.*
import com.example.booking_app.feature.search.domain.model.HomeVenue
import io.mockk.*
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class AssistantDomainReaderTest {
    private val search = mockk<CourtSearchRepository>()
    private val bookings = mockk<BookingManagementRepository>()
    private val venues = mockk<VenueDetailRepository>()
    private val session = mockk<SessionManager> { every { currentUid() } returns "a" }
    private val clock = mockk<AppClock> { every { now() } returns 1_796_440_000_000L }
    private fun reader() = DomainAssistantReader(search, bookings, venues, session, clock, mockk())
    @Test fun `public results are bounded and total budget is never treated as hourly price`() = runTest {
        val result = reader().search(AssistantPatch(priceMax = 100000, priceUnit = AssistantPriceUnit.TOTAL))
        assertTrue(result.cards.isEmpty()); assertTrue(result.text.contains("tổng"))
        verify(exactly = 0) { search.search(any(), any()) }
        every { search.search(any(), null) } returns flowOf(CourtSearchPage((1..8).map {
            HomeVenue("v$it", "Cơ sở $it", "Quận 1", null, 100000, 4.5, 10)
        }, complete = true, capped = true))
        val loaded = reader().search(AssistantPatch(venueQuery = "Cơ sở"))
        assertEquals(3, loaded.cards.size); assertFalse(loaded.complete)
        assertEquals(AssistantActionKind.OPEN_VENUE, loaded.cards.first().action?.kind)
        assertNotNull(loaded.checkedAtMillis)
    }
    @Test fun `booking summary only reports the loaded scope and foreign booking is never opened`() = runTest {
        coEvery { bookings.getPage(any(), null, 10) } returns BookingPage(emptyList(), "next")
        val result = reader().myBookings("THIS_WEEK")
        assertFalse(result.complete); assertTrue(result.text.contains("phần đã tải"))
        coEvery { bookings.getBookingFromServer("foreign") } returns null
        assertFalse(reader().validateAction(AssistantAction(AssistantActionKind.OPEN_BOOKING_DETAIL, bookingId = "foreign")))
    }
    @Test fun `hidden venue cannot open and unknown model destination is rejected`() = runTest {
        coEvery { venues.fetchStatusFromServer("hidden") } returns VenueAvailability.SUSPENDED
        assertFalse(reader().validateAction(AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = "hidden")))
        assertFalse(reader().validateAction(AssistantAction(AssistantActionKind.OPEN_GUIDE, guideTopic = "unknown")))
    }
}
