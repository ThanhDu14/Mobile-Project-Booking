package com.example.booking_app.feature.assistant

import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.feature.booking.domain.model.*
import com.example.booking_app.feature.booking.ui.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class AssistantGridProposalTest {
    private val window = BookingSearchWindow.parse("20261215","1800","1900")!!
    private val court = Court("one","Sân 1","",true,1)
    private val first = TimeSlot("a","one","20261215","1800","1830",40000,SlotStatus.AVAILABLE)
    private val second = first.copy(slotId="b",startTime="1830",endTime="1900")
    private val grid = BookingSlotUiState(courts=listOf(court), selectedDate=window.date,
        matrixRows=listOf(SlotMatrixRow("18:00","1800",listOf(first)), SlotMatrixRow("18:30","1830",listOf(second))))
    private fun changed(slot: TimeSlot) = grid.copy(matrixRows=listOf(grid.matrixRows.first(),SlotMatrixRow("18:30","1830",listOf(slot))))

    @Test fun onlyAnUnchangedContiguousCourtCanBeSuggested() {
        val proposal = grid.assistantProposal(window,"one",80000)!!
        assertEquals(listOf(first,second),proposal.slots)
        assertFalse(proposal.priceChanged)
        assertTrue(changed(second.copy(price=50000)).assistantProposal(window,"one",80000)!!.priceChanged)
        val invalid = listOf(
            grid.copy(selectedDate=LocalDate.of(2026,12,16)),
            grid.copy(courts=emptyList()), grid.copy(courts=listOf(court.copy(isActive=false))),
            grid.copy(courts=listOf(court,court)), grid.copy(isHolding=true),
            grid.copy(selectedSlots=listOf(first)), grid.copy(selectedSlotIds=setOf("a")),
            grid.copy(matrixRows=grid.matrixRows.take(1)),
            changed(second.copy(date="20261216")), changed(second.copy(courtId="two")),
            changed(second.copy(status=SlotStatus.BLOCKED)), changed(second.copy(status=SlotStatus.HELD)),
            changed(second.copy(status=SlotStatus.BOOKED)), changed(second.copy(status=SlotStatus.PAST)),
            changed(second.copy(endTime="1930")), changed(second.copy(slotId="a"))
        )
        invalid.forEachIndexed { index,state -> assertNull("case $index",state.assistantProposal(window,"one",80000)) }
        assertNull(grid.assistantProposal(window,null,80000))
        assertNull(grid.assistantProposal(window,"one",null))
        assertTrue(grid.selectedSlots.isEmpty())
    }
}
