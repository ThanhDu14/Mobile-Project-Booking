package com.example.booking_app.core.assistant

import com.example.booking_app.R
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultAssistantNavigatorTest {
    private val navigator = DefaultAssistantNavigator()

    @Test
    fun destinationsMatchPlayerNavGraphTargets() {
        assertEquals(R.id.nav_court_detail, navigator.destinationFor(AssistantActionKind.OPEN_VENUE))
        assertEquals(R.id.courtSearchFragment, navigator.destinationFor(AssistantActionKind.OPEN_SEARCH))
        assertEquals(R.id.myBookingsFragment, navigator.destinationFor(AssistantActionKind.OPEN_MY_BOOKINGS))
        assertEquals(R.id.bookingSlotGridFragment, navigator.destinationFor(AssistantActionKind.OPEN_BOOKING_GRID))
        assertEquals(R.id.bookingRecurringConfigFragment, navigator.destinationFor(AssistantActionKind.OPEN_RECURRING_BOOKING))
        assertEquals(R.id.bookingDetailFragment, navigator.destinationFor(AssistantActionKind.OPEN_BOOKING_DETAIL))
    }
}
