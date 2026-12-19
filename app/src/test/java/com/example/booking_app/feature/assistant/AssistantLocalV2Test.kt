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

class AssistantPriceRangeTest {
    @Test fun keepBothBoundsAndAskWhenUnitsAreMissing() {
        val exact = requireNotNull(AssistantLocalSearch.parse("Tìm sân Q12 từ 80k đến 120k/giờ"))
        assertEquals("12",exact.district)
        assertEquals(80000L,exact.min)
        assertEquals(120000L,exact.max)
        assertFalse(exact.askUnit)
        assertTrue(requireNotNull(AssistantLocalSearch.parse("Từ 80k tới 120k")).askUnit)
        assertTrue(requireNotNull(AssistantLocalSearch.parse("Từ 150k đến 120k/giờ")).emptyRange)
        assertNull(AssistantLocalSearch.parse("Tìm sân từ 18h đến 20h"))
        assertNull(AssistantLocalSearch.parse("Tìm sân từ 80k đến 120k/giờ có gửi xe"))
        assertNull(AssistantLocalSearch.parse("Tìm sân từ 80k đến 120k/giờ rồi viết code"))
        assertEquals(100000L, AssistantLocalSearch.parse("Sân không quá 100k/giờ")?.max)
        assertEquals(99999L, AssistantLocalSearch.parse("Tìm sân giá dưới 100k/h")?.max)
    }
}

class AssistantClarificationTest {
    @Test fun explicitMalformedDatesAndTimesNeedCorrection() {
        val query = "Sân 1 cơ sở A ngày 20/12/2026 từ 18h đến 19h còn trống không?"
        assertNull(AssistantWindowQuery.clarification(query))
        assertTrue(requireNotNull(AssistantWindowQuery.clarification(query.replace("20/12", "31/02"))).contains("Ngày"))
        assertTrue(requireNotNull(AssistantWindowQuery.clarification(query.replace("18h", "6h"))).contains("sáng"))
        assertTrue(requireNotNull(AssistantWindowQuery.clarification(query.replace("19h", "18h30"))).contains("60 phút"))
    }
}

class AssistantCommonPlayerPhrasesTest {
    @Test fun naturalNearOtherAndPersonalSchedulePhrasesRouteLocally() {
        assertTrue(AssistantSearchHints.nearest("Có sân nào gần tôi không?"))
        assertTrue(AssistantSearchHints.nearest("Sân nào gần đây?"))
        assertFalse(AssistantSearchHints.nearest("Sân quận 10 có gần sân khác không?"))
        assertTrue(AssistantSearchHints.isOtherSuggestion("Còn sân nào khác không?"))
        assertTrue(AssistantSearchHints.isOtherSuggestion("Còn chỗ khác không?"))
        assertFalse(AssistantSearchHints.isOtherSuggestion("Cũng tiêu chí đó nhưng đổi chỗ khác giúp mình"))
        assertEquals(
            com.example.booking_app.core.assistant.AssistantActionKind.OPEN_MY_BOOKINGS,
            AssistantLocalCommands.action("Tôi đã đặt sân nào?"),
        )
        assertEquals(
            com.example.booking_app.core.assistant.AssistantActionKind.OPEN_MY_BOOKINGS,
            AssistantLocalCommands.action("Tôi đã đặt bao nhiêu sân?"),
        )
        assertEquals("TODAY_EVENING", AssistantFollowUp.bookingPeriod("Tối nay tôi có lịch không?"))
        assertEquals("UPCOMING", AssistantFollowUp.bookingPeriod("Lịch gần nhất của tôi là gì?"))
        assertEquals("RECENT", AssistantFollowUp.bookingPeriod("Xem lại đơn đặt sân gần nhất"))
        assertTrue(AssistantSearchHints.isOrdinalSelection("Tôi chọn sân thứ hai."))
        assertEquals(1, AssistantSearchHints.ordinalCardIndex("Tôi chọn sân thứ hai.", 3))
        assertEquals(0, AssistantSearchHints.ordinalCardIndex("Xem sân đầu tiên", 3))
        assertEquals(2, AssistantSearchHints.ordinalCardIndex("Chọn sân cuối", 3))
        assertNull(AssistantSearchHints.ordinalCardIndex("Tôi chọn sân thứ ba", 2))
        assertFalse(AssistantSearchHints.isOrdinalSelection("Tìm sân ở Quận 12"))
        assertTrue(AssistantLocalCommands.isBookingConfirmationRequest("Đặt sân này cho tôi."))
        assertTrue(AssistantLocalCommands.isBookingConfirmationRequest("Chốt sân này giúp tôi"))
        assertFalse(AssistantLocalCommands.isBookingConfirmationRequest("Tôi muốn đặt sân"))
        assertFalse(AssistantLocalCommands.isBookingConfirmationRequest("Đặt sân như thế nào"))
    }
}
