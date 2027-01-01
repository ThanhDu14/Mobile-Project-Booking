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
        val badMin = AssistantSmartRules.invalidDurationReply("Dat san ngay mai tu 18h15 den 20h15")
        assertNotNull(badMin)
        assertTrue(badMin!!.contains("30 phút"))
    }

    @Test fun `36-case batch fixes - guides, redaction, booking periods, venue info, ranges, and time parsing`() {
        // #24: Large VND price must never be redacted as [phone]
        assertEquals("từ 20.000.000 đ/giờ", AssistantInput.redactContacts("từ 20.000.000 đ/giờ"))
        assertEquals("từ 20.000.000.000 đ/giờ", AssistantInput.redactContacts("từ 20.000.000.000 đ/giờ"))
        assertEquals("SĐT [phone]", AssistantInput.redactContacts("SĐT 0901234567"))

        // #23 & C33: 11h-15h and space-separated 19h 21h
        val p1115 = AssistantFullQuery.parse("Ngày mai, 11h đến 15h", LocalDate.of(2027, 1, 1))
        assertNotNull(p1115)
        assertEquals("1100", p1115!!.patch.startTime)
        assertEquals("1500", p1115.patch.endTime)

        val p1921 = AssistantFullQuery.parse("tim sna cau log q12 toi mai 19h 21h", LocalDate.of(2027, 1, 1))
        assertNotNull(p1921)
        assertEquals("12", p1921!!.districtNumber)
        assertEquals("1900", p1921.patch.startTime)
        assertEquals("2100", p1921.patch.endTime)

        // C16: Price range with trailing district
        val rangeTrailing = AssistantLocalSearch.parse("Tim san tu 50k den 100k moi gio o Quan 12")
        assertNotNull(rangeTrailing)
        assertEquals("12", rangeTrailing!!.district)
        assertEquals(50_000L, rangeTrailing.min)
        assertEquals(100_000L, rangeTrailing.max)

        // C12, C23, C24: Booking report periods
        assertEquals("THIS_MONTH", MyBookingsAssistantUseCase.period("Thang nay toi da dat bao nhieu don roi"))
        assertEquals("LAST_30_DAYS", MyBookingsAssistantUseCase.period("Toi da ton bao nhieu tien dat san trong 30 ngay qua"))
        assertEquals("RECENT", MyBookingsAssistantUseCase.period("Xem lai don da huy va don da hoan thanh cua toi"))

        // C18, C19: Venue address & rating questions
        assertEquals("pam badminton", AssistantSmartRules.venueInfoName("Dia chi san PAM Badminton o dau"))
        assertEquals("truong chinh 909", AssistantSmartRules.venueInfoName("San Truong Chinh 909 co tot khong may sao"))

        // #25: Select card by venue name
        val cards = listOf(AssistantCard("My Cơ Sở", "d", AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = "v1")))
        assertEquals("My Cơ Sở", AssistantSmartRules.selectCardByName("Tôi chọn My Cơ Sở", cards)?.title)

        // C31: Off-topic food blocked
        assertTrue(AssistantSmartRules.isGeneralBadmintonOffTopic("Quan an ngon gan san cau long Quan 10"))

        // C01-C11, C22, C34, C36: Feature guides
        val catalog = object : AssistantGuideCatalog {
            override val version = "test"
            override fun get(topic: String) = AssistantGuide(topic, "GUIDE:$topic", emptyList(), emptyList(), listOf("spec"))
            override fun match(text: String) = null
        }
        val guides = GuideAssistantUseCase(catalog)
        assertTrue(guides.forText("Lam sao de dang ky lam chu san")?.text?.contains("Hồ sơ chủ sân") == true)
        assertTrue(guides.forText("Toi muon xoa tai khoan thi lam the nao")?.text?.contains("Xóa tài khoản") == true)
        assertTrue(guides.forText("App co ho tro dang nhap bang Google hay so dien thoai khong")?.text?.contains("Google") == true)
        assertTrue(guides.forText("Dat san co phai dat coc truoc khong hay tra tai san duoc")?.text?.contains("30%") == true)
        assertTrue(guides.forText("Giu cho san duoc bao nhieu phut truoc khi bi huy")?.text?.contains("5 phút") == true)
        assertTrue(guides.forText("Xem danh sach san yeu thich o dau")?.text?.contains("Yêu thích") == true)
        assertTrue(guides.forText("Lam sao tham gia nhom cong dong cau long tren app")?.text?.contains("Cộng đồng") == true)
        assertTrue(guides.forText("Tat thong bao nhac lich o dau")?.text?.contains("Cài đặt thông báo") == true)
        assertTrue(guides.forText("Toi muon dat cung luc 2 san con o Truong Chinh 909 duoc khong")?.text?.contains("nhiều sân con") == true)
        assertTrue(guides.forText("How to book a badminton court and cancel booking")?.text?.contains("SmashNow") == true)
        assertTrue(guides.forText("Lam sao de admin duyet ho so chu san nhanh hon")?.text?.contains("Admin") == true)
    }

    @Test fun `deep date-time, ambiguous 9h-11h, distance, rating, amenities, courts, and min-rating`() {
        val today = LocalDate.of(2027, 1, 2)

        // 1. User's exact stuck flow: "9h-11h" -> "Buổi sáng", "Ngày 4/1 đi", "11h-13h ngày 4/1"
        val amb = AssistantSmartRules.ambiguousTimeRange("Tôi muốn đánh lúc 9h-11h có sân không", today)
        assertNotNull(amb)
        assertTrue(amb!!.prompt().contains("09:00–11:00") && amb.prompt().contains("21:00–23:00"))
        assertEquals("sang", AssistantSmartRules.resolveDayPartReply("Buổi sáng"))
        assertEquals("0900" to "1100", amb.resolve("sang"))
        assertEquals("2100" to "2300", amb.resolve("toi"))

        val withStart = AssistantPatch(venueQuery = "CLB Cầu Lông Trường Chinh 909", startTime = "1100", endTime = "1300")
        val afterDate = AssistantWindowQuery.continuation("Ngày 4/1 đi", withStart)
        assertNotNull(afterDate)
        assertEquals("${LocalDate.now().year}-01-04", afterDate!!.date)
        assertEquals("1100", afterDate.startTime)
        assertEquals("1300", afterDate.endTime)

        val both = AssistantWindowQuery.continuation("11h-13h ngày 4/1", AssistantPatch(venueQuery = "CLB Cầu Lông Trường Chinh 909"))
        assertNotNull(both)
        assertEquals("1100", both!!.startTime)
        assertEquals("1300", both.endTime)
        assertTrue(both.date!!.endsWith("-01-04"))

        val dur = AssistantWindowQuery.continuation("18h chơi 2 tiếng ngày mai", AssistantPatch())
        assertNotNull(dur)
        assertEquals("1800", dur!!.startTime)
        assertEquals("2000", dur.endTime)

        // Calendar slash date 4/1 via AssistantWindowQuery.parseFlexibleDate & continuation
        val calWindow = AssistantWindowQuery.continuation("ngày 4/1 từ 18h đến 20h", AssistantPatch(districtId = "q12"))
        assertNotNull(calWindow)
        assertTrue(calWindow!!.date!!.endsWith("-01-04"))
        assertEquals("1800", calWindow.startTime)
        assertEquals("2000", calWindow.endTime)

        // 2. Venue info aspects: DISTANCE, ADDRESS, RATING, AMENITIES, COURTS + follow-up pronouns
        val qDist = AssistantSmartRules.venueInfoQuery("Sân Trường Chinh 909 cách chỗ tôi bao nhiêu km?")
        assertEquals(VenueInfoAspect.DISTANCE, qDist?.aspect)
        assertEquals("truong chinh 909", qDist?.name)

        val qDistFollow = AssistantSmartRules.venueInfoQuery("Sân đó cách chỗ tôi bao xa?")
        assertEquals(VenueInfoAspect.DISTANCE, qDistFollow?.aspect)
        assertEquals("", qDistFollow?.name)

        val qRate = AssistantSmartRules.venueInfoQuery("Người ta đánh giá PAM Badminton ra sao?")
        assertEquals(VenueInfoAspect.RATING, qRate?.aspect)
        assertEquals("pam badminton", qRate?.name)

        val qAmen = AssistantSmartRules.venueInfoQuery("Sân PAM Badminton có chỗ gửi xe không?")
        assertEquals(VenueInfoAspect.AMENITIES, qAmen?.aspect)
        assertEquals("pam badminton", qAmen?.name)

        val qCourts = AssistantSmartRules.venueInfoQuery("Sân Trường Chinh 909 có mấy sân con?")
        assertEquals(VenueInfoAspect.COURTS, qCourts?.aspect)
        assertEquals("truong chinh 909", qCourts?.name)

        // 3. Min-rating search
        val mr1 = AssistantSmartRules.minRatingQuery("Sân nào trên 4.5 sao?")
        assertEquals(4.5, mr1!!.minRating, 0.01)
        assertNull(mr1.districtNumber)

        val mr2 = AssistantSmartRules.minRatingQuery("Có sân nào 5 sao ở Quận 12 không?")
        assertEquals(5.0, mr2!!.minRating, 0.01)
        assertEquals("12", mr2.districtNumber)
    }

    @Test fun `vietnamese edge cases - past dates, 1h-5h sang, ruoi, tren gio, multi-particle ordinals, compound calendar search`() = runBlocking {
        val today = LocalDate.of(2027, 1, 2)

        // 1. Multi-particle trailing fillers & "sân 2 đi nhé / đi nhứ / sân số 2"
        assertTrue(AssistantSearchHints.isOrdinalSelection("Sân 2 đi nhé"))
        assertTrue(AssistantSearchHints.isOrdinalSelection("Sân 2 đi nhứ"))
        assertTrue(AssistantSearchHints.isOrdinalSelection("Sân số 2 nha bạn"))
        assertEquals(1, AssistantSearchHints.ordinalCardIndex("Sân 2 đi nhé", 3))
        assertEquals(1, AssistantSearchHints.ordinalCardIndex("Sân 2 đi nhứ", 3))

        // 2. "1h-5h đi" (ambiguous rạng sáng vs buổi chiều) & "1h-5h sáng đi" (inherits sáng!)
        val amb15 = AssistantSmartRules.ambiguousTimeRange("1h-5h đi", today)
        assertNotNull(amb15)
        assertTrue(amb15!!.isAfternoonSecondOption)
        assertTrue(amb15.prompt().contains("01:00–05:00") && amb15.prompt().contains("13:00–17:00"))
        assertEquals("1300" to "1700", amb15.resolve("chieu"))

        val explicit15 = AssistantWindowQuery.continuation("1h-5h sáng đi", AssistantPatch())
        assertEquals("0100", explicit15?.startTime)
        assertEquals("0500", explicit15?.endTime)

        val evening79 = AssistantWindowQuery.continuation("7h-9h tối nhé", AssistantPatch())
        assertEquals("1900", evening79?.startTime)
        assertEquals("2100", evening79?.endTime)

        // 3. Vietnamese "rưỡi" & half-hour durations
        val half = AssistantWindowQuery.continuation("7 rưỡi đến 9 rưỡi sáng", AssistantPatch())
        assertEquals("0730", half?.startTime)
        assertEquals("0930", half?.endTime)

        val durHalf = AssistantWindowQuery.continuation("18h chơi 1 tiếng rưỡi ngày mai", AssistantPatch())
        assertEquals("1800", durHalf?.startTime)
        assertEquals("1930", durHalf?.endTime)

        // 4. Past dates, impossible dates, >30 days, reversed & midnight-crossing times
        assertTrue(AssistantSmartRules.invalidBookingDateReply("Ngày 1/12/2026", today)?.contains("đã qua") == true)
        assertTrue(AssistantSmartRules.invalidBookingDateReply("Đặt sân hôm qua 18h-20h", today)?.contains("đã qua") == true)
        assertTrue(AssistantSmartRules.invalidBookingDateReply("Ngày 30/2", today)?.contains("không hợp lệ") == true)
        assertTrue(AssistantSmartRules.invalidBookingDateReply("Ngày 15/3/2027", today)?.contains("30 ngày") == true)
        assertNull(AssistantSmartRules.invalidBookingDateReply("Ngày 3/1", today))
        assertNull(AssistantSmartRules.invalidBookingDateReply("Hôm qua tôi đã đặt sân nào không", today))

        assertTrue(AssistantSmartRules.invalidDurationReply("20h-18h")?.contains("sau giờ bắt đầu") == true)
        assertTrue(AssistantSmartRules.invalidDurationReply("22h-1h")?.contains("nửa đêm") == true)

        // 5. "trên giờ" & natural priceUnit replies ("Trên giờ là mỗi giờ đấy")
        val pTrenGio = AssistantLocalSearch.parse("dưới 100k trên giờ")
        assertNotNull(pTrenGio)
        assertFalse(pTrenGio!!.askUnit)
        assertEquals(99_999L, pTrenGio.max)

        val unitCtx = AssistantContext(intent = AssistantIntent.SEARCH, pendingField = "priceUnit")
        val unitBase = AssistantPatch(priceMax = 99_999L, priceUnit = AssistantPriceUnit.UNKNOWN)
        val unitReply = AssistantFollowUp.filters("Trên giờ là mỗi giờ đấy", unitCtx, unitBase, fakeReader)
        assertEquals(AssistantPriceUnit.HOUR, unitReply?.patch?.priceUnit)

        val totalReply = AssistantFollowUp.filters("Tính cả buổi giúp mình", unitCtx, unitBase, fakeReader)
        assertEquals(AssistantPriceUnit.TOTAL, totalReply?.patch?.priceUnit)

        // 6. Compound calendar + price + window in one shot ("Tìm sân ngày 3/1 dưới 100k trên giờ, từ 12h-15h")
        val compound = AssistantSmartRules.compoundCalendarSearch("Tìm sân ngày 3/1 dưới 100k trên giờ, từ 12h-15h", fakeReader, today)
        assertNotNull(compound)
        assertNull(compound!!.second) // no priceUnit clarification needed!
        assertEquals("1200", compound.first.startTime)
        assertEquals("1500", compound.first.endTime)
        assertEquals(99_999L, compound.first.priceMax)
        assertEquals(AssistantPriceUnit.HOUR, compound.first.priceUnit)
    }
}
