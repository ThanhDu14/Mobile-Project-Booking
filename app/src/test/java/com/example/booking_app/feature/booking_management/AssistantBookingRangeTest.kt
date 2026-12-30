package com.example.booking_app.feature.booking_management

import com.example.booking_app.core.testing.MainDispatcherRule
import com.example.booking_app.feature.assistant.sampleOrder
import com.example.booking_app.feature.booking_management.domain.*
import com.example.booking_app.feature.booking_management.ui.*
import io.mockk.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantBookingRangeTest {
    @get:Rule val main = MainDispatcherRule()

    @Test fun invalidationResetsPagesAndDiscardsDuplicateOrders() = runTest {
        val repo = mockk<BookingManagementRepository>()
        val changes = MutableSharedFlow<Unit>()
        every { repo.observeTabCounts() } returns flowOf(emptyMap())
        every { repo.observeTabInvalidations(any()) } returns changes
        coEvery { repo.getPage(any(), null, 10) } returns BookingPage(listOf(sampleOrder("a")), "p2") andThen
            BookingPage(listOf(sampleOrder("c")), null)
        coEvery { repo.getPage(any(), "p2", 10) } returns BookingPage(listOf(sampleOrder("a"), sampleOrder("b")), null)
        val vm = MyBookingsViewModel(repo)
        fun ids() = (vm.state.value as MyBookingsState.Content).bookings.map { it.bookingId }
        vm.selectTab(BookingTab.UPCOMING)
        runCurrent()
        vm.loadNextPage()
        runCurrent()
        assertEquals(listOf("a", "b"), ids())
        changes.emit(Unit)
        runCurrent()
        assertEquals(listOf("c"), ids())
        vm.loadNextPage()
        runCurrent()
        coVerify(exactly = 1) { repo.getPage(any(), "p2", 10) }
    }
}
