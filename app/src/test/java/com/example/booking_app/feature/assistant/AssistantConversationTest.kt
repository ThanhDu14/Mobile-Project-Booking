package com.example.booking_app.feature.assistant

import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.core.session.*
import com.example.booking_app.core.testing.MainDispatcherRule
import com.example.booking_app.feature.assistant.domain.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantConversationTest {
    @get:Rule val main = MainDispatcherRule()
    @Test fun verifyOriginalPricesAndNeverReapplyStrictBounds() {
        val base = AssistantPatch(districtId = "q12", venueQuery = "A", courtLabel = "Sân 1",
            priceMax = 99999, priceUnit = AssistantPriceUnit.HOUR)
        val change = AssistantPatch(districtId = "q1", priceMax = 100000)
        val moved = requireNotNull(AssistantFollowUp.verifiedMerge(base, change, "Đổi sang Q1", null))
        assertNull(moved.venueQuery)
        assertNull(moved.courtLabel)
        assertEquals(99999L, moved.priceMax)
        for ((op, expected) in mapOf("dưới" to 99999L, "tối đa" to 100000L, "trên" to 100001L, "từ" to 100000L)) {
            val result = requireNotNull(AssistantFollowUp.verifiedMerge(base, change, "Chọn sân $op 100k/h có gửi xe", null))
            assertEquals(expected, result.priceMax ?: result.priceMin)
        }
        assertNull(AssistantFollowUp.verifiedMerge(base, change, "Rẻ hơn", null))
        assertEquals(89999L, AssistantFollowUp.verifiedMerge(base, change, "Rẻ hơn", 90000)?.priceMax)
        assertNull(AssistantFollowUp.verifiedMerge(base.copy(priceUnit = AssistantPriceUnit.TOTAL), change, "Rẻ hơn", 90000))
        val unresolved = requireNotNull(AssistantFollowUp.verifiedMerge(base, change, "Dưới 100k", null))
        assertEquals(AssistantPriceUnit.UNKNOWN, unresolved.priceUnit)
        assertEquals(99999L, unresolved.priceMax)
        assertNull(AssistantLocalSearch.parse("Tìm sân từ 18h"))
        val hours = AssistantPatch(startTime = "1800", endTime = "2000")
        assertEquals(hours, AssistantFollowUp.verifiedMerge(AssistantPatch(), hours, "Tìm sân từ 18h đến 20h", null))
    }

    @Test fun cheapFollowUpsKeepAreaRangeAndPendingUnit() = runTest {
        val basic = AssistantViewModelGuideTest.Reader()
        val seen = mutableListOf<AssistantPatch>()
        val reader = object : AssistantReader by basic {
            override suspend fun namedDistrictId(name: String) = if (name == "tan binh") "tb" else null
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                seen += patch
                return basic.search(patch, options)
            }
        }
        val (vm, api) = AssistantViewModelGuideTest().setup(reader = reader)
        runCurrent()
        for (turn in listOf("Tim san Q12 tu 80k den 120k/gio", "Doi sang Tan Binh", "Gia re nhat")) {
            vm.send(turn)
            runCurrent()
        }
        assertEquals(3, seen.size)
        assertEquals("tb", seen.last().districtId)
        assertEquals(80000L, seen.last().priceMin)
        assertEquals(120000L, seen.last().priceMax)
        assertEquals("PRICE_ASC", seen.last().sort)
        vm.send("Dưới 100k")
        runCurrent()
        vm.send("Giá mềm")
        runCurrent()
        assertEquals(3, seen.size)
        vm.send("Mỗi giờ")
        runCurrent()
        assertEquals(4, seen.size)
        assertEquals(99999L, seen.last().priceMax)
        assertEquals("tb", seen.last().districtId)
        assertTrue(api.calls.isEmpty())
    }

    @Test fun negatedComparisonDoesNotImposeLowerCap() {
        val base = AssistantPatch(priceMax = 120000, priceUnit = AssistantPriceUnit.HOUR, sort = "RATING")
        val result = AssistantFollowUp.verifiedMerge(base, AssistantPatch(sort = "PRICE_ASC"),
            "Không cần rẻ hơn, ưu tiên đánh giá tốt", 90000)
        assertEquals(base, result)
    }

    @Test fun ordinalAvailabilityAndBookingUseOnlyLatestVenueCards() = runTest {
        val cards = listOf("A", "B").map {
            AssistantCard(it, "Tân Bình", AssistantAction(
                AssistantActionKind.OPEN_VENUE, venueId = it))
        }
        val seen = mutableListOf<AssistantPatch>()
        val reader = object : AssistantReader by AssistantViewModelGuideTest.Reader() {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                seen += patch
                return AssistantPresentation.create("Danh sách", if (patch.districtId == "q1") emptyList() else cards, sourceVersion = "020")
            }
        }
        val (vm, api) = AssistantViewModelGuideTest().setup(reader = reader)
        runCurrent()
        fun ask(text: String): AssistantMessage {
            vm.send(text)
            runCurrent()
            assertTrue(api.calls.isEmpty())
            return vm.uiState.value.messages.last().also { assertFalse(it.fromUser) }
        }
        ask("Tìm sân Q12")
        ask("Giá rẻ nhất")
        ask("Không cần rẻ hơn, ưu tiên đánh giá tốt.")
        assertEquals("RATING", seen.last().sort)
        assertNull(seen.last().priceMax)
        val availability = ask("Sân thứ hai còn trống không?")
        assertEquals("B", availability.cards.single().action?.venueId)
        assertTrue(availability.text.contains("ngày") && availability.text.contains("giờ"))
        val safe = ask("Đặt sân này cho tôi.")
        assertEquals("B", safe.cards.single().action?.venueId)
        assertTrue(safe.text.contains("không tự động"))
        ask("Tìm sân Q1")
        assertTrue(ask("Sân thứ hai còn trống không?").cards.isEmpty())
        assertTrue(ask("Đặt sân này cho tôi.").cards.isEmpty())
    }

    @Test fun tomorrowKeepsPreviousHoursButNeverInventsThem() = runTest {
        val ctx = AssistantContext(intent = AssistantIntent.SEARCH)
        val prior = AssistantPatch(date = "2026-12-12", startTime = "1930", endTime = "2100", districtId = "q12")
        val question = "Giữ nguyên giờ nhưng đổi sang ngày mai."
        val day = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1).toString()
        val reader = AssistantViewModelGuideTest.Reader()
        assertEquals(prior.copy(date = day), AssistantFollowUp.filters(question, ctx, prior, reader)?.patch)
        assertNull(AssistantFollowUp.filters(question, ctx, AssistantPatch(), reader))
    }

    @Test fun timedOrdinalRechecksTheVenueIdEvenWithDuplicateNames() = runTest {
        val seen = mutableListOf<AssistantPatch>()
        fun card(id: String) = AssistantCard("Cơ sở A", "Sân mẫu", AssistantAction(
            AssistantActionKind.OPEN_VENUE, venueId = id))
        val reader = object : AssistantReader by AssistantViewModelGuideTest.Reader() {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                seen += patch
                val cards = if (seen.size == 1) listOf(card("a"), card("b")) else listOf(card("a"))
                return AssistantPresentation.create("Kết quả", cards, sourceVersion = "020")
            }
        }
        val (vm, api) = AssistantViewModelGuideTest().setup(reader = reader)
        runCurrent()
        vm.send("Sân 1 tại Cơ sở A ngày 20/12/2026 từ 18h đến 20h còn trống không?")
        runCurrent()
        vm.send("Sân thứ hai còn trống không?")
        runCurrent()
        assertEquals(2, seen.size)
        assertEquals("1800", seen.last().startTime)
        assertEquals("2000", seen.last().endTime)
        assertTrue(vm.uiState.value.messages.last().cards.isEmpty())
        assertTrue(vm.uiState.value.messages.last().text.contains("chưa xác nhận"))
        assertTrue(api.calls.isEmpty())
    }

    @Test fun twentyPlayerConversations() = runTest {
        data class Case(val next: String, val area: String?, val min: Long? = null, val max: Long? = null)
        // Each conversation starts in Q12 with a strict hourly cap.
        val cases = listOf(
            Case("Đổi sang Tân Bình", "tb", max = 99999),
            Case("Chuyển qua quận 10", "q10", max = 99999),
            Case("Chuyển sang Q.3", "q3", max = 99999),
            Case("Sân khác", "q12", max = 99999),
            Case("Dưới 80k/giờ", "q12", max = 79999),
            Case("Tối đa 80k/h", "q12", max = 80000),
            Case("Trên 100k/giờ", "q12", min = 100001),
            Case("Từ 100k/h", "q12", min = 100000),
            Case("Tìm sân ở Q1", "q1"),
            Case("Chọn sân Tân Bình", "tb"),
            Case("Tìm sân Tân Bình dưới 80k/h", "tb", max = 79999),
            Case("Tìm sân q10 tối đa 100k/h", "q10", max = 100000),
            Case("Tối đa 75k|Theo giờ", "q12", max = 75000),
            Case("Tối đa 75k|Đổi sang Tân Bình|Mỗi giờ", "tb", max = 75000),
            Case("Lịch sắp tới|Dưới 60k/h", null, max = 59999),
            Case("xin chào|Dưới 60k/h", null, max = 59999),
            Case("CLEAR|Dưới 60k/h", null, max = 59999),
            Case("SWITCH|Dưới 60k/h", null, max = 59999),
            Case("Tìm sân gần tôi|Dưới 60k/h", null, max = 59999),
            Case("Tôi muốn đánh cầu sân ngẫu nhiên", null)
        )
        val failures = mutableListOf<String>()
        for (case in cases) {
            val states = MutableStateFlow<SessionState>(SessionState.SignedIn("a", AppRole.PLAYER, true))
            val basic = AssistantViewModelGuideTest.Reader()
            val seen = mutableListOf<AssistantPatch>()
            val reader = object : AssistantReader by basic {
                override suspend fun namedDistrictId(name: String) = if (name == "tan binh") "tb" else null
                override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                    seen += patch
                    return basic.search(patch, options)
                }
            }
            val (vm, api) = AssistantViewModelGuideTest().setup(states = states, reader = reader)
            runCurrent()
            vm.send("Tìm sân Quận 12 dưới 100k/giờ")
            runCurrent()
            for (next in case.next.split('|')) {
                when (next) {
                    "CLEAR" -> vm.clearHistory()
                    "SWITCH" -> states.value = SessionState.SignedIn("b", AppRole.PLAYER, true)
                    else -> vm.send(next)
                }
                runCurrent()
            }
            val result = seen.last()
            if (seen.size < 2 || api.calls.isNotEmpty() || result.districtId != case.area ||
                result.priceMin != case.min || result.priceMax != case.max) failures.add(case.next)
        }
        assertEquals(emptyList<String>(), failures)
    }

    @Test fun `crossing midnight keeps explicit prior date while new tomorrow follows current day`() {
        val beforeMidnight = AssistantPatch(districtId = "q12", date = "2026-12-13", startTime = "1900", endTime = "2100")
        val kept = requireNotNull(AssistantFollowUp.verifiedMerge(beforeMidnight, AssistantPatch(districtId = "tb"), "Đổi sang Tân Bình", null))
        assertEquals("2026-12-13", kept.date)
        assertEquals("tb", kept.districtId)
        val afterMidnight = requireNotNull(AssistantFollowUp.verifiedMerge(beforeMidnight, AssistantPatch(date = "2026-12-15"), "Đổi sang ngày mai", null))
        assertEquals("2026-12-15", afterMidnight.date)
        assertEquals("1900", afterMidnight.startTime)
    }

    @Test fun personalScheduleAcceptsReversedOrderAndShortForms() {
        for ((q, period) in mapOf("Tối mai mình có lịch không?" to "TOMORROW_EVENING",
            "Xem lịch sáng mai" to "TOMORROW_MORNING", "Chiều nay có kèo nào ko?" to "TODAY_AFTERNOON",
            "Tôi có lịch nào tối nay không?" to "TODAY_EVENING", "mai tui co lich ko" to "TOMORROW")) {
            assertEquals(q, period, AssistantFollowUp.bookingPeriod(q))
        }
        assertNull(AssistantFollowUp.bookingPeriod("Tối nay còn sân trống không?"))
        assertNull(AssistantFollowUp.bookingPeriod("Xem lịch sáng mai của người khác"))
    }

    @Test fun shortDistrictAndUnitAnswersKeepOtherConstraints() = runTest {
        val reader = object : AssistantReader by AssistantViewModelGuideTest.Reader() {
            override suspend fun namedDistrictId(name: String) = if (name == "tan binh") "tb" else null
        }
        val prior = AssistantPatch(date = "2026-12-21", startTime = "1930", endTime = "2100",
            priceMax = 99999, priceUnit = AssistantPriceUnit.HOUR)
        val ctx = AssistantContext(intent = AssistantIntent.SEARCH, pendingField = "location")
        for ((turn, id) in mapOf("Quận 12" to "q12", "Q.10" to "q10", "ở Tân Bình" to "tb")) {
            assertEquals(turn, prior.copy(districtId = id), AssistantFollowUp.filters(turn, ctx, prior, reader)?.patch)
        }
        assertNull(AssistantFollowUp.filters("Q.10", AssistantContext(), prior, reader))
        assertNull(AssistantFollowUp.filters("Quận 12 hoặc 10", ctx, prior, reader))
        for (turn in listOf("một tiếng", "mỗi tiếng", "theo tiếng")) {
            assertEquals(prior, AssistantFollowUp.filters(turn, ctx.copy(pendingField = "priceUnit"),
                prior.copy(priceUnit = AssistantPriceUnit.UNKNOWN), reader)?.patch)
        }
        assertEquals(AssistantPriceUnit.TOTAL, AssistantFollowUp.filters("cho cả buổi",
            ctx.copy(pendingField = "priceUnit"), prior.copy(priceUnit = AssistantPriceUnit.UNKNOWN), reader)?.patch?.priceUnit)
    }

    @Test fun colloquialBudgetAndComparisonRespectAllBounds() = runTest {
        val prior = AssistantPatch(districtId = "q12", priceMin = 70000, priceUnit = AssistantPriceUnit.HOUR)
        for (q in listOf("ko quá 100k/tiếng", "100k mỗi tiếng đổ lại", "100k trở xuống mỗi giờ")) {
            val price = AssistantFollowUp.filters(q, AssistantContext(intent = AssistantIntent.SEARCH),
                prior, AssistantViewModelGuideTest.Reader())?.patch
            assertEquals(q, 100000L, price?.priceMax)
            assertEquals("q12", price?.districtId)
            assertEquals(AssistantPriceUnit.HOUR, price?.priceUnit)
        }
        fun cheaper(q: String) = AssistantFollowUp.verifiedMerge(prior, AssistantPatch(priceMax = 90000), q, 90000)
        assertEquals(79999L, cheaper("Rẻ hơn nhưng dưới 80k/tiếng")?.priceMax)
        assertNull(cheaper("Rẻ hơn nhưng dưới 70k/h"))
        assertNull(cheaper("Rẻ hơn nhưng dưới 80k"))
        assertNull(cheaper("Rẻ hơn nhưng trên 90k/h"))
        assertNull(AssistantLocalSearch.parse("100k/giờ đổ lại và có gửi xe"))
    }

    @Test fun incompleteOrdinalRequestKeepsTheChosenVenueAcrossTurns() = runTest {
        val cards = listOf("A", "B").map { AssistantCard(it, "Q12",
            AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = it)) }
        val seen = mutableListOf<AssistantPatch>()
        val reader = object : AssistantReader by AssistantViewModelGuideTest.Reader() {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                seen += patch
                val results = if (seen.size == 3) listOf(cards.first().copy(title = "B")) else cards
                return AssistantPresentation.create("Danh sách", results, sourceVersion = "020")
            }
        }
        val (vm, api) = AssistantViewModelGuideTest().setup(reader = reader)
        runCurrent()
        fun ask(text: String): AssistantMessage {
            vm.send(text)
            runCurrent()
            assertTrue(text, api.calls.isEmpty())
            return vm.uiState.value.messages.last()
        }
        ask("Tìm sân Q12 dưới 100k/h")
        ask("Sân thứ hai còn trống không?")
        assertTrue(ask("Ngày mai").text.contains("giờ"))
        assertTrue(ask("6h-8h").text.contains("sáng"))
        assertEquals(1, seen.size)
        assertEquals("B", ask("từ 19:30 đến 21:00").cards.single().action?.venueId)
        assertEquals("1930", seen.last().startTime)
        assertEquals("2100", seen.last().endTime)
        assertEquals(99999L, seen.last().priceMax)
        assertEquals("q12", seen.last().districtId)
        assertTrue(ask("Sân đầu tiên còn trống không?").cards.isEmpty())
    }
}

class AssistantShortWindowTest {
    @Test fun relativeDatesAndMinuteGridRequireAnUnambiguousWindow() {
        val base = AssistantPatch(venueQuery = "B", districtId = "q1")
        val tomorrow = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1).toString()
        val expected = base.copy(date = tomorrow, startTime = "1800", endTime = "2000")
        for (text in listOf("mai 18h–20h", "Ngày mai từ 6h tối đến 8h tối", "ngay mai 18:00-20:00")) {
            assertEquals(text, expected, AssistantWindowQuery.continuation(text, base))
        }
        val hours = requireNotNull(AssistantWindowQuery.continuation("18h-20h", base))
        assertNull(hours.date)
        assertEquals(expected, AssistantWindowQuery.continuation("Mai", hours))
        for (text in listOf("18h15-20h", "18h-18h30", "22h-1h", "20h-18h", "6h-8h")) {
            assertEquals(text, base, AssistantWindowQuery.continuation(text, base))
        }
        assertNull(AssistantWindowQuery.continuation("mai 18h-20h hoặc 21h", base))
    }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantAvailabilityReplyTest {
    @get:Rule val main = MainDispatcherRule()

    @Test fun dateAfterSuggestionsAndBudgetDuringSelectionKeepTheirOwnScope() = runTest {
        val seen = mutableListOf<AssistantPatch>()
        val reader = object : AssistantReader by AssistantViewModelGuideTest.Reader() {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                seen += patch
                val cards = listOf("A", "B").map { AssistantCard(it, "Q12",
                    AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = it)) }
                return AssistantPresentation.create("Bạn muốn chơi ngày nào, lúc mấy giờ?", cards, sourceVersion = "020")
            }
        }
        val (vm, api) = AssistantViewModelGuideTest().setup(reader = reader)
        runCurrent()
        fun ask(text: String): AssistantMessage {
            vm.send(text)
            runCurrent()
            assertTrue(text, api.calls.isEmpty())
            return vm.uiState.value.messages.last()
        }
        ask("Tìm sân Q12")
        assertEquals(2, ask("Mai 18h–20h").cards.size)
        assertNull(seen.last().venueQuery)
        assertEquals("1800", seen.last().startTime)
        ask("Tìm sân Q12")
        ask("Sân thứ hai còn trống không?")
        ask("Dưới 100k")
        assertTrue(ask("mỗi tiếng").text.contains("giờ"))
        assertEquals(3, seen.size)
        assertTrue(ask("18h-20h").text.contains("ngày"))
        assertEquals("B", ask("Ngày mai").cards.single().action?.venueId)
        assertEquals(4, seen.size)
        assertEquals(99999L, seen.last().priceMax)
    }

    @Test fun negationRemovesInheritedRatingAndKeepsTheDistrict() = runTest {
        val old = AssistantPatch(districtId = "q12", sort = "RATING")
        val result = AssistantFollowUp.verifiedMerge(old, AssistantPatch(sort = "RATING"),
            "Không cần đánh giá tốt", null)
        assertEquals(AssistantPatch(districtId = "q12"), result)
        val context = AssistantContext.of(AssistantIntent.SEARCH, null, old)
        val filtered = AssistantFollowUp.filters("Không cần đánh giá tốt", context, old, AssistantViewModelGuideTest.Reader())
        assertEquals(result, filtered?.patch)
        assertEquals("thu duc", AssistantSearchHints.districtCandidate("Sân Thủ Đức"))
    }
}
