package com.example.booking_app.feature.booking_management

import android.os.Bundle
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.EditText
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.matcher.RootMatchers.withDecorView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.feature.booking.BookingTestActivity
import com.example.booking_app.feature.booking_management.domain.*
import com.example.booking_app.feature.booking_management.ui.RecurringGroupSheet
import com.example.booking_app.feature.owner.domain.OwnerRefundRepository
import com.example.booking_app.feature.owner.domain.PendingRefund
import com.example.booking_app.feature.owner.ui.PendingRefundsSheet
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.flowOf
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.startsWith
import org.junit.Rule
import org.junit.Test

@HiltAndroidTest
class CancellationSheetsTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    // Target the confirmation window explicitly while the underlying bottom sheet is still visible.
    private val confirmation = withDecorView(hasDescendant(withId(android.R.id.button1)))

    // Trigger the visible button through its accessibility action, independent of window animations.
    private val activate = object : ViewAction {
        override fun getDescription() = "Activate the visible action button"
        override fun getConstraints() = allOf(isDisplayed(), isEnabled(), isClickable())
        override fun perform(ui: UiController, view: View) {
            check(view.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null))
            ui.loopMainThreadUntilIdle()
        }
    }

    private fun FragmentManager.replaceData(replace: (Fragment) -> Unit) {
        registerFragmentLifecycleCallbacks(object : FragmentManager.FragmentLifecycleCallbacks() {
            override fun onFragmentCreated(fm: FragmentManager, f: Fragment, state: Bundle?) = replace(f)
        }, false)
    }

    @Test fun manualRefundNeedsConfirmationAndRefreshes() {
        hilt.inject()
        var marked = false
        ActivityScenario.launch(BookingTestActivity::class.java).use { scenario ->
            scenario.onActivity {
                val fm = it.supportFragmentManager
                fm.replaceData { fragment ->
                    if (fragment is PendingRefundsSheet) fragment.refunds = object : OwnerRefundRepository {
                        override suspend fun pending(venueId: String): List<PendingRefund> {
                            check(venueId == "demo")
                            return if (marked) emptyList() else listOf(PendingRefund("refund_1", "demo-user", 36000, "CANCELLED"))
                        }
                        override suspend fun mark(id: String) {
                            check(id == "refund_1" && !marked)
                            marked = true
                        }
                    }
                }
                PendingRefundsSheet().apply { arguments = bundleOf("venueId" to "demo") }.showNow(fm, "refunds")
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            onView(withText(containsString("demo-user"))).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withText("Đã hoàn tiền")).inRoot(isDialog()).perform(activate)
            check(!marked)
            onView(withText("Đã chuyển trả")).inRoot(confirmation).perform(activate)
            onView(withText("Không còn khoản cần hoàn.")).inRoot(isDialog()).check(matches(isDisplayed()))
            check(marked)
        }
    }

    @Test fun groupRequiresReasonAndSendsOnlyTheGroupId() {
        hilt.inject()
        val data = Sessions()
        ActivityScenario.launch(BookingTestActivity::class.java).use { scenario ->
            scenario.onActivity {
                val fm = it.supportFragmentManager
                fm.replaceData { fragment ->
                    if (fragment is RecurringGroupSheet) {
                        fragment.observe = ObserveBookingGroupUseCase(data)
                        fragment.cancel = CancelRemainingGroupUseCase(data)
                    }
                }
                RecurringGroupSheet().apply { arguments = bundleOf("groupId" to "g") }.showNow(fm, "group")
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            onView(withText(startsWith("Hủy buổi "))).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withText("Hủy 1 buổi còn lại")).inRoot(isDialog()).perform(activate)
            onView(withText("Xác nhận hủy")).inRoot(confirmation).perform(activate)
            check(data.request == null)
            onView(isAssignableFrom(EditText::class.java)).inRoot(confirmation).perform(replaceText("Bận"))
            onView(withText("Xác nhận hủy")).inRoot(confirmation).perform(activate)
            onView(withText(containsString("Chờ chủ sân hoàn"))).inRoot(isDialog()).check(matches(isDisplayed()))
            val request = requireNotNull(data.request)
            check(request.recurringGroupId == "g" && request.reason == "Bận" && request.requestId.isNotBlank())
        }
    }

    private class Sessions : BookingManagementRepository {
        var request: CancelGroupRequest? = null
        override fun observeGroup(recurringGroupId: String) = flowOf(RecurringBookingGroup(recurringGroupId,
            listOf(false, true).map { checked ->
                val now = System.currentTimeMillis()
                val start = now + if (checked) 300000 else 86400000
                val item = BookingSlotItem("s", "a", "Sân A", start, start + 1800000, 120000)
                BookingDetail("b$checked", "user", "venue", VenueSnapshot("Demo", "Demo", null), listOf(item),
                    start, item.endAtMillis, RefundPolicy.Status.CONFIRMED,
                    BookingFinance(120000, 0, 120000, 0, 120000, 0, RefundPolicy.PaymentMethod.TRANSFER_FULL, PaymentStatus.PAID),
                    recurringGroupId, checkedInAtMillis = if (checked) now else null, createdAtMillis = now, updatedAtMillis = now)
            }))
        override suspend fun cancelRemainingGroup(request: CancelGroupRequest): CancellationResult {
            check(this.request == null)
            this.request = request
            return CancellationResult(120000, 0)
        }
        override suspend fun getPage(tab: BookingTab, cursor: String?, pageSize: Int): Nothing = error("unexpected")
        override fun observeTabInvalidations(tab: BookingTab): Nothing = error("unexpected")
        override fun observeBooking(bookingId: String): Nothing = error("unexpected")
        override suspend fun estimateQuote(bookingId: String): Nothing = error("unexpected")
        override suspend fun cancelBooking(request: CancelBookingRequest): Nothing = error("unexpected")
    }
}
