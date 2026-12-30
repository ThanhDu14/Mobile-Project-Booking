package com.example.booking_app.feature.booking.domain

import com.example.booking_app.feature.booking.domain.model.TimeSlot

/**
 * Chia các khung đã chọn của MỘT sân thành từng khối liên tục, theo thứ tự thời gian. Khác ngày hoặc cách nhau
 * một khoảng trống thì sang khối mới.
 */
fun contiguousBlocks(courtSlots: List<TimeSlot>): List<List<TimeSlot>> {
    val blocks = mutableListOf<MutableList<TimeSlot>>()
    for (slot in courtSlots.sortedWith(compareBy({ it.date }, { it.startTime }))) {
        val current = blocks.lastOrNull()
        if (current != null && current.last().let { it.date == slot.date && it.endTime == slot.startTime }) {
            current.add(slot)
        } else {
            blocks.add(mutableListOf(slot))
        }
    }
    return blocks
}
