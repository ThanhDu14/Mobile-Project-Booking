package com.example.booking_app.feature.assistant

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.core.catalog.CatalogRepository
import com.example.booking_app.core.catalog.District as SearchDistrict
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.schedule.SlotMath
import com.example.booking_app.core.session.*
import com.example.booking_app.core.testing.FakeClock
import com.example.booking_app.core.testing.MainDispatcherRule
import com.example.booking_app.feature.account.domain.DistrictRepository
import com.example.booking_app.feature.account.domain.model.District
import com.example.booking_app.feature.assistant.data.DomainAssistantReader
import com.example.booking_app.feature.assistant.data.JsonAssistantGuideCatalog
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.booking_management.domain.*
import com.example.booking_app.feature.booking_management.ui.MyBookingsState
import com.example.booking_app.feature.booking_management.ui.MyBookingsViewModel
import com.example.booking_app.feature.search.domain.*
import com.example.booking_app.feature.search.domain.model.HomeVenue
import com.example.booking_app.feature.search.ui.CourtSearchViewModel
import com.example.booking_app.feature.search.ui.FakeSearchHistory
import com.example.booking_app.feature.search.ui.FakeVoiceInput
import io.mockk.coEvery
import io.mockk.mockk
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Drive manual controls independently of DuBai. Only repositories and time are fixtures. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantFallbackParityTest {
    @get:Rule val main = MainDispatcherRule()
    private val clock = FakeClock { Instant.parse("2026-12-19T03:00:00Z").toEpochMilli() }
    private val player = SessionState.SignedIn("player-a", AppRole.PLAYER, true)
    private val session = FakeSessionManager(player)
    private val data = Json.parseToJsonElement(File("../scripts/testdata/assistant/v2-domain.json").readText()).jsonObject
    private val window = requireNotNull(BookingSearchWindow.parse("20261220", "0600", "0700"))
    private fun JsonObject.field(key: String) = getValue(key).jsonPrimitive.content

    private val searches = object : CourtSearchRepository {
        override fun search(criteria: CourtSearchCriteria, origin: com.google.firebase.firestore.GeoPoint?): Flow<CourtSearchPage> {
            val matches = data.getValue("venues").jsonArray.mapNotNull { element ->
                val row = element.jsonObject
                val price = row.field("price").toLong()
                val district = row.field("districtId")
                if (criteria.districtId != null && criteria.districtId != district) return@mapNotNull null
                if (!criteria.acceptsPrice(price) || !matchesVenueName(criteria.keyword, row.field("name"))) return@mapNotNull null
                val requested = criteria.window
                if (requested != null) {
                    if (requested.date != window.date || criteria.requestedCourt !in listOf(null, "Sân 1")) return@mapNotNull null
                    val slots = row.getValue("slots").jsonArray.map { it.jsonPrimitive.content }
                    if (!SlotMath.slots(requested.start, requested.end).all { it.toHhmm() in slots }) return@mapNotNull null
                }
                HomeVenue(row.field("id"), row.field("name"), district, null, price, row.field("rating").toDouble(), 1,
                    window = requested, windowPricePerHour = requested?.let { price }, matchedCourtId = requested?.let { "court-1" })
            }.sortedWith(VenueOrder.byRating)
            return flowOf(CourtSearchPage(matches, complete = true, capped = false))
        }
    }

    private fun bookings(): BookingManagementRepository {
        val orders = data.getValue("orders").jsonArray.map { element ->
            val row = element.jsonObject
            val time = clock.now() - 3_600_000L * row.field("page").toInt()
            BookingDetail(row.field("id"), row.field("owner"), "a", VenueSnapshot("A", "", null), emptyList(),
                time, time + 3_600_000L, RefundPolicy.Status.valueOf(row.field("status")),
                BookingFinance(100000, 0, 100000, 0, 0, 100000, RefundPolicy.PaymentMethod.AT_VENUE, PaymentStatus.UNPAID),
                createdAtMillis = time, updatedAtMillis = time)
        }
        val repo = mockk<BookingManagementRepository>()
        coEvery { repo.getPage(any(), null, 10) } answers {
            val tab = firstArg<BookingTab>()
            BookingPage(orders.filter {
                it.userId == session.currentUid() && when (tab) {
                    BookingTab.UPCOMING -> it.status == RefundPolicy.Status.CONFIRMED
                    else -> it.status.name == tab.name
                }
            }, null)
        }
        coEvery { repo.getRangePage(any(), null) } returns BookingRangePage(orders.map(::BookingRangeRow), null)
        return repo
    }

    @Test fun fourteenFallbackAnswersMatchManualSearchAndBookings() = runTest {
        val orders = bookings()
        val districts = mockk<DistrictRepository>()
        coEvery { districts.activeDistricts() } returns listOf(District("q12", "Quận 12", 1))
        val reader = DomainAssistantReader(searches, orders, mockk(), session, clock, mockk(), districts)
        val catalog = mockk<CatalogRepository>()
        coEvery { catalog.districts() } returns listOf(SearchDistrict("q12", "Quận 12", 1, true))
        coEvery { catalog.amenities() } returns emptyList()
        val guides = JsonAssistantGuideCatalog(File("src/main/assets/assistant/guides.vi.json").readText())
        val rows = Json.parseToJsonElement(File("../scripts/testdata/assistant/v2-fallback.json").readText()).jsonArray
        val checked = mutableSetOf<Pair<String, String>>()
        for (row in rows) {
            val (mode, case, question) = row.jsonArray.map { it.jsonPrimitive.content }
            if (mode == "offline") continue
            val usage = CompletableDeferred<AssistantUsage>()
            when (mode) {
                "unavailable" -> usage.complete(AssistantUsage(serviceAvailable = false))
                "service_limit" -> usage.completeExceptionally(AssistantFailure("SERVICE_BUDGET_LIMIT"))
                else -> error(mode)
            }
            val (chat, api, _) = AssistantViewModelGuideTest().setup(reader = reader, usagePending = usage,
                states = MutableStateFlow(player), catalog = guides)
            runCurrent()
            val before = chat.uiState.value
            if (mode == "unavailable") assertTrue(before.usageKnown && !before.usage.serviceAvailable)
            else assertTrue(before.usageUnavailable)
            assertTrue(chat.send(question))
            runCurrent()
            val answer = chat.uiState.value.messages.last()
            assertFalse(answer.fromUser)
            assertTrue(api.calls.isEmpty() && api.polls.isEmpty())
            val label = "$mode/$case"
            when (case) {
                "help" -> {
                    val manual = requireNotNull(guides.get("HELP"))
                    assertEquals(listOf("OPEN_SEARCH", "OPEN_MY_BOOKINGS"), manual.actionKinds)
                    assertEquals(label, manual.text, answer.text)
                    assertEquals(label, manual.actionKinds, answer.actions.map { it.kind.name })
                }
                "open" -> {
                    val action = answer.actions.single()
                    assertEquals(AssistantActionKind.OPEN_MY_BOOKINGS, action.kind)
                    chat.open(action)
                    runCurrent()
                    assertEquals(action, kotlinx.coroutines.withTimeout(1000) { chat.effects.first() }.action)
                }
                "own" -> {
                    val manual = MyBookingsViewModel(orders)
                    val visible = listOf(BookingTab.UPCOMING, BookingTab.CANCELLED).flatMap { tab ->
                        manual.selectTab(tab)
                        runCurrent()
                        (manual.state.value as MyBookingsState.Content).bookings.map { it.bookingId }
                    }
                    assertEquals(listOf("one", "two"), visible)
                    assertEquals(label, visible, answer.cards.map { it.action?.bookingId })
                    manual.viewModelScope.cancel()
                }
                else -> {
                    val manual = CourtSearchViewModel(SavedStateHandle(), searches, mockk(), catalog, mockk(),
                        session, clock, MemoryAiQueryHistory(), FakeSearchHistory(), FakeVoiceInput())
                    runCurrent()
                    when (case) {
                        "recommend" -> manual.sort(CourtSearchSort.RATING)
                        "district" -> manual.district("q12")
                        "price" -> manual.price(null, 100000)
                        "window" -> {
                            manual.keyword("Cơ sở A")
                            assertTrue(manual.window(window))
                        }
                        else -> error(case)
                    }
                    runCurrent()
                    val venues = manual.state.value.venues
                    // The manual slider has 1,000 VND steps. Exclude the exact boundary by inspection.
                    val selected = when (case) {
                        "recommend" -> venues.take(1)
                        "price" -> venues.filter { it.minPricePerHour!! < 100000 }
                        else -> venues
                    }
                    val expected = when (case) {
                        "recommend" -> listOf("b")
                        "district" -> listOf("b", "a")
                        else -> listOf("a")
                    }
                    assertEquals(label, expected, selected.map { it.id })
                    assertEquals(label, selected.map { it.id }, answer.cards.map { it.action?.venueId })
                    if (case == "window") {
                        val action = requireNotNull(answer.cards.single().action)
                        assertEquals(AssistantActionKind.OPEN_BOOKING_GRID, action.kind)
                        assertEquals("Sân 1", action.matchedCourtName)
                        assertEquals("court-1", action.courtId)
                        assertEquals(window, BookingSearchWindow.parse(action.date, action.startTime, action.endTime))
                    }
                    manual.viewModelScope.cancel()
                }
            }
            assertTrue(checked.add(mode to case))
            chat.viewModelScope.cancel()
        }
        assertEquals(14, checked.size)
    }
}
