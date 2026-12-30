package com.example.booking_app.feature.assistant

import android.content.Intent
import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.*
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.R
import com.example.booking_app.core.catalog.CatalogRepository
import com.example.booking_app.core.location.LocationProvider
import com.example.booking_app.core.schedule.BookingWindow
import com.example.booking_app.core.session.*
import com.example.booking_app.core.util.SystemAppClock
import com.example.booking_app.feature.account.domain.DistrictRepository
import com.example.booking_app.feature.assistant.data.DomainAssistantReader
import com.example.booking_app.feature.assistant.data.JsonAssistantGuideCatalog
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.assistant.ui.AssistantFragment
import com.example.booking_app.feature.assistant.ui.AssistantViewModel
import com.example.booking_app.feature.booking.BookingSlotGridFragmentTest.GridData
import com.example.booking_app.feature.booking.BookingSlotGridFragmentTest.Player
import com.example.booking_app.feature.booking.BookingTestActivity
import com.example.booking_app.feature.booking.data.time.ServerTimeOffsetProvider
import com.example.booking_app.feature.booking.domain.model.SlotStatus
import com.example.booking_app.feature.booking.domain.model.TimeSlot
import com.example.booking_app.feature.booking.domain.repository.RecurringBookingRepository
import com.example.booking_app.feature.booking.domain.usecase.*
import com.example.booking_app.feature.booking.ui.*
import com.example.booking_app.feature.booking_management.domain.BookingManagementRepository
import com.example.booking_app.feature.courtdetail.domain.VenueDetailRepository
import com.example.booking_app.feature.courtdetail.domain.model.VenueAvailability
import com.example.booking_app.feature.courtdetail.domain.model.VenueCatalog
import com.example.booking_app.feature.search.domain.*
import com.example.booking_app.feature.search.domain.model.HomeVenue
import com.example.booking_app.feature.search.ui.CourtSearchFragment
import com.example.booking_app.feature.search.ui.CourtSearchViewModel
import com.google.firebase.firestore.GeoPoint
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@HiltAndroidTest
class AssistantBookingFlowTest {
    @get:Rule val hilt = HiltAndroidRule(this)
    @Inject lateinit var clock: ServerTimeOffsetProvider
    @Inject lateinit var orders: BookingManagementRepository
    @Inject lateinit var recurring: RecurringBookingRepository
    @Inject lateinit var districts: DistrictRepository
    @Inject lateinit var ai: CourtAiApi
    @Inject lateinit var history: AiQueryHistory
    @Inject lateinit var recent: SearchHistoryRepository
    @Inject lateinit var location: LocationProvider
    @Inject lateinit var voice: VoiceInput

    private val day = LocalDate.now(BookingWindow.ZONE).plusDays(1)
    private val date = day.format(DateTimeFormatter.BASIC_ISO_DATE)
    private val player = Player(false)
    private lateinit var data: GridData
    private lateinit var grid: BookingSlotGridViewModel
    private val searches = object : CourtSearchRepository {
        override fun search(criteria: CourtSearchCriteria, origin: GeoPoint?) = flowOf(
            CourtSearchPage(listOf(HomeVenue("demo", "CLB Demo", "Tân Bình", null, 90000L, 4.0, 3,
                window = criteria.window, matchedCourtId = "A", windowPricePerHour = 90000L, windowTotal = 90000L)),
                complete = true, capped = false)
        )
    }
    private val catalog = object : CatalogRepository {
        override val districtsFlow = MutableStateFlow(emptyList<com.example.booking_app.core.catalog.District>())
        override val amenitiesFlow = MutableStateFlow(emptyList<com.example.booking_app.core.catalog.Amenity>())
        override suspend fun districts() = emptyList<Nothing>()
        override suspend fun amenities() = emptyList<Nothing>()
        override suspend fun isActiveDistrict(id: String) = false
        override suspend fun isActiveAmenity(id: String) = false
    }

    private fun chat(host: BookingTestActivity) {
        val api = object : AssistantApi {
            override suspend fun usage(requestId: String?) = AssistantUsage(serviceAvailable = true)
            override suspend fun parse(request: AssistantRequest) = AssistantReply(
                request.requestId, request.conversationId, request.contextRevision, "OK", AssistantIntent.PREPARE_BOOKING,
                AssistantPatch(venueQuery = "CLB Demo", courtLabel = "Sân A", date = day.toString(),
                    startTime = "1700", endTime = "1800")
            )
        }
        val messages = object : AssistantHistory {
            override suspend fun load(uid: String) = emptyList<AssistantMessage>()
            override suspend fun append(correlation: AssistantCorrelation, message: AssistantMessage) = true
            override suspend fun clear(uid: String) = Unit
        }
        val venues = object : VenueDetailRepository {
            override fun observeVenue(venueId: String, catalog: VenueCatalog?) = error("Unexpected observation")
            override suspend fun loadCourts(venueId: String) = error("Unexpected courts")
            override suspend fun loadPriceRules(venueId: String) = error("Unexpected pricing")
            override suspend fun fetchStatusFromServer(venueId: String) = VenueAvailability.ACTIVE
        }
        val modes = object : AppModeController {
            override val mode = MutableStateFlow(AppMode.PLAYER)
            override fun modeFor(state: SessionState) = mode.value
            override suspend fun switchTo(target: AppMode) = Result.success(target)
        }
        val reader = DomainAssistantReader(searches, orders, venues, player, SystemAppClock(), recurring, districts)
        val guides = JsonAssistantGuideCatalog(host.assets.open("assistant/guides.vi.json").bufferedReader().use { it.readText() })
        ViewModelProvider(host, viewModelFactory {
            initializer { AssistantViewModel(api, messages, reader, AssistantGuideProvider { guides },
                player, modes, AssistantHistoryOperationCoordinator()) }
        })[AssistantViewModel::class.java]
        AssistantFragment().showNow(host.supportFragmentManager, AssistantFragment.TAG)
    }

    private fun flow(partial: Boolean = false, existing: Boolean = false, legacy: Boolean = false, viaDetail: Boolean = false,
                     verify: (ActivityScenario<BookingTestActivity>) -> Unit) {
        hilt.inject()
        data = GridData(date, clock)
        if (partial) data.busy = listOf(TimeSlot("A_${date}_1730", "A", date, "1730", "1800", 60000, SlotStatus.BOOKED))
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val intent = Intent(instrumentation.targetContext, BookingTestActivity::class.java).putExtra("assistantGraph", true)
        try {
            ActivityScenario.launch<BookingTestActivity>(intent).use { scenario ->
                scenario.onActivity { activity ->
                    BookingSlotGridFragment.clearViewCache()
                    val host = NavHostFragment()
                    activity.supportFragmentManager.beginTransaction().replace(R.id.nav_host_fragment, host)
                        .setPrimaryNavigationFragment(host).commitNow()
                    host.childFragmentManager.registerFragmentLifecycleCallbacks(object : FragmentManager.FragmentLifecycleCallbacks() {
                        override fun onFragmentCreated(fm: FragmentManager, f: Fragment, state: Bundle?) {
                            if (f is CourtSearchFragment) {
                                // Browse 020 as guest so no remote history or AI usage is requested.
                                ViewModelProvider(f, viewModelFactory {
                                    initializer { CourtSearchViewModel(SavedStateHandle(), searches, ai, catalog, location,
                                        Player(true), SystemAppClock(), history, recent, voice) }
                                })[CourtSearchViewModel::class.java]
                            }
                            if (f is BookingSlotGridFragment) {
                                val args = f.requireArguments()
                                grid = ViewModelProvider(f, viewModelFactory {
                                    initializer {
                                        val prices = CalculateTotalPriceUseCase()
                                        BookingSlotGridViewModel(SavedStateHandle(args.keySet().associateWith { args.get(it) }),
                                            player, data, ValidateSlotSelectionUseCase(prices), prices, GenerateDailySlotsUseCase(),
                                            HoldSlotsTransactionUseCase(data), ReleaseHoldUseCase(data), clock, Dispatchers.Main.immediate)
                                    }
                                })[BookingSlotGridViewModel::class.java]
                                if (existing) {
                                    f.lifecycleScope.launch {
                                        val ready = grid.uiState.first { !it.isLoading && it.matrixRows.isNotEmpty() }
                                        grid.onSlotClicked(ready.matrixRows.first().slots[1])
                                    }
                                }
                            }
                        }
                    }, false)
                    val nav = host.navController
                    val graph = nav.navInflater.inflate(R.navigation.nav_player)
                    graph.setStartDestination(R.id.courtSearchFragment)
                    if (viaDetail) {
                        // Exercise the real 030 graph/action without fetching a remote venue.
                        val detail = graph.findNode(R.id.nav_court_detail) as androidx.navigation.NavGraph
                        (detail.findNode(R.id.courtDetailFragment) as androidx.navigation.fragment.FragmentNavigator.Destination)
                            .setClassName(Fragment::class.java.name)
                    }
                    nav.graph = graph
                }
                onView(withId(R.id.results)).check(matches(isDisplayed()))
                if (legacy) scenario.onActivity {
                    val host = it.supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
                    val args = bundleOf("venueId" to "demo", "date" to date, "startTime" to "1700", "endTime" to "1800")
                    if (viaDetail) {
                        host.navController.navigate(R.id.action_search_to_courtDetail, args)
                        host.childFragmentManager.executePendingTransactions()
                        host.navController.navigate(R.id.action_courtDetail_to_bookingSlotGrid, args)
                    } else host.navController.navigate(R.id.bookingSlotGridFragment, args)
                } else {
                    scenario.onActivity { chat(it) }
                    onView(withId(R.id.input)).inRoot(isDialog()).perform(replaceText("CLB Demo sân A ngày mai từ 17h đến 18h"), closeSoftKeyboard())
                    onView(withId(R.id.send)).perform(click())
                    onView(withText(R.string.assistant_booking_grid)).perform(click())
                }
                verify(scenario)
                assertEquals(0, data.holdCalls)
                assertNull(data.released)
            }
        } finally {
            instrumentation.runOnMainSync { BookingSlotGridFragment.clearViewCache() }
        }
    }

    @Test fun revisedPriceRequiresConsentAndBackReturnsToSearch() = flow { scenario ->
        onView(withText(containsString("Giá đã thay đổi"))).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withText(R.string.assistant_grid_select)).perform(click())
        onView(withId(R.id.btnProceed)).check(matches(isEnabled()))
        assertEquals(setOf("A_${date}_1700", "A_${date}_1730"), grid.uiState.value.selectedSlotIds)
        assertEquals(120000L, grid.uiState.value.totalPrice)
        scenario.recreate()
        onView(withText(R.string.assistant_grid_select)).check(doesNotExist())
        onView(withId(R.id.btnProceed)).check(matches(isEnabled()))
        pressBack()
        onView(withId(R.id.results)).check(matches(isDisplayed()))
    }

    @Test fun consentReplacesOriginalCourtWithoutHolding() = flow(existing = true) {
        onView(withText(R.string.assistant_grid_replace)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withText(R.string.assistant_grid_select)).perform(click())
        assertEquals(setOf("A_${date}_1700", "A_${date}_1730"), grid.uiState.value.selectedSlotIds)
        assertNull(grid.currentProposal())
    }

    @Test fun reopeningCardFromGridPreservesManualSelectionOnBack() = flow { scenario ->
        onView(withText(R.string.assistant_grid_select)).inRoot(isDialog()).perform(click())
        val original = grid
        val selected = original.uiState.value.selectedSlotIds
        assertEquals(2, selected.size)
        scenario.onActivity { chat(it) }
        onView(withText(R.string.assistant_booking_grid)).inRoot(isDialog()).perform(click())
        onView(withText(R.string.assistant_grid_keep)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withId(android.R.id.button1)).perform(click())
        onView(withText(R.string.assistant_grid_select)).inRoot(isDialog()).check(matches(isDisplayed()))
        assertNotSame(original, grid)
        onView(withText(android.R.string.cancel)).perform(click())
        pressBack()
        onView(withId(R.id.btnProceed)).check(matches(isEnabled()))
        assertEquals(selected, original.uiState.value.selectedSlotIds)
    }

    @Test fun rejectTakeoverKeepsOriginalCourt() = flow(existing = true) {
        onView(withText(R.string.assistant_grid_replace)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withText(android.R.string.cancel)).perform(click())
        assertEquals(setOf("B_${date}_1700"), grid.uiState.value.selectedSlotIds)
        assertNull(grid.currentProposal())
    }

    @Test fun oneLostSlotBlocksWholeProposal() = flow(partial = true) { checkEmpty() }
    @Test fun legacyDetailRouteDoesNotSelectOrHold() = flow(legacy = true, viaDetail = true) { checkEmpty() }
    @Test fun legacyWindowOnlyScrolls() = flow(legacy = true) { checkEmpty() }

    private fun checkEmpty() {
        onView(withId(R.id.btnProceed)).check(matches(not(isEnabled())))
        assertEquals(day, grid.uiState.value.selectedDate)
        assertTrue(grid.uiState.value.selectedSlots.isEmpty())
        assertNull(grid.currentProposal())
    }
}
