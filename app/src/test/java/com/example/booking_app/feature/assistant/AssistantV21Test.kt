package com.example.booking_app.feature.assistant

import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.testing.MainDispatcherRule
import com.example.booking_app.feature.assistant.domain.*
import java.time.ZonedDateTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantV21Test {
    @get:Rule val main = MainDispatcherRule()

    @Test fun alternativesReleaseSelectionButRetainBudgetAndLocation() = runTest {
        val calls = mutableListOf<Pair<AssistantPatch, AssistantSearchOptions>>()
        val basic = AssistantViewModelGuideTest.Reader()
        val reader = object : AssistantReader by basic {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                calls += patch to options
                return basic.search(patch, options)
            }
        }
        val (vm, api) = AssistantViewModelGuideTest().setup(reader = reader)
        runCurrent()
        for (turn in listOf("Tìm sân Q12 dưới 100k/h", "Chọn sân đầu tiên", "Còn sân nào khác không?")) {
            vm.send(turn)
            runCurrent()
        }
        assertTrue(api.calls.isEmpty())
        val (criteria, options) = calls.last()
        assertEquals(setOf("v1"), options.excludeVenueIds)
        assertNull(criteria.venueQuery)
        assertEquals("q12", criteria.districtId)
        assertEquals(99999L, criteria.priceMax)
        assertEquals("v2", vm.uiState.value.messages.last().cards.single().action?.venueId)
    }

    @Test fun modelBookingDateIsNotLostOrReplacedByAnUnboundedQuery() = runTest {
        val periods = mutableListOf<String?>()
        val reader = object : AssistantReader by AssistantViewModelGuideTest.Reader() {
            override suspend fun myBookings(period: String?): AssistantPresentation {
                periods += period
                return AssistantPresentation.create("Lịch", sourceVersion = "060")
            }
        }
        val (vm, api) = AssistantViewModelGuideTest().setup(reader = reader)
        runCurrent()
        for (date in listOf("2026-12-22", "2026-02-31")) {
            vm.send("Kiểm tra giúp các lịch mình đặt vào ngày $date")
            runCurrent()
            val (request, response) = api.calls.last()
            response.complete(AssistantReply(requestId = request.requestId, conversationId = request.conversationId,
                contextRevision = request.contextRevision, intent = AssistantIntent.MY_BOOKINGS, status = "PARSED",
                patch = AssistantPatch(date = date), usage = AssistantUsage(serviceAvailable = true)))
            runCurrent()
        }
        assertEquals(listOf("2026-12-22"), periods)
    }

    @Test fun singleCourtWindowCannotExceedEightSlots() {
        val now = ZonedDateTime.parse("2026-12-19T16:00:00+07:00")
        fun allowed(end: String) = requireNotNull(BookingSearchWindow.parse("20261220", "1800", end)).isBookableAt(now)
        assertTrue(allowed("2200"))
        assertFalse(allowed("2230"))
        assertFalse(allowed("2300"))
        assertNull(AssistantWindowQuery.continuation("mai 18h-23h", AssistantPatch())?.startTime)
    }

    @Test fun secondSendCannotInvalidateAnActiveRequest() = runTest {
        val (vm, api, history) = AssistantViewModelGuideTest().setup()
        runCurrent()
        vm.send("Tìm sân Q10 có chỗ giữ xe")
        vm.send("Dưới 100k")
        runCurrent()
        assertEquals(1, history.saved.size)
        api.finish(0, "q10")
        runCurrent()
        assertEquals("q10", vm.uiState.value.messages.last().text)
        vm.send("Dưới 100k")
        runCurrent()
        assertTrue(vm.uiState.value.messages.last().text.contains("mỗi giờ"))
    }

    @Test fun pendingDoesNotDestroySearchContext() = runTest {
        val (vm, api) = AssistantViewModelGuideTest().setup()
        runCurrent()
        vm.send("Tìm sân Q12")
        runCurrent()
        vm.send("Chỗ này có nhà tắm không?")
        runCurrent()
        val (r, response) = api.calls.single()
        response.complete(AssistantReply(requestId = r.requestId, conversationId = r.conversationId,
            contextRevision = r.contextRevision, status = "PENDING", usage = AssistantUsage(serviceAvailable = true)))
        runCurrent()
        vm.send("Giá rẻ nhất")
        runCurrent()
        assertEquals(1, api.calls.size)
        assertEquals("q12", vm.uiState.value.messages.last().text)
    }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantBudgetV21Test {
    @get:Rule val main = MainDispatcherRule()
    @Test fun totalBudgetWaitsForWindowAndSurvivesLocationEdits() = runTest {
        val calls = mutableListOf<AssistantPatch>()
        val reader = object : AssistantReader by AssistantViewModelGuideTest.Reader() {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                calls += patch
                return AssistantPresentation.create("Sân", sourceVersion = "020")
            }
        }
        val (vm, api) = AssistantViewModelGuideTest().setup(reader = reader)
        runCurrent()
        for (turn in listOf("Tìm sân Q12 dưới 200k cho cả buổi", "Đổi sang Q10", "Ngày mai", "18h-20h")) {
            vm.send(turn)
            runCurrent()
            assertTrue(turn, api.calls.isEmpty())
        }
        val result = calls.single()
        assertEquals(199999L, result.priceMax)
        assertEquals(AssistantPriceUnit.TOTAL, result.priceUnit)
        assertEquals("q10", result.districtId)
        assertEquals("1800", result.startTime)
        assertEquals("2000", result.endTime)
    }

    @Test fun naturalPriceBoundUsesOriginalUnitWithoutGuessingDuration() {
        val patch = AssistantPatch(districtId = "q12", priceMax = 200000)
        val verified = AssistantFollowUp.verifiedMerge(AssistantPatch(), patch,
            "Tìm sân Q12 tối mai từ 18h đến 20h, tổng dưới 200k", null)
        assertEquals(199999L, verified?.priceMax)
        assertEquals(AssistantPriceUnit.TOTAL, verified?.priceUnit)
        assertNull(AssistantFollowUp.verifiedMerge(AssistantPatch(), patch, "Dưới 80k/h hoặc tổng dưới 200k", null))
    }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantInteractionV21Test {
    @get:Rule val main = MainDispatcherRule()

    @Test fun quickRepliesDoNotGuessPeriodWithoutAnExplicitHint() = runTest {
        val calls = mutableListOf<AssistantPatch>()
        val basic = AssistantViewModelGuideTest.Reader()
        val reader = object : AssistantReader by basic {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                calls += patch
                return basic.search(patch, options)
            }
        }
        val (vm, api) = AssistantViewModelGuideTest().setup(reader = reader)
        runCurrent()
        vm.send("Tìm sân Q12")
        runCurrent()
        assertTrue("Sân khác" in vm.uiState.value.suggestions)
        vm.send("Tối mai")
        runCurrent()
        vm.send("6 tới 8")
        runCurrent()
        assertTrue(api.calls.isEmpty())
        assertEquals("1800", calls.last().startTime)
        assertEquals("2000", calls.last().endTime)
        assertTrue("Sớm hơn 30 phút" in vm.uiState.value.suggestions)
        val before = calls.last()
        vm.send("Sớm hơn 30 phút")
        runCurrent()
        assertEquals(before.copy(startTime = "1730", endTime = "1930"), calls.last())
        vm.send("Muộn hơn 30 phút")
        runCurrent()
        assertEquals(before, calls.last())
        vm.send("Dưới 200k")
        runCurrent()
        assertEquals(listOf("Mỗi giờ", "Cả buổi"), vm.uiState.value.suggestions)
        vm.newConversation()
        runCurrent()
        assertTrue(vm.uiState.value.suggestions.isEmpty())
    }

    @Test fun checkingPendingUsesOriginalCorrelationOnlyOnceAndClearsButton() = runTest {
        val (vm, api) = AssistantViewModelGuideTest().setup()
        runCurrent()
        vm.send("Tìm sân Q12 có chỗ gửi xe")
        runCurrent()
        val (r, deferred) = api.calls.single()
        deferred.complete(AssistantReply(requestId = r.requestId, conversationId = r.conversationId,
            contextRevision = r.contextRevision, status = "PENDING", usage = AssistantUsage(serviceAvailable = true)))
        runCurrent()
        assertTrue(vm.uiState.value.canCheckPending)
        vm.checkPending()
        advanceTimeBy(1001)
        runCurrent()
        assertEquals(listOf(r.requestId), api.polls)
        assertEquals(1, api.calls.size)
        assertFalse(vm.uiState.value.canCheckPending)
        assertEquals("q12", vm.uiState.value.messages.last().text)
        vm.checkPending()
        advanceTimeBy(1001)
        runCurrent()
        assertEquals(1, api.polls.size)
    }

    @Test fun shiftNeverRollsOverToAnotherDay() {
        assertNull(AssistantWindowQuery.shift("0000", "0100", -30))
        assertNull(AssistantWindowQuery.shift("2300", "2400", 30))
        assertEquals("2300" to "2400", AssistantWindowQuery.shift("2230", "2330", 30))
    }

    @Test fun cheaperThanSecondCardRequiresAnExplicitReferenceAndKeepsDistrict() = runTest {
        val calls = mutableListOf<AssistantPatch>()
        val basic = AssistantViewModelGuideTest.Reader()
        val reader = object : AssistantReader by basic {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                calls += patch
                val first = basic.search(AssistantPatch(sort = "RATING"), options).cards.single()
                return AssistantPresentation.create("Kết quả", listOf(first.copy(hourlyPrice = 90000),
                    first.copy(title = "B", action = first.action!!.copy(venueId = "v2"), hourlyPrice = 75000)), sourceVersion = "020")
            }
        }
        val (vm, api) = AssistantViewModelGuideTest().setup(reader = reader)
        runCurrent()
        vm.send("Tìm sân Q12")
        runCurrent()
        vm.send("Rẻ hơn")
        runCurrent()
        assertEquals(1, calls.size)
        assertTrue(vm.uiState.value.messages.last().text.contains("so với sân nào"))
        vm.send("Rẻ hơn sân thứ hai")
        runCurrent()
        assertTrue(api.calls.isEmpty())
        assertEquals(74999L, calls.last().priceMax)
        assertEquals("q12", calls.last().districtId)
        assertEquals("PRICE_ASC", calls.last().sort)
    }

    @Test fun invalidCalendarDateIsClarifiedLocally() = runTest {
        val (vm, api) = AssistantViewModelGuideTest().setup()
        runCurrent()
        vm.send("Lịch đặt sân ngày 31/02/2027")
        runCurrent()
        assertTrue(api.calls.isEmpty())
        assertTrue(vm.uiState.value.messages.last().text.contains("không hợp lệ"))
    }

    @Test fun s1KeepsTheDayForTimeOnlyFollowUpAndRequiresHoursForAvailability() = runTest {
        val calls = mutableListOf<AssistantPatch>()
        val basic = AssistantViewModelGuideTest.Reader()
        val reader = object : AssistantReader by basic {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                calls += patch
                return basic.search(patch, options)
            }
        }
        val (vm, api) = AssistantViewModelGuideTest().setup(reader = reader)
        runCurrent()
        val day = AssistantPatch(date = "2026-12-19", sort = "RATING")
        fun answer(text: String, intent: AssistantIntent, missing: String? = null) {
            vm.newConversation()
            runCurrent()
            vm.send(text)
            runCurrent()
            val (req, response) = api.calls.last()
            assertEquals(text, req.text)
            response.complete(AssistantReply(requestId = req.requestId, conversationId = req.conversationId,
                contextRevision = req.contextRevision, status = "PARSED", intent = intent, patch = day.copy(sort = "PRICE_ASC"),
                source = "GENERATED", missingField = missing, usage = AssistantUsage(serviceAvailable = true)))
            runCurrent()
        }
        for (text in listOf("Nay đánh đâu cho vui, ưu tiên chỗ được khen nhiều?",
            "Nay danh dau cho vui uu tien cho duoc khen nhieu")) {
            answer(text, AssistantIntent.SEARCH)
            assertTrue(vm.uiState.value.messages.last().cards.isNotEmpty())
            vm.send("20h-22h")
            runCurrent()
            assertEquals(day.copy(startTime = "2000", endTime = "2200"), calls.last())
        }
        assertEquals(2, api.calls.size)
        for ((q, intent) in listOf("Hôm nay còn sân trống không?" to AssistantIntent.SEARCH,
            "Muốn đặt sân để chơi hôm nay" to AssistantIntent.PREPARE_BOOKING)) {
            answer(q, intent)
            assertTrue(vm.uiState.value.messages.last().cards.isEmpty())
            assertTrue(vm.uiState.value.messages.last().text.contains("mấy giờ"))
        }
        answer("Tìm sân chơi lúc 6h hôm nay", AssistantIntent.SEARCH, "time")
        assertTrue(vm.uiState.value.messages.last().cards.isEmpty())
    }

    @Test fun explicitRatingWinsWithoutChangingConflictingOrNegatedRequests() {
        val price = AssistantPatch(sort = "PRICE_ASC", districtId = "q12", date = "2026-12-19")
        fun merge(text: String) = AssistantFollowUp.verifiedMerge(AssistantPatch(), price, text, null)
        for (q in listOf("Ưu tiên chỗ được khen nhiều", "Tìm sân nhiều sao", "Chỗ nào đánh giá cao?")) {
            assertEquals(q, price.copy(sort = "RATING"), merge(q))
        }
        for (q in listOf("Không cần chỗ được khen nhiều", "Đánh giá cao nhưng ưu tiên giá thấp",
            "Tìm sân giá rẻ nhiều sao", "Tìm sân được khen nhiều gần tôi")) {
            assertEquals(q, price, merge(q))
        }
        assertFalse(AssistantSearchHints.asksAvailability("Gợi ý sân trong nhà hôm nay"))
        assertTrue(AssistantSearchHints.asksAvailability("Hôm nay sân nào còn trống?"))
    }
}
