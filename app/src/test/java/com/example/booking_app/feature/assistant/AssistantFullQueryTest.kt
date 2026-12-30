package com.example.booking_app.feature.assistant

import com.example.booking_app.feature.assistant.domain.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class AssistantFullQueryTest {
    // Thứ Năm
    private val today = LocalDate.of(2026, 12, 31)
    private fun parse(text: String) = AssistantFullQuery.parse(text, today)

    @Test fun completeSentenceKeepsEveryCondition() {
        val q = requireNotNull(parse("tim san cau long quan 7 toi mai tu 19h den 21h duoi 150k moi gio"))
        assertEquals("7", q.districtNumber)
        assertEquals(AssistantPatch(date = "2027-01-01", startTime = "1900", endTime = "2100",
            priceMax = 149_999L, priceUnit = AssistantPriceUnit.HOUR), q.patch)
        assertEquals(q, parse("Tìm sân cầu lông quận 7 tối mai từ 19h đến 21h dưới 150k mỗi giờ"))
        assertEquals("1900", parse("sân q7 tối mai 7h-9h")?.patch?.startTime)
    }

    @Test fun shorthandAndTyposAreUnderstood() {
        for (text in listOf("kiem san q12 chieu t7 gia re", "tim sna cau log q12 re re chieu t7 nay")) {
            val q = requireNotNull(parse(text)) { text }
            assertEquals("12", q.districtNumber)
            assertEquals("2027-01-02", q.patch.date)
            assertEquals("chieu", q.dayPart)
            assertEquals("PRICE_ASC", q.patch.sort)
        }
        assertEquals("1400" to "1600", parse("14h den 16h nha")?.patch?.let { it.startTime to it.endTime })
        assertEquals("tan phu", parse("san tan phu toi mai 18h den 20h")?.place)
    }

    @Test fun unknownDetailsAreNeverDropped() {
        for (text in listOf("tim san q12 toi mai co may lanh", "san thu hai con san con khac khong", "san q12 ngay 5/1 18h den 20h",
            "san q12 chu nhat 7h den 9h", "tim san q12 khong can gia re", "huy san toi mai", "dat san nay cho toi")) {
            val q = parse(text)
            assertTrue(text, q == null || q.place != null)
        }
    }

    @Test fun priceQuestionsNameTheVenueWithoutADate() {
        assertEquals("pam badminton", AssistantPriceQuestion.venueName("giá sân PAM Badminton bao nhiêu"))
        assertTrue(AssistantPriceQuestion.matches("san PAM Badminton gia bao nhieu mot gio, mo cua may gio"))
        assertEquals("pam badminton", AssistantPriceQuestion.venueName("san PAM Badminton gia bao nhieu mot gio, mo cua may gio"))
        assertFalse(AssistantPriceQuestion.matches("san PAM toi mai 18h gia bao nhieu"))
        assertFalse(AssistantPriceQuestion.matches("huy san truoc 12 tieng duoc hoan bao nhieu tien coc"))
    }
}
