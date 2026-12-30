package com.example.booking_app.feature.booking.domain

import com.example.booking_app.feature.booking.domain.model.SlotStatus
import com.example.booking_app.feature.booking.domain.model.TimeSlot
import org.junit.Assert.assertEquals
import org.junit.Test

class SlotBlocksTest {
    private fun slot(start: String, end: String, date: String = "20261228") =
        TimeSlot("c1_${date}_$start", "c1", date, start, end, 65_000L, SlotStatus.SELECTED)

    private fun ranges(vararg slots: TimeSlot) =
        contiguousBlocks(slots.toList()).map { "${it.first().date} ${it.first().startTime}-${it.last().endTime}" }

    @Test
    fun `khung lien nhau thanh mot khoi du chon khong theo thu tu`() {
        assertEquals(
            listOf("20261228 1800-1930"),
            ranges(slot("1900", "1930"), slot("1800", "1830"), slot("1830", "1900")),
        )
    }

    @Test
    fun `khoang trong tach thanh hai khoi`() {
        assertEquals(
            listOf("20261228 1800-1900", "20261228 2030-2130"),
            ranges(slot("2030", "2100"), slot("2100", "2130"), slot("1800", "1830"), slot("1830", "1900")),
        )
    }

    @Test
    fun `khac ngay khong gop du gio noi tiep`() {
        assertEquals(
            listOf("20261228 1800-1830", "20261229 1830-1900"),
            ranges(slot("1800", "1830"), slot("1830", "1900", date = "20261229")),
        )
        assertEquals(emptyList<String>(), ranges())
    }
}
