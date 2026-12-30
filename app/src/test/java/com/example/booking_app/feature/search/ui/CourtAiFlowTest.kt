package com.example.booking_app.feature.search.ui

import androidx.lifecycle.SavedStateHandle
import com.example.booking_app.core.catalog.CatalogRepository
import com.example.booking_app.core.catalog.District
import com.example.booking_app.core.location.LocationProvider
import com.example.booking_app.core.network.AppError
import com.example.booking_app.core.network.FunctionHttpException
import com.example.booking_app.core.session.*
import com.example.booking_app.core.testing.FakeClock
import com.example.booking_app.core.testing.MainDispatcherRule
import com.example.booking_app.feature.search.domain.*
import com.example.booking_app.feature.search.domain.model.HomeVenue
import com.example.booking_app.feature.search.data.aiSearchDeadline
import com.example.booking_app.feature.search.data.safeIntent
import io.mockk.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class CourtAiFlowTest {
    @get:Rule val main = MainDispatcherRule()
    private val api = mockk<CourtAiApi>()
    private val history = FakeSearchHistory()
    private val saved = SavedStateHandle()
    private var millis = Instant.parse("2026-10-05T03:00:00Z").toEpochMilli()
    private val usage = AiSearchUsage(1, 2, 10)
    private val session = FakeSessionManager(SessionState.SignedIn("p", AppRole.PLAYER, true))
    private val tomorrow = LocalDate.of(2026, 10, 6)
    private val seen = mutableListOf<CourtSearchCriteria>()
    private var venues = emptyList<HomeVenue>()

    private fun model(): CourtSearchViewModel {
        val catalog = mockk<CatalogRepository>()
        coEvery { catalog.districts() } returns listOf(District("q10", "Quận 10", 1, true))
        coEvery { catalog.amenities() } returns emptyList()
        val repo = object : CourtSearchRepository {
            override fun search(criteria: CourtSearchCriteria, origin: com.google.firebase.firestore.GeoPoint?) =
                flowOf(CourtSearchPage(venues, true, false)).also { seen += criteria }
        }
        coEvery { api.usage() } returns usage
        return CourtSearchViewModel(saved, repo, api, catalog, mockk<LocationProvider>(), session,
            FakeClock { millis }, history, FakeVoiceInput())
    }

    @Test fun contactMaskMatchesServer() {
        val cases = Json.parseToJsonElement(File("../scripts/testdata/ai/pii-vectors.json").readText()).jsonArray
        assertTrue(cases.size >= 24)
        cases.forEach {
            val input = it.jsonObject.getValue("input").jsonPrimitive.content
            assertEquals(input, it.jsonObject.getValue("masked").jsonPrimitive.content, AiQueryHistory.mask(input))
        }
    }

    @Test fun maskedSingleFlightRestoresDraftAndReplacesFilters() = runTest {
        val pending = CompletableDeferred<AiParseResponse>()
        coEvery { api.parse(any()) } coAnswers { pending.await() }
        val vm = model()
        runCurrent()
        coVerify(exactly = 1) { api.usage() }
        for (q in listOf("", "   ", "😀".repeat(201), " " + "a".repeat(200))) { vm.input(q); vm.submitAi() }
        coVerify(exactly = 0) { api.parse(any()) }
        vm.price(null, 80000)
        runCurrent()
        vm.input("mai 0912 345 678")
        repeat(5) { vm.submitAi() }
        runCurrent()
        assertTrue(vm.state.value.aiBusy)
        coVerify(exactly = 1) { api.parse("mai [phone]") }
        pending.complete(AiParseResponse(AiCourtParse("search", filter = AiCourtFilter(
            keyword = "PAM", districtId = "q10", date = "20261006", start = "1800", end = "2000",
        )), usage))
        runCurrent()
        val state = vm.state.value
        assertFalse(state.aiBusy)
        assertNull(state.criteria.priceMax)
        assertEquals("PAM", state.criteria.keyword)
        assertEquals("q10", state.criteria.districtId)
        assertEquals(tomorrow, state.criteria.window?.date)
        assertEquals(CourtSearchSort.RATING, state.criteria.sort)
        assertEquals(state.criteria, seen.last())
        assertEquals(state.criteria, history.recorded.last().first)
        assertNull(state.notice)
        assertEquals(state.aiInput, model().state.value.aiInput)
    }

    @Test fun oneClarificationWithoutSecondCall() = runTest {
        val vm = model()
        runCurrent()
        val result = AiCourtParse("unclear", filter = AiCourtFilter(districtId = "q10"))
        coEvery { api.parse(any()) } returns AiParseResponse(result, usage)
        vm.input("tìm sân Quận 10")
        vm.submitAi()
        runCurrent()
        assertEquals(result, vm.state.value.clarification)
        assertEquals(listOf(5, 6, 10), vm.clarificationDates(result).map { it.dayOfMonth })
        vm.clarify(tomorrow)
        vm.clarify(tomorrow.plusDays(1))
        runCurrent()
        assertEquals("1800", vm.state.value.criteria.window?.start?.toHhmm())
        assertEquals(tomorrow, vm.state.value.criteria.window?.date)
        assertNull(vm.state.value.clarification)
        coVerify(exactly = 1) { api.parse(any()) }
        vm.input("tìm sân khác q10")
        vm.submitAi()
        runCurrent()
        vm.useManualClarification()
        assertEquals(CourtSearchEffect.ManualFilters, vm.effects.first())
        assertEquals("q10", vm.state.value.criteria.districtId)
        assertNull(vm.state.value.clarification)
        millis = Instant.parse("2026-10-05T14:31:00Z").toEpochMilli()
        assertEquals(listOf(6, 10), vm.clarificationDates(result).map { it.dayOfMonth })
    }

    @Test fun fullPeriodOffersBookableTimeOnRequestedDayWithoutAnotherCall() = runTest {
        val vm = model()
        runCurrent()
        for ((start, end, suggestedEnd) in listOf(
            Triple("0500", "1100", "0900"), Triple("1300", "1800", "1700"), Triple("0700", "1230", "1100"),
        )) {
            val filter = AiCourtFilter(districtId = "q10", date = "20261006", start = start, end = end)
            coEvery { api.parse(any()) } returns AiParseResponse(AiCourtParse("search", filter = filter), usage)
            vm.input("Q10 ngày mai $start–$end")
            vm.submitAi()
            runCurrent()
            val effect = vm.effects.first() as CourtSearchEffect.ChooseWindow
            val suggestion = requireNotNull(effect.suggestion)
            assertEquals(tomorrow, effect.date)
            assertEquals(tomorrow, suggestion.date)
            assertEquals(start, suggestion.start.toHhmm())
            assertEquals(suggestedEnd, suggestion.end.toHhmm())
            assertNull(vm.state.value.criteria.window)
            assertEquals(SearchNotice.INVALID_WINDOW, vm.state.value.notice)
            assertTrue(vm.window(suggestion))
            runCurrent()
            assertEquals("q10", vm.state.value.criteria.districtId)
            assertEquals(suggestion, history.recorded.last().first.window)
        }
        assertEquals(3, history.recorded.size)
        coVerify(exactly = 3) { api.parse(any()) }
    }

    @Test fun dateAndPeriodChoicesRespectBookingWindow() = runTest {
        val vm = model()
        runCurrent()
        val day = AiCourtParse("unclear", filter = AiCourtFilter(date = "20261006"))
        assertEquals(listOf("MORNING","AFTERNOON","EVENING"), vm.availablePeriods(day))
        for (period in vm.availablePeriods(day)) {
            coEvery { api.parse(any()) } returns AiParseResponse(day, usage)
            vm.input(period)
            vm.submitAi()
            runCurrent()
            vm.clarify(tomorrow, period)
            assertTrue(vm.state.value.criteria.window != null)
        }
        val weekend = day.copy(filter = AiCourtFilter(dateChoices = listOf("20261010","20261011"), partOfDay = "MORNING"))
        assertEquals(listOf(10, 11), vm.clarificationDates(weekend).map { it.dayOfMonth })
    }

    @Test fun policyOffTopicAndLock() = runTest {
        val vm = model()
        runCurrent()
        for (topic in listOf("CANCELLATION", "DEPOSIT", "VOUCHER", "PAYMENT", null)) {
            coEvery { api.parse(any()) } returns AiParseResponse(AiCourtParse("faq", topic), usage)
            vm.input("chính sách " + topic)
            vm.submitAi()
            runCurrent()
            assertEquals(CourtSearchEffect.Policy(topic), vm.effects.first())
        }
        coEvery { api.parse(any()) } returns AiParseResponse(AiCourtParse("off_topic"),
            usage.copy(lockedUntil = Instant.ofEpochMilli(millis + 300000).toString()))
        vm.input("kể chuyện")
        vm.submitAi()
        runCurrent()
        assertEquals(SearchNotice.OFF_TOPIC, vm.state.value.notice)
        assertEquals(300L, vm.lockSeconds(vm.state.value.usage))
        millis += 1000
        assertEquals(299L, vm.lockSeconds(vm.state.value.usage))
        vm.submitAi()
        coVerify(exactly = 1) { api.parse("kể chuyện") }
        millis += 299000
        assertEquals(0L, vm.lockSeconds(vm.state.value.usage))
    }

    @Test fun manualFallbackPreservesQueryAndCriteria() = runTest {
        val vm = model()
        runCurrent()
        vm.price(null, 100000)
        val criteria = vm.state.value.criteria
        for (error in listOf(AppError.Network, AppError.Timeout, AppError.Unknown(FunctionHttpException(502, null)),
            AppError.Unknown(FunctionHttpException(504, null)))) {
            coEvery { api.parse(any()) } throws error
            vm.input("mai q10")
            vm.submitAi()
            runCurrent()
            assertEquals(SearchNotice.AI_ERROR, vm.state.value.notice)
            assertEquals("mai q10", vm.state.value.aiInput)
            assertEquals(criteria, vm.state.value.criteria)
        }
        coEvery { api.parse(any()) } throws AppError.Locked
        vm.submitAi()
        runCurrent()
        assertNull(vm.state.value.notice)
    }

    @Test fun midnightRefreshQuotaAndGuest() = runTest {
        millis = Instant.parse("2026-10-05T16:59:59Z").toEpochMilli()
        val vm = model()
        runCurrent()
        assertEquals(8, vm.state.value.usage?.remaining)
        assertEquals(5, vm.today().dayOfMonth)
        coEvery { api.usage() } throws AppError.Network
        coEvery { api.parse(any()) } throws AppError.Unknown(FunctionHttpException(409,
            """{"error":{"code":"QUOTA_EXCEEDED"}}"""))
        vm.input("q10")
        vm.submitAi()
        runCurrent()
        assertEquals(0, vm.state.value.usage?.remaining)
        vm.submitAi()
        millis += 1000
        assertEquals(6, vm.today().dayOfMonth)
        coEvery { api.usage() } returns AiSearchUsage(0, 0, 10)
        vm.refreshUsage()
        runCurrent()
        assertEquals(10, vm.state.value.usage?.remaining)
        session.signOut()
        runCurrent()
        vm.input("guest")
        vm.submitAi()
        runCurrent()
        assertTrue(vm.state.value.guest)
        assertEquals("", vm.state.value.aiInput)
        coVerify(exactly = 1) { api.parse(any()) }
    }

    @Test fun deadlineAndUnknownIntent() = runTest {
        val failed = runCatching { aiSearchDeadline { delay(11000); true } }
        assertEquals(AppError.Timeout, failed.exceptionOrNull())
        assertEquals(10000L, testScheduler.currentTime)
        assertEquals("unclear", AiParseResponse(AiCourtParse("bad"), usage).safeIntent().result.intent)
    }

    @Test fun dropInMapsTimePriceAndDiscardedFields() = runTest {
        val vm = model()
        runCurrent()
        val uri = mockk<android.net.Uri>()
        val builder = mockk<android.net.Uri.Builder>()
        mockkStatic(android.net.Uri::class)
        try {
            every { android.net.Uri.parse("smashnow://dropin/list") } returns uri
            every { uri.buildUpon() } returns builder
            every { builder.appendQueryParameter(any(), any()) } returns builder
            every { builder.build() } returns uri
            val filter = AiCourtFilter(type = "DROP_IN", districtId = "q10", start = "2230",
                priceMax = 85000, priceMin = 5000, keyword = "PAM", level = "BEGINNER")
            coEvery { api.parse(any()) } returns AiParseResponse(
                AiCourtParse("search", filter = filter, dropped = listOf("DROP_IN_UNSUPPORTED")), usage)
            vm.input("vãng lai q10")
            vm.submitAi()
            runCurrent()
            assertEquals(SearchNotice.DROPPED_FILTERS, vm.state.value.notice)
            assertSame(uri, (vm.effects.first() as CourtSearchEffect.DropIn).link)
            verify(exactly = 4) { builder.appendQueryParameter(any(), any()) }
            verify {
                builder.appendQueryParameter("timeSlot", "EVENING")
                builder.appendQueryParameter("districtIds", "q10")
                builder.appendQueryParameter("maxPrice", "85000")
                builder.appendQueryParameter("level", "BEGINNER")
            }
        } finally {
            unmockkStatic(android.net.Uri::class)
        }
    }

    @Test fun lateResponseDoesNotApplyToEditedQuestion() = runTest {
        val vm = model()
        runCurrent()
        val pending = CompletableDeferred<AiParseResponse>()
        coEvery { api.parse(any()) } coAnswers { pending.await() }
        vm.input("q10")
        vm.submitAi()
        runCurrent()
        vm.input("q3")
        pending.complete(AiParseResponse(AiCourtParse("search", filter = AiCourtFilter(districtId = "q10")), usage))
        runCurrent()
        assertEquals("q3", vm.state.value.aiInput)
        assertNull(vm.state.value.criteria.districtId)
        assertFalse(vm.state.value.aiBusy)
    }

    @Test fun oneBoxUsesTheNameFirstAndReadsTheSentenceOnlyWhenNoVenueMatches() = runTest {
        val vm = model()
        runCurrent()
        coEvery { api.parse(any()) } returns AiParseResponse(
            AiCourtParse("search", filter = AiCourtFilter(districtId = "q10", priceMax = 100000)), usage)
        venues = listOf(HomeVenue("a", "PAM", null, null, 100_000, 0.0, 0))
        vm.keyword("PAM")
        vm.submitKeyword()
        runCurrent()
        coVerify(exactly = 0) { api.parse(any()) }
        assertEquals("PAM", history.recorded.single().first.keyword)

        venues = emptyList()
        vm.keyword("quận 10 dưới 100k, 0912 345 678")
        repeat(3) { vm.submitKeyword() }
        runCurrent()
        coVerify(exactly = 1) { api.parse("quận 10 dưới 100k, [phone]") }
        val criteria = vm.state.value.criteria
        assertEquals("", criteria.keyword)
        assertEquals("q10", criteria.districtId)
        assertEquals(100000L, criteria.priceMax)
        // Lịch sử chỉ có bộ lọc đã hiểu, không có nguyên câu.
        assertEquals(listOf("PAM", ""), history.recorded.map { it.first.keyword })
    }

    @Test fun oneBoxAsksGuestsToSignInAndStopsWhenOutOfQuota() = runTest {
        val vm = model()
        runCurrent()
        session.signOut()
        runCurrent()
        vm.keyword("quận 10 tối mai")
        vm.submitKeyword()
        runCurrent()
        assertTrue(vm.state.value.loginPrompt)
        vm.keyword("quận 10")
        assertFalse(vm.state.value.loginPrompt)

        coEvery { api.usage() } returns AiSearchUsage(10, 10, 10)
        session.sessionState.value = SessionState.SignedIn("p", AppRole.PLAYER, true)
        runCurrent()
        vm.submitKeyword()
        runCurrent()
        assertEquals(SearchNotice.QUOTA, vm.state.value.notice)
        assertEquals("quận 10", vm.state.value.criteria.keyword)
        coVerify(exactly = 0) { api.parse(any()) }
    }

    @Test fun editingTheBoxDropsTheAnswerToTheOldSentence() = runTest {
        val vm = model()
        runCurrent()
        val pending = CompletableDeferred<AiParseResponse>()
        coEvery { api.parse(any()) } coAnswers { pending.await() }
        vm.keyword("quận 10")
        vm.submitKeyword()
        runCurrent()
        assertTrue(vm.state.value.aiBusy)
        vm.keyword("PAM")
        pending.complete(AiParseResponse(AiCourtParse("search", filter = AiCourtFilter(districtId = "q10")), usage))
        runCurrent()
        assertEquals("PAM", vm.state.value.criteria.keyword)
        assertNull(vm.state.value.criteria.districtId)
        assertFalse(vm.state.value.aiBusy)
    }

    @Test fun draftIsScopedToSignedInUser() = runTest {
        val vm = model()
        runCurrent()
        vm.input("private draft")
        session.sessionState.value = SessionState.SignedIn("other", AppRole.PLAYER, true)
        runCurrent()
        assertEquals("", vm.state.value.aiInput)
        assertEquals("", model().state.value.aiInput)
    }
}
