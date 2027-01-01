package com.example.booking_app.feature.booking

import android.os.Bundle
import android.view.View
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
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import com.example.booking_app.R
import com.example.booking_app.core.session.*
import com.example.booking_app.feature.booking.domain.model.*
import com.example.booking_app.feature.booking.domain.repository.BookingRepository
import com.example.booking_app.feature.booking.domain.repository.RecurringBookingRepository
import com.example.booking_app.feature.booking.domain.usecase.*
import com.example.booking_app.feature.booking.ui.BookingRecurringConfigFragment
import com.example.booking_app.feature.booking.ui.BookingRecurringViewModel
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.MutableStateFlow
import org.hamcrest.Matchers.anyOf
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.startsWith
import org.junit.Rule
import org.junit.Test

@HiltAndroidTest
class BookingRecurringFlowTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Test fun resolveConflictAndStartFiveMinuteHold() {
        hilt.inject()
        ActivityScenario.launch(BookingTestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val host = NavHostFragment()
                activity.supportFragmentManager.beginTransaction()
                    .replace(android.R.id.content, host).commitNow()
                // Only replace I/O. Keep the real fragments, use cases, adapters and navigation.
                val factory = viewModelFactory {
                    initializer {
                        val price = CalculateRecurringPriceUseCase()
                        BookingRecurringViewModel(
                            SavedStateHandle(mapOf("venueId" to "demo")), Player, Courts,
                            GenerateRecurringSessionsUseCase(), CheckRecurringAvailabilityUseCase(Courts),
                            ResolveRecurringConflictUseCase(price), price,
                            CreateRecurringHoldTransactionUseCase(Courts), ReleaseRecurringHoldUseCase(Courts), Venues
                        )
                    }
                }
                host.childFragmentManager.registerFragmentLifecycleCallbacks(
                    object : FragmentManager.FragmentLifecycleCallbacks() {
                        override fun onFragmentCreated(fm: FragmentManager, f: Fragment, state: Bundle?) {
                            if (f is BookingRecurringConfigFragment) {
                                ViewModelProvider(f, factory)[BookingRecurringViewModel::class.java]
                            }
                        }
                    }, false
                )
                val nav = host.navController
                val graph = nav.navInflater.inflate(R.navigation.nav_player)
                graph.setStartDestination(R.id.bookingRecurringConfigFragment)
                nav.setGraph(graph, bundleOf("venueId" to "demo"))
            }
            onView(withText("T2")).perform(click())
            onView(withId(R.id.chipNextWeek)).perform(reveal, click())
            onView(withId(R.id.btnCheckAvailability)).perform(reveal, click())
            onView(withId(R.id.btnProceed)).check(matches(org.hamcrest.Matchers.not(isEnabled())))
            onView(withId(R.id.btnChangeCourt)).perform(reveal, click())
            onView(withText(startsWith("Đổi sang Sân B"))).perform(click())
            onView(withId(R.id.btnProceed)).check(matches(isEnabled())).perform(click())
            onView(withId(R.id.tvCountdownTimer)).check(matches(anyOf(
                withText(containsString("05:00")), withText(containsString("04:5"))
            )))
        }
    }

    private val reveal = object : ViewAction {
        override fun getDescription() = "Scroll NestedScrollView to control"
        override fun getConstraints() = isAssignableFrom(View::class.java)
        override fun perform(ui: UiController, view: View) {
            view.requestRectangleOnScreen(android.graphics.Rect(0, 0, view.width, view.height), true)
            ui.loopMainThreadUntilIdle()
        }
    }

    private object Player : SessionManager {
        override val sessionState = MutableStateFlow<SessionState>(SessionState.SignedIn("demo", AppRole.PLAYER, true))
        override val isGuest = MutableStateFlow(false)
        override fun currentUid() = "demo"
        override fun currentAppRole() = AppRole.PLAYER
        override suspend fun refresh(forceTokenRefresh: Boolean) = Unit
        override suspend fun signOut() = Unit
    }

    /** Màn Đặt cố định chỉ lấy tên cơ sở từ repository này. */
    private object Venues : BookingRepository {
        override suspend fun getVenueInfo(venueId: String, forceRefresh: Boolean) =
            Result.success(VenueInfo(venueId, "Demo", "", "", "0600", "2300"))
        override suspend fun getVenueOperatingHours(venueId: String): Nothing = error("unused")
        override suspend fun getActiveCourts(venueId: String, forceRefresh: Boolean): Nothing = error("unused")
        override suspend fun getPriceRules(venueId: String, forceRefresh: Boolean): Nothing = error("unused")
        override fun getBusySlotsRealtime(venueId: String, date: String): Nothing = error("unused")
        override suspend fun holdSlotsAtomic(
            venueId: String, courtId: String, date: String, slotIds: List<String>, userId: String, requestId: String
        ): Nothing = error("unused")
        override suspend fun releaseHoldSlots(
            venueId: String, slotIds: List<String>, userId: String, bookingId: String
        ): Nothing = error("unused")
    }

    private object Courts : RecurringBookingRepository {
        override suspend fun isRecurringAccepted(venueId: String, forceRefresh: Boolean) = Result.success(true)
        override suspend fun getActiveCourts(venueId: String, forceRefresh: Boolean) =
            Result.success(listOf(Court("a", "Sân A", "PVC", true, 1), Court("b", "Sân B", "PVC", true, 2)))
        override suspend fun getPriceRules(venueId: String, forceRefresh: Boolean) =
            Result.success(listOf(PriceRule("day", (1..7).toList(), "0600", "2300", 100000L, "Ngày")))
        override suspend fun getVenueName(venueId: String, forceRefresh: Boolean) = Result.success("Demo")
        override suspend fun getBusySlotsForDates(venueId: String, dates: List<String>) =
            Result.success(listOf(TimeSlot("busy", "a", dates[1], "1800", "1830", 50000L, SlotStatus.BOOKED)))
        override suspend fun holdRecurringBookingTransaction(
            venueId: String, config: RecurringConfig, sessions: List<RecurringSession>, userId: String, requestId: String
        ): Result<RecurringHoldResult> {
            check(sessions.size == 8 && sessions[1].slotIds.all { it.startsWith("b_") })
            return Result.success(RecurringHoldResult.Success("demo-group", System.currentTimeMillis() + 300000))
        }
        override suspend fun releaseRecurringHold(recurringGroupId: String, slotIds: List<String>, userId: String) =
            Result.success(Unit)
    }
}
