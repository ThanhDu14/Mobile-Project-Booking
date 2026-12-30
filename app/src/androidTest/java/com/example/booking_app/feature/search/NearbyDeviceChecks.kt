package com.example.booking_app.feature.search

import android.graphics.Rect
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import com.example.booking_app.R
import com.example.booking_app.feature.booking.BookingTestActivity
import com.example.booking_app.feature.search.ui.CourtSearchViewModel
import com.example.booking_app.feature.search.ui.NearbyStatus
import com.example.booking_app.feature.search.ui.map.NearbyAdapter
import org.hamcrest.Matchers.allOf
import org.junit.Assert.assertEquals
import org.osmdroid.views.MapView
import kotlin.math.abs
import kotlin.math.roundToInt

internal fun checkTouchTarget(view: View) {
    val min = (48 * view.resources.displayMetrics.density).roundToInt()
    check(view.isShown && view.isClickable && view.width >= min && view.height >= min) {
        "Target ${view.id}: ${view.width} x ${view.height}, expected at least $min px"
    }
    check(!view.contentDescription.isNullOrBlank() || !(view as? TextView)?.text.isNullOrBlank())
}

/** Spec 021 on a phone with seed --with-map-demo. Permission changes affect the test provider only. */
internal class NearbyDeviceChecks(
    private val scenario: ActivityScenario<BookingTestActivity>,
    private val model: (BookingTestActivity) -> CourtSearchViewModel,
    private val map: (BookingTestActivity) -> MapView?,
    private val capture: (String) -> Unit,
    private val awaitView: ((BookingTestActivity) -> Boolean) -> Unit,
    private val permission: (Boolean) -> Unit,
) {
    private fun list(host: BookingTestActivity) = host.findViewById<RecyclerView>(R.id.nearbyList)

    private fun waitForNearby() = awaitView { host ->
        val list = list(host)
        list != null && list.isShown && list.adapter?.itemCount == 10 &&
            list.findViewHolderForAdapterPosition(0)?.itemView?.isShown == true
    }

    private fun atP1(view: MapView?, zoom: Double) = view != null && view.width > 0 &&
        abs(view.zoomLevelDouble - zoom) < 0.05 &&
        abs(view.mapCenter.latitude - 10.799) < 0.0003 && abs(view.mapCenter.longitude - 106.648) < 0.0003

    /** N1 and N5 on the original seed, before adding the Q10 cluster. */
    fun runEmptyArea() {
        awaitView { model(it).state.value.complete && model(it).state.value.venues.size == 10 }
        onView(withId(R.id.nearbyMessage)).check(matches(withText(R.string.nearby_need_location)))
        onView(withId(R.id.nearbyAction)).check(matches(withText(R.string.nearby_enable)))
        permission(true)
        onView(withId(R.id.nearbyAction)).perform(click())
        awaitView { model(it).state.value.nearbyStatus == NearbyStatus.READY }
        onView(withId(R.id.nearbyMessage)).check(matches(withText(R.string.nearby_empty)))
        onView(withId(R.id.nearbySecondary)).check(matches(isDisplayed()))
        scenario.onActivity {
            check(!list(it).isShown)
            checkTouchTarget(it.findViewById(R.id.nearbyAction))
            checkTouchTarget(it.findViewById(R.id.nearbySecondary))
        }
        onView(withId(R.id.nearbyAction)).check(matches(withText(R.string.nearby_wider))).perform(click())
        awaitView { host ->
            val view = map(host) ?: return@awaitView false
            view.width > 0 && view.zoomLevelDouble in 11.5..12.5 &&
                abs(view.mapCenter.latitude - 10.7769) < 0.0003 &&
                abs(view.mapCenter.longitude - 106.7009) < 0.0003 &&
                model(host).state.value.venues.any { venue ->
                    venue.position?.let { view.boundingBox.contains(it.lat, it.lng) } == true
                }
        }
        scenario.onActivity { model(it).district("tan-binh") }
        awaitView { model(it).state.value.complete && model(it).map.value.viewport != null }
        scenario.onActivity {
            val vm = model(it)
            vm.mapMoved(requireNotNull(vm.map.value.viewport), byUser = true)
        }
        awaitView { it.findViewById<View>(R.id.searchArea)?.isShown == true }
        scenario.onActivity { checkTouchTarget(it.findViewById(R.id.searchArea)) }
        onView(withId(R.id.searchArea)).perform(click())
        awaitView { model(it).state.value.criteria.districtId == null &&
            !it.findViewById<View>(R.id.searchArea).isShown }
    }

    fun run() {
        onView(withId(R.id.mapToggle)).perform(click())
        onView(withId(R.id.nearbyAction)).check(matches(withText(R.string.nearby_enable)))
        scenario.onActivity { host ->
            checkTouchTarget(host.findViewById(R.id.nearbyAction))
            checkTouchTarget(host.findViewById(R.id.nearbySecondary))
            checkTouchTarget(host.findViewById(R.id.sort))
            checkTouchTarget(host.findViewById(R.id.searchField))
        }
        permission(true)
        onView(withId(R.id.nearbyAction)).perform(click())
        waitForNearby()
        var started = 0L
        scenario.onActivity { host ->
            val venues = (list(host).adapter as NearbyAdapter).currentList
            assertEquals(listOf("demo-nu-cuoi", "demo-k3", "demo-truong-chinh-909"), venues.take(3).map { it.id })
            check(venues.all { it.distanceMeters!! <= 5000 && it.id !in setOf("demo-quang-vinh", "demo-minh-tam-cn2") })
            check(venues.zipWithNext().all { (a, b) -> a.distanceMeters!! <= b.distanceMeters!! })
            val first = requireNotNull(list(host).findViewHolderForAdapterPosition(0)).itemView
            checkTouchTarget(first)
            check(first.contentDescription.toString().contains("Nụ Cười, Tân Bình · 550 m"))
            checkTouchTarget(host.findViewById(R.id.nearbySeeMap))
            started = model(host).state.value.searchStartedAt
        }
        capture("N2")
        // Read only this app process's debug counters. Avoid counting another client on the device.
        fun reads(): Int {
            val automation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
            val cmd = "logcat -d --pid=${android.os.Process.myPid()} -v raw -s MapReads:D"
            return android.os.ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(cmd))
                .bufferedReader().useLines { lines -> lines.count { it.startsWith("sharedSearchReads=") } }
        }
        val beforeDetails = reads()
        check(beforeDetails > 0)
        repeat(3) {
            onView(allOf(withText("Sân cầu lông Nụ Cười"), isDescendantOfA(withId(R.id.nearbyList)))).perform(click())
            awaitView { it.findViewById<View>(R.id.courtDetailRoot) != null }
            pressBack()
            waitForNearby()
            scenario.onActivity { assertEquals(started, model(it).state.value.searchStartedAt) }
            assertEquals(beforeDetails, reads())
        }
        onView(withId(R.id.keyword)).perform(click())
        awaitView { it.findViewById<View>(R.id.nearbySection)?.visibility == View.GONE }
        onView(withId(R.id.keyword)).perform(replaceText("Minh"), closeSoftKeyboard())
        awaitView { host ->
            val state = model(host).state.value
            state.complete && state.criteria.keyword == "Minh" &&
                host.findViewById<View>(R.id.nearbySection)?.visibility == View.GONE
        }
        onView(withId(R.id.keyword)).perform(replaceText(""), closeSoftKeyboard())
        awaitView { host ->
            val state = model(host).state.value
            check(!state.failed) { "Nearby reload failed after clearing search" }
            state.complete && state.criteria.keyword.isEmpty() && state.venues.size == 25
        }
        awaitView { list(it)?.isShown == true && list(it).adapter?.itemCount == 10 }
        onView(withId(R.id.nearbySeeMap)).perform(click())
        awaitView { atP1(map(it), 14.0) && !model(it).state.value.criteria.hasFilters() }
        onView(withId(R.id.myLocation)).perform(click())
        awaitView { host ->
            val view = map(host) ?: return@awaitView false
            if (!atP1(view, 15.0) || !model(host).state.value.complete) return@awaitView false
            val provider = view.accessibilityNodeProvider ?: return@awaitView false
            val id = (1..300).firstOrNull {
                provider.createAccessibilityNodeInfo(it)?.contentDescription?.toString()
                    ?.startsWith("Sân cầu lông Nụ Cười, 550 m,") == true
            } ?: return@awaitView false
            val node = requireNotNull(provider.createAccessibilityNodeInfo(id))
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            val min = (48 * view.resources.displayMetrics.density).roundToInt()
            check(node.isClickable && bounds.width() >= min && bounds.height() >= min)
            provider.performAction(id, AccessibilityNodeInfo.ACTION_CLICK, null)
        }
        awaitView { model(it).map.value.selectedId == "demo-nu-cuoi" &&
            it.findViewById<View>(R.id.card)?.isShown == true }
        onView(allOf(withId(R.id.card), isDescendantOfA(withId(R.id.mapCards)), isDisplayed()))
            .check { view, error ->
                if (error != null) throw error
                checkTouchTarget(view)
                check(view.contentDescription.toString().contains("Nụ Cười, Tân Bình · 550 m"))
            }
        capture("K17")
        onView(withId(R.id.mapToggle)).perform(click())
        waitForNearby()
        permission(false)
        scenario.onActivity { model(it).refreshLocationPermission() }
        awaitView { host ->
            val state = model(host).state.value
            state.nearbyStatus == NearbyStatus.NEED_LOCATION && state.nearbyLocation == null &&
                model(host).map.value.myLocation == null && state.venues.none { it.distanceMeters != null } &&
                list(host)?.isShown == false
        }
        onView(withId(R.id.nearbySecondary)).check(matches(isDisplayed())).perform(click())
        onView(withText(R.string.search_filter_all_districts)).check(matches(isDisplayed()))
        pressBack()
    }
}

/** A manual stop, never used for the automated pass count. Only the debug app cache is used. */
internal fun waitForListener(stage: String) {
    val dir = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
    val ready = java.io.File(dir, "listen-$stage.ready")
    val next = java.io.File(dir, "listen-$stage.next")
    next.delete()
    ready.writeText("ready")
    try {
        val deadline = android.os.SystemClock.elapsedRealtime() + 300000
        while (!next.isFile && android.os.SystemClock.elapsedRealtime() < deadline) {
            android.os.SystemClock.sleep(300)
        }
        check(next.isFile) { "Manual check timed out: $stage" }
    } finally {
        ready.delete()
        next.delete()
    }
}
