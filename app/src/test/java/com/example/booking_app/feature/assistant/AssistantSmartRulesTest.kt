package com.example.booking_app.feature.assistant

import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.feature.assistant.domain.*
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class AssistantSmartRulesTest {

    private val fakeReader = object : AssistantReader {
        override suspend fun namedDistrictId(name: String): String? = when (name) {
            "tan phu" -> "tan_phu"
            "tan binh" -> "tan_binh"
            "binh thanh" -> "binh_thanh"
            else -> null
        }
        override suspend fun activeDistrictId(number: String): String? = "q$number"
        override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation =
            AssistantPresentation.create("ok", sourceVersion = "test")
        override suspend fun myBookings(period: String?): AssistantPresentation = AssistantPresentation.create("ok", sourceVersion = "test")
        override suspend fun validateAction(action: AssistantAction): Boolean = true
    }

    @Test fun `case 1 and 17 - natural budget phrasing normalized to upper bound`() {
        val p1 = AssistantLocalSearch.parse("Gợi ý sân giá rẻ 100k")
        assertNotNull(p1)
        assertEquals(100_000L, p1!!.max)
        assertTrue(p1.askUnit)

        val p2 = AssistantLocalSearch.parse("Vậy 100k mỗi giờ")
        assertNotNull(p2)
        assertEquals(100_000L, p2!!.max)
        assertFalse(p2.askUnit)

        assertTrue(AssistantLocalSearch.normalizeBudget("Nhóm mình 4 người muốn đánh 2 tiếng tối mai tầm 200k").contains("toi da 200k"))
    }

    @Test fun `case 2 and 4 - short district reply works during active search`() = runBlocking {
        val base = AssistantPatch(priceMax = 100_000L, priceUnit = AssistantPriceUnit.HOUR, venueQuery = "Old Venue")
        val ctx = AssistantContext(intent = AssistantIntent.SEARCH, pendingField = "time")
        val f = AssistantFollowUp.filters("Ở quận 12 nhé", ctx, base, fakeReader)
        assertNotNull(f)
        assertEquals("q12", f!!.patch.districtId)
        assertNull(f.patch.venueQuery)
    }

    @Test fun `case 3 and 20 - fresh search and city-wide queries reset stale district`() {
        assertTrue(AssistantSmartRules.isExplicitFreshSuggestion("Vậy đề xuất sân mới hoàn toàn"))
        assertTrue(AssistantSmartRules.isExplicitFreshSuggestion("Tìm tôi sân mới"))
        assertTrue(AssistantSmartRules.shouldResetContext("Vậy đề xuất sân mới hoàn toàn"))
        assertTrue(AssistantSmartRules.shouldResetContext("Tim san o gan toi"))
        assertTrue(AssistantSmartRules.shouldResetContext("San nao gan day nhat"))
        assertTrue(AssistantSmartRules.shouldResetContext("San nao danh gia cao nhat"))
        assertTrue(AssistantSmartRules.shouldResetContext("San nao re nhat o TP HCM"))
        assertTrue(AssistantSmartRules.shouldResetContext("Tim san co cho gui xe va tham dep o Tan Phu"))

        val ranked = AssistantSmartRules.standaloneRankedSearch("San nao re nhat o TP HCM")
        assertEquals("PRICE_ASC", ranked?.sort)
        assertNull(ranked?.districtId)

        val topRated = AssistantSmartRules.standaloneRankedSearch("San nao danh gia cao nhat")
        assertEquals("RATING", topRated?.sort)
        assertNull(topRated?.districtId)
    }

    @Test fun `case 5 and 6 - random pick and multi-court count recognized`() {
        assertTrue(AssistantSearchHints.randomPick("Giúp tôi tìm 1 sân đánh cầu ngẫu nhiên"))
        assertEquals(1, AssistantSearchHints.options("Giúp tôi tìm 1 sân đánh cầu ngẫu nhiên").limit)

        assertTrue(AssistantSearchHints.randomPick("Giúp tôi tìm 2 sân cầu lông ngẫu nhiên"))
        assertEquals(2, AssistantSearchHints.options("Giúp tôi tìm 2 sân cầu lông ngẫu nhiên").limit)

        assertTrue(AssistantSearchHints.isFollowUpCountSuggestion("2 sân thì sao"))
        assertEquals(2, AssistantSearchHints.options("2 sân thì sao").limit)
    }

    @Test fun `case 7 - other venue clears previous venueQuery in verifiedMerge`() {
        assertTrue(AssistantSearchHints.isOtherSuggestion("Tôi muốn đánh sân khác"))
        assertTrue(AssistantSearchHints.isOtherSuggestion("Tức là sân khác với PAM Badminton luôn"))

        val base = AssistantPatch(venueQuery = "PAM Badminton", date = "2027-01-02", startTime = "0700", endTime = "0900")
        val merged = AssistantFollowUp.verifiedMerge(base, AssistantPatch(), "Tức là sân khác với PAM Badminton luôn", null)
        assertNotNull(merged)
        assertNull(merged!!.venueQuery)
    }

    @Test fun `case 20 Q9 - naming a new venue clears stale districtId`() {
        val base = AssistantPatch(districtId = "binh_thanh")
        val merged = AssistantFollowUp.verifiedMerge(base, AssistantPatch(venueQuery = "Trường Chinh 909"), "Dat san Truong Chinh 909", null)
        assertNotNull(merged)
        assertEquals("Trường Chinh 909", merged!!.venueQuery)
        assertNull(merged.districtId)
    }

    @Test fun `case 8 - nearby variants recognized`() {
        assertTrue(AssistantSearchHints.nearest("Tìm sân ở gần tôi"))
        assertTrue(AssistantSearchHints.nearest("San nao gan day nhat"))
    }

    @Test fun `case 9 and 11 - ordinal selection with and without date`() {
        val cards = listOf(
            AssistantCard("CLB A", "d1", AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = "v1")),
            AssistantCard("CLB B", "d2", AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = "v2")),
            AssistantCard("CLB C", "d3", AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = "v3")),
        )
        assertTrue(AssistantSearchHints.isOrdinalSelection("Sân 3 nhé"))
        assertEquals(2, AssistantSearchHints.ordinalCardIndex("Sân 3 nhé", 3))

        val picked = AssistantSmartRules.ordinalWithDate("Sân thứ 3 đánh vào ngày 2/1", cards, LocalDate.of(2027, 1, 1))
        assertNotNull(picked)
        assertEquals("CLB C", picked!!.first.title)
        assertEquals(LocalDate.of(2027, 1, 2), picked.second)
    }

    @Test fun `case 10, 14, 15, 16 - guides handle help typo, cancel hours, drop-in, and reschedule`() {
        val catalog = object : AssistantGuideCatalog {
            override val version = "test"
            override fun get(topic: String) = AssistantGuide(topic, "GUIDE:$topic", emptyList(), emptyList(), listOf("spec"))
            override fun match(text: String) = null
        }
        val guides = GuideAssistantUseCase(catalog)
        assertEquals("GUIDE:HELP", guides.forText("Tôi muốn xem hướnh dẫn sử dụng")?.text)
        assertEquals("GUIDE:CANCEL", guides.forText("Neu minh huy san truoc 2 tieng thi co mat coc khong")?.text)
        assertTrue(guides.forText("Co keo danh vang lai toi nay khong")?.text?.contains("Vãng lai") == true)
        assertTrue(guides.forText("Minh muon doi gio san da dat sang ngay mai duoc khong")?.text?.contains("chưa hỗ trợ đổi trực tiếp") == true)
    }

    @Test fun `case 12 - recurring booking search detected`() = runBlocking {
        val patch = AssistantSmartRules.recurringSearch("Minh muon dat san co dinh moi toi thu 4 o Quan 12", fakeReader)
        assertNotNull(patch)
        assertEquals(AssistantBookingMode.RECURRING, patch!!.bookingMode)
        assertEquals("q12", patch.districtId)
        assertNull(AssistantSmartRules.recurringSearch("Cách đặt sân cố định như thế nào?", fakeReader))
    }

    @Test fun `case 18 - general badminton knowledge blocked as off-topic`() {
        assertTrue(AssistantSmartRules.isGeneralBadmintonOffTopic("San cau long tieu chuan dai bao nhieu met"))
        assertTrue(AssistantSmartRules.isGeneralBadmintonOffTopic("Luật cầu lông đánh đôi như thế nào?"))
        assertFalse(AssistantSmartRules.isGeneralBadmintonOffTopic("Tìm sân cầu lông ở Quận 10"))
    }

    @Test fun `case 19 - outside HCMC cities return clear scope reply`() {
        val hn = AssistantSmartRules.outOfAreaReply("Tim san cau long o Ha Noi toi nay")
        assertNotNull(hn)
        assertTrue(hn!!.text.contains("TP.HCM") && hn.text.contains("Hà Nội"))

        val dn = AssistantSmartRules.outOfAreaReply("Co san nao o Da Nang khong")
        assertNotNull(dn)
        assertTrue(dn!!.text.contains("Đà Nẵng"))

        assertNull(AssistantSmartRules.outOfAreaReply("Tim san o Tan Phu"))
    }

    @Test fun `case 21 - duration over 4h or under 1h returns clear explanation`() {
        val over = AssistantSmartRules.invalidDurationReply("Dat san PAM Badminton ngay mai tu 8h den 14h")
        assertNotNull(over)
        assertTrue(over!!.contains("tối đa 4 giờ") && over.contains("6 giờ"))

        assertNull(AssistantSmartRules.invalidDurationReply("Dat san Truong Chinh 909 ngay mai tu 18h den 20h"))
    }
}
