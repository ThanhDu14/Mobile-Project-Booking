package com.example.booking_app.feature.admin

import com.example.booking_app.feature.admin.domain.model.AdminVenueFilter
import com.example.booking_app.feature.admin.domain.model.AdminVenueItem
import com.example.booking_app.feature.admin.ui.AdminVenueListUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class AdminVenueListUiStateTest {
    private fun venue(id: String, name: String, status: String, owner: String = "") =
        AdminVenueItem(venueId = id, name = name, address = "12 Lê Lợi", status = status, ownerId = "o", ownerName = owner)

    private val venues = listOf(
        venue("a", "Sân Cầu Lông Đông Hưng", "ACTIVE", "Nguyễn Văn A"),
        venue("b", "San Demo B2", "SETUP"),
        venue("c", "CLB Quang Vinh", "LOCKED"),
        venue("d", "Sân Hidden", "HIDDEN"),
    )

    @Test
    fun counts_coverEveryFilter() {
        val counts = AdminVenueListUiState(loading = false, venues = venues).counts
        assertEquals(4, counts[AdminVenueFilter.ALL])
        assertEquals(1, counts[AdminVenueFilter.ACTIVE])
        assertEquals(1, counts[AdminVenueFilter.SETUP])
        assertEquals(1, counts[AdminVenueFilter.HIDDEN])
        assertEquals(1, counts[AdminVenueFilter.LOCKED])
    }

    @Test
    fun search_ignoresVietnameseAccentsAndMatchesOwner() {
        assertEquals(listOf("a"), AdminVenueListUiState(venues = venues, query = "dong hung").visible.map { it.venueId })
        assertEquals(listOf("a"), AdminVenueListUiState(venues = venues, query = "nguyen van").visible.map { it.venueId })
    }

    @Test
    fun filterAndSearch_combine() {
        val state = AdminVenueListUiState(venues = venues, filter = AdminVenueFilter.LOCKED, query = "san")
        assertEquals(emptyList<String>(), state.visible.map { it.venueId })
        assertEquals(listOf("c"), state.copy(query = "").visible.map { it.venueId })
    }
}
