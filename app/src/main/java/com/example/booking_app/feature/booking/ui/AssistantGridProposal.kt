package com.example.booking_app.feature.booking.ui

import com.example.booking_app.core.pricing.SlotPricing
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.schedule.SlotMath
import com.example.booking_app.feature.booking.domain.model.SlotStatus
import com.example.booking_app.feature.booking.domain.model.TimeSlot
import com.example.booking_app.feature.booking.domain.usecase.ValidateSlotSelectionUseCase

internal data class AssistantGridProposal(
    val courtName: String, val slots: List<TimeSlot>, val total: Long, val priceChanged: Boolean,
    val replaces: Set<String> = emptySet(), val actionId: String? = null
)

/** Pure read of the current grid. A fresh comparison is required again on confirmation. */
internal fun BookingSlotUiState.assistantProposal(
    window: BookingSearchWindow, courtId: String?, quotedHourly: Long?
): AssistantGridProposal? {
    if (courtId.isNullOrBlank() || quotedHourly == null || selectedDate != window.date ||
        isHolding || isClosed || isLoading || selectedSlots.isNotEmpty() || selectedSlotIds.isNotEmpty()) return null
    val court = courts.singleOrNull { it.id == courtId && it.isActive } ?: return null
    if (!SlotMath.isAligned(window.start) || !SlotMath.isAligned(window.end)) return null
    val starts = SlotMath.slots(window.start, window.end)
    if (starts.size !in 2..ValidateSlotSelectionUseCase.MAX_SLOTS_PER_COURT) return null
    val slots = starts.map { time ->
        val row = matrixRows.singleOrNull { it.timeRaw == time.toHhmm() } ?: return null
        val slot = row.slots.singleOrNull { it.courtId == courtId } ?: return null
        if (slot.date != window.dateKey() || slot.startTime != time.toHhmm() ||
            slot.endTime != time.plusMinutes(SlotMath.STEP_MINUTES).toHhmm() ||
            slot.status != SlotStatus.AVAILABLE || slot.price !in 0L..1_000_000_000L) return null
        slot
    }
    if (slots.distinctBy { it.slotId }.size != slots.size) return null
    val total = slots.sumOf { it.price }
    return AssistantGridProposal(court.name, slots, total, SlotPricing.perHour(total, window.start, window.end) != quotedHourly)
}
