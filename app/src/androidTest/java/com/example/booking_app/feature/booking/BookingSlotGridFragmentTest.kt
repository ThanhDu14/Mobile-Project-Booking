package com.example.booking_app.feature.booking

import android.os.Bundle
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.R
import com.example.booking_app.core.network.AppError
import com.example.booking_app.core.schedule.BookingWindow
import com.example.booking_app.core.session.*
import com.example.booking_app.feature.booking.data.time.ServerTimeOffsetProvider
import com.example.booking_app.feature.booking.domain.model.*
import com.example.booking_app.feature.booking.domain.repository.BookingRepository
import com.example.booking_app.feature.booking.domain.usecase.*
import com.example.booking_app.feature.booking.ui.*
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.hamcrest.Matchers.*
import org.junit.Rule
import org.junit.Test

@HiltAndroidTest
class BookingSlotGridFragmentTest {
    @get:Rule val hilt = HiltAndroidRule(this)
    @Inject lateinit var clock: ServerTimeOffsetProvider
    private val data by lazy { GridData(tomorrow, clock) }
    private val tomorrow = LocalDate.now(BookingWindow.ZONE).plusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE)

    private var routedVenue: String? = null

    private fun grid(guest: Boolean = false, test: (ActivityScenario<BookingTestActivity>) -> Unit) {
        hilt.inject()
        val player = Player(guest)
        val args = bundleOf("venueId" to "demo", "date" to tomorrow, "startTime" to "1700", "endTime" to "1800")
        val factory = viewModelFactory {
            initializer {
                val prices = CalculateTotalPriceUseCase()
                BookingSlotGridViewModel(
                    SavedStateHandle(args.keySet().associateWith { args.getString(it) }), player, data,
                    ValidateSlotSelectionUseCase(prices), prices, GenerateDailySlotsUseCase(),
                    HoldSlotsTransactionUseCase(data), ReleaseHoldUseCase(data), clock, Dispatchers.Main.immediate
                )
            }
        }
        try {
            ActivityScenario.launch(BookingTestActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    BookingSlotGridFragment.clearViewCache()
                    val host = NavHostFragment()
                    activity.supportFragmentManager.beginTransaction()
                        .replace(android.R.id.content, host).setPrimaryNavigationFragment(host).commitNow()
                    host.childFragmentManager.registerFragmentLifecycleCallbacks(
                        object : FragmentManager.FragmentLifecycleCallbacks() {
                            override fun onFragmentCreated(fm: FragmentManager, f: Fragment, state: Bundle?) {
                                when (f) {
                                    is BookingSlotGridFragment -> ViewModelProvider(f, factory)[BookingSlotGridViewModel::class.java]
                                    is BookingConfirmFragment -> {
                                        f.sessionManager = player
                                        f.releaseHoldUseCase = ReleaseHoldUseCase(data)
                                    }
                                }
                            }
                        }, false
                    )
                    val nav = host.navController
                    val graph = nav.navInflater.inflate(R.navigation.nav_player)
                    graph.setStartDestination(R.id.bookingSlotGridFragment)
                    // Isolate 040 from the network-backed 041 screen, retaining real action/default args.
                    val target = graph.findNode(R.id.bookingRecurringConfigFragment)
                        as androidx.navigation.fragment.FragmentNavigator.Destination
                    target.setClassName(Fragment::class.java.name)
                    nav.addOnDestinationChangedListener { _, dest, route ->
                        if (dest.id == target.id) routedVenue = route?.getString("venueId")
                    }
                    if (guest) {
                        val auth = nav.navInflater.inflate(R.navigation.nav_auth)
                        val login = auth.findNode(R.id.loginFragment)
                            as androidx.navigation.fragment.FragmentNavigator.Destination
                        login.setClassName(Fragment::class.java.name)
                        graph.addDestination(auth)
                    }
                    nav.setGraph(graph, args)
                }
                test(scenario)
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync { BookingSlotGridFragment.clearViewCache() }
        }
    }

    private fun cell(start: String, court: String = "Sân A") =
        onView(withContentDescription(startsWith("$court, $start đến ")))

    private fun selectHour() {
        onView(withId(R.id.rvDateSelector)).check(matches(isDisplayed()))
        onView(withId(R.id.rvSlotMatrixRows)).check(matches(isDisplayed()))
        onView(withId(R.id.layoutCourtHeaders)).check(matches(hasChildCount(3)))
        cell("17:00", "Sân C").check(matches(isDisplayed()))
        cell("17:00").perform(click())
        onView(withId(R.id.tvTotalPrice)).check(matches(withText(anyOf(equalTo("60.000 đ"), equalTo("60,000 đ")))))
        onView(withId(R.id.btnProceed)).check(matches(not(isEnabled())))
        cell("17:30").perform(click())
        onView(withId(R.id.tvSelectedSummary)).check(matches(withText(containsString("17:00 – 18:00"))))
        onView(withId(R.id.tvTotalPrice)).check(matches(withText(anyOf(equalTo("120.000 đ"), equalTo("120,000 đ")))))
        onView(withId(R.id.btnProceed)).check(matches(isEnabled())).perform(click())
    }

    @Test fun guestCanCancelLoginWithoutLosingSelectionOrHolding() = grid(guest = true) { scenario ->
        selectHour()
        onView(withId(com.google.android.material.R.id.snackbar_action)).perform(activate)
        scenario.onActivity { activity ->
            val host = activity.supportFragmentManager.primaryNavigationFragment as NavHostFragment
            check(host.navController.currentDestination?.id == R.id.loginFragment)
            check(host.navController.popBackStack())
        }
        onView(withId(R.id.tvSelectedSummary)).check(matches(withText(containsString("17:00 – 18:00"))))
        onView(withId(R.id.btnProceed)).check(matches(isEnabled()))
        check(data.requests.isEmpty())
    }

    @Test fun recurringEntryUsesSelectedVenueInsteadOfDefault() = grid {
        onView(withId(R.id.btnRecurringBooking)).perform(click())
        check(routedVenue == "demo" && data.requests.isEmpty())
    }

    @Test fun twoAdjacentSlotsShowTotalThenLoadingAndConfirmation() = grid { scenario ->
        selectHour()
        onView(withId(R.id.progressProceed)).check(matches(isDisplayed()))
        onView(withId(R.id.btnProceed)).check(matches(not(isEnabled())))
        check(data.requests.size == 1)
        data.finish.complete(Unit)
        onView(withId(R.id.tvConfirmVenueName)).check(matches(withText("CLB Demo")))
        onView(withId(R.id.tvBottomTotalPrice)).check(matches(withText("120.000 đ")))
        onView(withId(R.id.tvCountdownDigits)).check(matches(withText(anyOf(equalTo("05:00"), startsWith("04:5")))))
        val before = clock.getOffsetMillis()
        try {
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            clock.setOffsetMillis(before + 120000L)
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            onView(withId(R.id.tvCountdownDigits)).check(matches(withText(anyOf(equalTo("03:00"), startsWith("02:5")))))
        } finally {
            clock.setOffsetMillis(before)
        }
        pressBack()
        onView(withId(R.id.rvSlotMatrixRows)).check(matches(isDisplayed()))
        check(data.released == data.requests.single())
    }

    @Test fun timeoutKeepsSelectionAndRetriesWithSameId() = grid {
        data.failOnce = true
        data.finish.complete(Unit)
        selectHour()
        onView(withId(com.google.android.material.R.id.snackbar_action)).check(matches(withText(R.string.booking_retry))).perform(activate)
        onView(withId(R.id.tvBottomTotalPrice)).check(matches(withText("120.000 đ")))
        check(data.requests.size == 2 && data.requests.distinct().size == 1)
    }

    @Test fun expiredHoldReturnsToGridWithAvailableSelection() = grid {
        data.expired = true
        data.finish.complete(Unit)
        selectHour()
        onView(withText(R.string.booking_confirm_timeout_ok)).perform(activate)
        onView(withId(R.id.btnProceed)).check(matches(isEnabled()))
        check(data.released == data.requests.single())
    }

    private val activate = object : ViewAction {
        override fun getDescription() = "Activate the visible dialog or snackbar action"
        override fun getConstraints() = allOf(isDisplayed(), isEnabled(), isClickable())
        override fun perform(ui: UiController, view: View) {
            check(view.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null))
            ui.loopMainThreadUntilIdle()
        }
    }

    internal class Player(guest: Boolean) : SessionManager {
        override val sessionState = MutableStateFlow<SessionState>(
            if (guest) SessionState.SignedOut(null) else SessionState.SignedIn("demo", AppRole.PLAYER, true)
        )
        override val isGuest = MutableStateFlow(guest)
        override fun currentUid() = if (isGuest.value) null else "demo"
        override fun currentAppRole() = AppRole.PLAYER
        override suspend fun refresh(forceTokenRefresh: Boolean) = Unit
        override suspend fun signOut() = Unit
    }

    internal class GridData(private val tomorrow: String, private val clock: ServerTimeOffsetProvider) : BookingRepository {
        var busy = emptyList<TimeSlot>()
        var holdCalls = 0
        val finish = CompletableDeferred<Unit>()
        val requests = mutableListOf<String>()
        var released: String? = null
        var failOnce = false
        var expired = false
        override suspend fun getVenueOperatingHours(venueId: String) = Result.success("1700" to "1900")
        override suspend fun getVenueInfo(venueId: String, forceRefresh: Boolean) =
            Result.success(VenueInfo(venueId, "CLB Demo", "Địa chỉ thử", "Tân Bình", "1700", "1900"))
        override suspend fun getPriceRules(venueId: String, forceRefresh: Boolean) =
            Result.success(listOf(PriceRule("r", (1..7).toList(), "1700", "1900", 120000L, "NORMAL")))
        override suspend fun getActiveCourts(venueId: String, forceRefresh: Boolean) =
            Result.success(listOf("A", "B", "C").map { Court(it, "Sân $it", "PVC", true, 1) })
        override fun getBusySlotsRealtime(venueId: String, date: String) = flowOf(BusySlotsUpdate(busy, true))
        override suspend fun holdSlotsAtomic(
            venueId: String, courtId: String, date: String, slotIds: List<String>, userId: String, requestId: String
        ): Result<HoldResult> {
            holdCalls++
            check(date == tomorrow && userId == "demo" && venueId == "demo" && requestId.isNotBlank())
            check(slotIds == listOf("A_${date}_1700", "A_${date}_1730"))
            requests += requestId
            finish.await()
            if (failOnce && requests.size == 1) return Result.failure(AppError.Timeout)
            return Result.success(HoldResult.Success(requestId, clock.now() + if (expired) -1L else 300000L))
        }
        override suspend fun releaseHoldSlots(venueId: String, slotIds: List<String>, userId: String, bookingId: String): Result<Unit> {
            check(userId == "demo" && slotIds.size == 2 && released == null)
            released = bookingId
            return Result.success(Unit)
        }
    }
}
