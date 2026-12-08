package com.example.booking_app.feature.assistant

import com.example.booking_app.core.assistant.*
import com.example.booking_app.feature.assistant.data.NavigationAssistantReader
import com.example.booking_app.feature.assistant.domain.AssistantPatch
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
}
