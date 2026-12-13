package com.example.booking_app.feature.assistant

import com.example.booking_app.feature.assistant.domain.*
import org.junit.Assert.*
import org.junit.Test

class AssistantLocalV2Test {
    @Test fun commonSuggestions() {
        for (suffix in listOf("", " đi!", " nha", " nhé")) {
            assertTrue(AssistantSearchHints.isGenericSuggestion("Đề xuất 1 sân cho tôi đánh$suffix"))
        }
        assertFalse(AssistantSearchHints.isGenericSuggestion("Đề xuất 1 sân cho tôi đánh ở Quận 12"))
        assertEquals("12", AssistantLocalSearch.parse("Tìm sân ở Quận 12")?.district)
        assertEquals("12", AssistantLocalSearch.parse("Tim san q.12 nhe")?.district)
        assertNull(AssistantLocalSearch.parse("Tìm sân ở Quận 12 tối mai"))
        assertNull(AssistantLocalSearch.parse("Tìm sân ở Quận 12 rồi viết code"))
        assertNull(AssistantLocalSearch.parse("Tìm sân cho nhóm 6 người"))
    }
    @Test fun priceBoundaries() {
        assertEquals(99999L, AssistantLocalSearch.parse("Sân nào ở Quận 12 dưới 100k/giờ?")?.max)
        assertEquals(100000L, AssistantLocalSearch.parse("Tìm sân tối đa 100k một giờ")?.max)
        assertEquals(100001L, AssistantLocalSearch.parse("Tìm sân trên 100k/h")?.min)
        assertEquals(100000L, AssistantLocalSearch.parse("Tìm sân từ 100k/h")?.min)
        assertTrue(AssistantLocalSearch.parse("Có sân nào dưới 100k không?")!!.askUnit)
        assertTrue(AssistantLocalSearch.parse("Dưới 100k")!!.askUnit)
        assertNull(AssistantLocalSearch.parse("Tìm sân dưới -100k/h"))
        assertTrue(AssistantLocalSearch.parse("Tìm sân dưới 0k/h")!!.emptyRange)
        assertTrue(AssistantLocalSearch.parse("Tìm sân dưới 9999999999999999999999k/h")!!.emptyRange)
        assertTrue(AssistantLocalSearch.parse("Sân trên 1000000000đ/h")!!.emptyRange)
    }
}

class AssistantWindowV2Test {
    @Test fun strictWindow() {
        val p = AssistantWindowQuery.parse("Sân 1 cơ sở A ngày 20/12/2026 từ 6h sáng đến 7h sáng còn trống không?")!!
        assertEquals("2026-12-20", p.date)
        assertEquals("0600", p.startTime)
        assertEquals("0700", p.endTime)
        assertEquals("Sân 1", p.courtLabel)
        assertEquals("cơ sở A", p.venueQuery)
        assertNull(AssistantWindowQuery.parse("Sân 1 cơ sở A ngày 20/12/2026 từ 6h đến 7h còn trống không?"))
        assertNull(AssistantWindowQuery.parse("Sân 1 cơ sở A ngày 31/02/2026 từ 18h đến 19h còn trống không?"))
        assertNull(AssistantWindowQuery.parse("Sân 1 cơ sở A ngày 20/12/2026 từ 18h đến 18h30 còn trống không?"))
    }
}
