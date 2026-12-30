package com.example.booking_app.feature.assistant

import android.content.Intent
import android.os.Bundle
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
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.R
import com.example.booking_app.core.session.*
import com.example.booking_app.core.util.SystemAppClock
import com.example.booking_app.feature.account.domain.DistrictRepository
import com.example.booking_app.feature.assistant.data.*
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.assistant.ui.*
import com.example.booking_app.feature.booking.BookingSlotGridFragmentTest.Player
import com.example.booking_app.feature.booking.BookingTestActivity
import com.example.booking_app.feature.booking.domain.repository.RecurringBookingRepository
import com.example.booking_app.feature.booking_management.domain.*
import com.example.booking_app.feature.booking_management.ui.*
import com.example.booking_app.feature.courtdetail.domain.VenueDetailRepository
import com.example.booking_app.feature.search.domain.CourtSearchRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.flow.*
import org.hamcrest.Matchers.containsString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

abstract class AssistantOrderFixture {
    @get:Rule val hilt = HiltAndroidRule(this)
    @Inject lateinit var searches: CourtSearchRepository
    @Inject lateinit var venues: VenueDetailRepository
    @Inject lateinit var recurring: RecurringBookingRepository
    @Inject lateinit var districts: DistrictRepository
    private val now = System.currentTimeMillis()
    private val order = BookingDetail("demo-order", "demo", "demo-venue", VenueSnapshot("CLB Demo", "Test", null),
        listOf(BookingSlotItem("slot", "A", "Sân A", now + 18000000, now + 21600000, 100000)),
        now + 18000000, now + 21600000, RefundPolicy.Status.CONFIRMED,
        BookingFinance(100000, 0, 100000, 30000, 30000, 70000,
            RefundPolicy.PaymentMethod.TRANSFER_DEPOSIT, PaymentStatus.DEPOSITED),
        createdAtMillis = now, updatedAtMillis = now)
    private var writes = 0
    private var providerCalls = 0
    protected var quotes = 0
    protected var reads = 0
    protected var late = false
    protected var empty = false
    private val orders = object : BookingManagementRepository {
        override suspend fun getRangePage(range: BookingRange, cursor: String?): BookingRangePage {
            reads++
            check(cursor == null && order.startAtMillis in range.from until range.until)
            return BookingRangePage(if (empty) emptyList() else listOf(BookingRangeRow(order)), null)
        }
        override suspend fun getPage(tab: BookingTab, cursor: String?, pageSize: Int) = error("Unexpected tab read")
        override fun observeTabInvalidations(tab: BookingTab) = emptyFlow<Unit>()
        override fun observeBooking(bookingId: String) = flowOf(order.takeIf { it.bookingId == bookingId })
        override suspend fun getBookingFromServer(bookingId: String) = order.takeIf { it.bookingId == bookingId }
        override fun observeGroup(recurringGroupId: String) = error("Unexpected group read")
        override suspend fun estimateQuote(bookingId: String): RefundPolicyQuote {
            check(bookingId == order.bookingId)
            quotes++
            return RefundPolicyQuote(true, !late, if (late) 180 else 300, 30000,
                if (late) 30000 else 0, if (late) 0 else 30000, if (late) "Trễ hạn" else "Hủy sớm")
        }
        override suspend fun cancelBooking(request: CancelBookingRequest): Nothing { writes++; error("Unexpected cancel") }
        override suspend fun cancelRemainingGroup(request: CancelGroupRequest): Nothing { writes++; error("Unexpected group cancel") }
    }

    protected fun ask(text: String) {
        onView(withId(R.id.input)).inRoot(isDialog()).perform(replaceText(text), closeSoftKeyboard())
        onView(withId(R.id.send)).perform(click())
    }

    protected fun openChat(host: BookingTestActivity) {
        AssistantFragment().showNow(host.supportFragmentManager, AssistantFragment.TAG)
    }

    protected fun scenario(block: (ActivityScenario<BookingTestActivity>) -> Unit) {
        hilt.inject()
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val player = Player(false)
        val reader = DomainAssistantReader(searches, orders, venues, player, SystemAppClock(), recurring, districts)
        val api = object : AssistantApi {
            override suspend fun usage(requestId: String?) = AssistantUsage()
            override suspend fun parse(request: AssistantRequest): Nothing { providerCalls++; error("Private query") }
        }
        val history = object : AssistantHistory {
            override suspend fun load(uid: String) = emptyList<AssistantMessage>()
            override suspend fun append(correlation: AssistantCorrelation, message: AssistantMessage) = true
            override suspend fun clear(uid: String) = Unit
        }
        val modes = object : AppModeController {
            override val mode = MutableStateFlow(AppMode.PLAYER)
            override fun modeFor(state: SessionState) = mode.value
            override suspend fun switchTo(target: AppMode) = Result.success(target)
        }
        val guides = JsonAssistantGuideCatalog(ctx.assets.open("assistant/guides.vi.json").bufferedReader().use { it.readText() })
        val intent = Intent(ctx, BookingTestActivity::class.java).putExtra("assistantGraph", true)
        ActivityScenario.launch<BookingTestActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                ViewModelProvider(activity, viewModelFactory {
                    initializer { AssistantViewModel(api, history, reader, AssistantGuideProvider { guides },
                        player, modes, AssistantHistoryOperationCoordinator()) }
                })[AssistantViewModel::class.java]
                val host = NavHostFragment()
                activity.supportFragmentManager.beginTransaction().replace(R.id.nav_host_fragment, host)
                    .setPrimaryNavigationFragment(host).commitNow()
                host.childFragmentManager.registerFragmentLifecycleCallbacks(object : FragmentManager.FragmentLifecycleCallbacks() {
                    override fun onFragmentCreated(fm: FragmentManager, f: Fragment, state: Bundle?) {
                        if (f is BookingDetailFragment) ViewModelProvider(f, viewModelFactory {
                            initializer { BookingDetailViewModel(SavedStateHandle(mapOf("bookingId" to
                                f.requireArguments().getString("bookingId"))), orders, GenerateQrCodeUseCase()) }
                        })[BookingDetailViewModel::class.java]
                    }
                }, false)
                val graph = host.navController.navInflater.inflate(R.navigation.nav_player)
                (graph.findNode(R.id.homeFragment) as androidx.navigation.fragment.FragmentNavigator.Destination)
                    .setClassName(Fragment::class.java.name)
                host.navController.graph = graph
                openChat(activity)
            }
            block(scenario)
            assertEquals(0, writes)
            assertEquals(0, providerCalls)
        }
    }
}

@HiltAndroidTest
class AssistantMyBookingsFlowTest : AssistantOrderFixture() {
    @Test fun reportOpensOwnDetailAndReadsAgainOnReturn() = scenario { scenario ->
        ask("Lịch sắp tới")
        onView(withText(R.string.assistant_detail)).perform(click())
        onView(withId(R.id.textDetailVenue)).check(matches(withText("CLB Demo")))
        pressBack()
        empty = true
        scenario.onActivity { openChat(it) }
        ask("Lịch sắp tới")
        onView(withText(containsString("Không có đơn trong khoảng này"))).check(matches(isDisplayed()))
        assertEquals(2, reads)
    }
}
