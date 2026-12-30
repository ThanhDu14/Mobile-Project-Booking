package com.example.booking_app.feature.search

import android.graphics.Rect
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.navigation.fragment.NavHostFragment
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.GeneralClickAction
import androidx.test.espresso.action.Press
import androidx.test.espresso.action.Tap
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.platform.app.InstrumentationRegistry
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.swipeLeft
import androidx.test.espresso.action.ViewActions.swipeRight
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.viewpager2.widget.ViewPager2
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.schedule.TimeOfDay
import com.example.booking_app.feature.search.ui.VenueCardAdapter
import com.example.booking_app.R
import com.example.booking_app.feature.booking.BookingTestActivity
import com.example.booking_app.feature.search.ui.CourtSearchViewModel
import com.example.booking_app.feature.search.ui.map.MapCardAdapter
import org.junit.Assert.assertEquals
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import kotlin.math.abs
import kotlin.math.roundToInt

internal class MapDeviceChecks(
    private val scenario: ActivityScenario<BookingTestActivity>,
    private val model: (BookingTestActivity) -> CourtSearchViewModel,
    private val map: (BookingTestActivity) -> MapView?,
    private val awaitView: ((BookingTestActivity) -> Boolean) -> Unit,
) {
    private fun tapNode(prefix: String) {
        awaitView { host ->
            val view = map(host) ?: return@awaitView false
            val provider = view.accessibilityNodeProvider ?: return@awaitView false
            val id = (1..400).firstOrNull {
                provider.createAccessibilityNodeInfo(it)?.contentDescription?.toString()?.startsWith(prefix) == true
            } ?: return@awaitView false
            val node = requireNotNull(provider.createAccessibilityNodeInfo(id))
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            val min = (48 * view.resources.displayMetrics.density).roundToInt()
            check(node.isClickable && bounds.width() >= min && bounds.height() >= min)
            provider.performAction(id, AccessibilityNodeInfo.ACTION_CLICK, null)
        }
    }

    fun expandCluster() {
        tapNode("Cụm 8 sân, chạm hai lần để phóng to")
        awaitView { host ->
            val view = map(host) ?: return@awaitView false
            view.zoomLevelDouble > 12.5 && !view.isAnimating &&
                (1..150).any { view.accessibilityNodeProvider?.createAccessibilityNodeInfo(it)
                    ?.contentDescription?.toString()?.startsWith("Sân cầu lông q10-") == true }
        }
    }

    private fun focus(lat: Double, lng: Double, zoom: Double) {
        scenario.onActivity {
            val view = checkNotNull(map(it))
            view.controller.setZoom(zoom)
            view.controller.setCenter(GeoPoint(lat, lng))
        }
        awaitView {
            val view = map(it) ?: return@awaitView false
            !view.isAnimating && abs(view.zoomLevelDouble - zoom) < 0.05 &&
                abs(view.mapCenter.latitude - lat) < 0.0003 && abs(view.mapCenter.longitude - lng) < 0.0003
        }
    }

    private fun pager(host: BookingTestActivity) = host.findViewById<ViewPager2>(R.id.mapCards)

    private fun shell(command: String): String {
        check(android.os.Build.HARDWARE in setOf("ranchu", "goldfish"))
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        return android.os.ParcelFileDescriptor.AutoCloseInputStream(
            automation.executeShellCommand(command),
        ).bufferedReader().use { it.readText().trim() }
    }

    fun offlineFirstOpen() {
        check(InstrumentationRegistry.getArguments().getString("mapCold") == "true")
        onView(withId(R.id.nearbyAction)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
            androidx.test.espresso.matcher.ViewMatchers.isDisplayed()))
        scenario.onActivity { model(it).district("q10") }
        awaitView { model(it).state.value.complete && model(it).state.value.venues.size == 9 }
        try {
            shell("cmd connectivity airplane-mode enable")
            shell("svc wifi disable")
            awaitView { it.getSystemService(android.net.ConnectivityManager::class.java).activeNetwork == null }
            val start = android.os.SystemClock.elapsedRealtime()
            onView(withId(R.id.mapToggle)).perform(click())
            awaitView { model(it).map.value.visible }
            awaitView { !model(it).map.value.visible && it.findViewById<View>(R.id.results).isShown }
            val elapsed = android.os.SystemClock.elapsedRealtime() - start
            check(elapsed <= 8000) { "Tile fallback took $elapsed ms" }
            scenario.onActivity {
                assertEquals("q10", model(it).state.value.criteria.districtId)
                assertEquals(9, model(it).state.value.venues.size)
            }
            onView(withText(R.string.map_tiles_failed)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
                androidx.test.espresso.matcher.ViewMatchers.isDisplayed()))
            println("K21 fallback ms=$elapsed")
        } finally {
            shell("cmd connectivity airplane-mode disable")
            shell("svc wifi enable")
        }
        awaitView { it.getSystemService(android.net.ConnectivityManager::class.java).activeNetwork != null }
    }

    /** Approximate permission on this disposable emulator only, with location services already off. */
    fun locationOff(useAndroidProvider: () -> Unit) {
        check(InstrumentationRegistry.getArguments().getString("mapSystem") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val service = context.getSystemService(android.location.LocationManager::class.java)
        val previous = service.isLocationEnabled
        try {
            shell("cmd location set-location-enabled false")
            check(!service.isLocationEnabled)
            shell("pm grant ${context.packageName} android.permission.ACCESS_COARSE_LOCATION")
            check(context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED)
            useAndroidProvider()
            var zoom = 0.0
            scenario.onActivity {
                zoom = checkNotNull(map(it)).zoomLevelDouble
                check(model(it).state.value.notice != com.example.booking_app.feature.search.ui.SearchNotice.LOCATION_UNAVAILABLE)
            }
            val start = android.os.SystemClock.elapsedRealtime()
            onView(withId(R.id.myLocation)).perform(click())
            awaitView { model(it).state.value.notice == com.example.booking_app.feature.search.ui.SearchNotice.LOCATION_UNAVAILABLE }
            val elapsed = android.os.SystemClock.elapsedRealtime() - start
            check(elapsed <= 10000)
            scenario.onActivity { assertEquals(zoom, checkNotNull(map(it)).zoomLevelDouble, 0.1) }
            println("K19 location off ms=$elapsed")
        } finally {
            shell("cmd location set-location-enabled $previous")
        }
    }

    /** Only launched by the script after matching the name and serial of its disposable AVD. */
    fun systemOnAvd() {
        check(InstrumentationRegistry.getArguments().getString("mapSystem") == "true")
        check(android.os.Build.HARDWARE in setOf("ranchu", "goldfish"))
        fun selected(orientation: Int, mode: Int) = awaitView { host ->
            val config = host.resources.configuration
            val view = map(host) ?: return@awaitView false
            config.orientation == orientation && (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == mode &&
                view.width > 0 && abs(view.zoomLevelDouble - 17.0) < 0.1 &&
                abs(view.mapCenter.latitude - 10.77275) < 0.0005 &&
                abs(view.mapCenter.longitude - 106.6655) < 0.0005 &&
                model(host).map.value.selectedId == "mapdemo-q10-1" && pager(host).isShown
        }
        // K22: keep selection through two configuration changes.
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        selected(Configuration.ORIENTATION_LANDSCAPE, Configuration.UI_MODE_NIGHT_NO)
        try {
            shell("cmd uimode night yes")
            selected(Configuration.ORIENTATION_LANDSCAPE, Configuration.UI_MODE_NIGHT_YES)
        } finally {
            shell("cmd uimode night no")
        }
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        selected(Configuration.ORIENTATION_PORTRAIT, Configuration.UI_MODE_NIGHT_NO)
        // K7: tap away from the central marker, toolbar and cards.
        onView(withId(R.id.mapHost)).perform(GeneralClickAction(Tap.SINGLE, { v ->
            val xy = IntArray(2)
            v.getLocationOnScreen(xy)
            floatArrayOf(xy[0] + v.width * .15f, xy[1] + v.height * .4f)
        }, Press.FINGER, android.view.InputDevice.SOURCE_TOUCHSCREEN, android.view.MotionEvent.BUTTON_PRIMARY))
        awaitView { !pager(it).isShown && model(it).map.value.selectedId == null }
        // K16: decline on the real permission sheet. No location is granted.
        onView(withId(R.id.myLocation)).perform(click())
        onView(withText(android.R.string.ok)).inRoot(isDialog()).perform(click())
        answerAvdPermission(deny = true)
        awaitView { it.findViewById<View>(com.google.android.material.R.id.snackbar_action)?.isShown == true }
        scenario.onActivity {
            val action = it.findViewById<android.widget.TextView>(com.google.android.material.R.id.snackbar_action)
            assertEquals(it.getString(R.string.search_voice_open_settings), action.text.toString())
            assertEquals(17.0, checkNotNull(map(it)).zoomLevelDouble, 0.1)
            model(it).district("q10")
        }
        awaitView { model(it).state.value.complete && model(it).state.value.venues.size == 9 }
        focus(10.7735, 106.667, 16.0)
        scenario.onActivity {
            val vm = model(it)
            vm.mapMoved(requireNotNull(vm.map.value.viewport), byUser = true)
        }
        awaitView { it.findViewById<View>(R.id.searchArea).isShown }
        // K20: do not clear loaded results when search-area is pressed offline.
        try {
            shell("cmd connectivity airplane-mode enable")
            shell("svc wifi disable")
            awaitView {
                val banner = it.findViewById<android.widget.TextView>(R.id.mapStatusText)
                banner.isShown && banner.text.toString() == it.getString(R.string.map_offline)
            }
            onView(withId(R.id.searchArea)).perform(click())
            awaitView {
                val retry = it.findViewById<android.widget.TextView>(com.google.android.material.R.id.snackbar_action)
                retry?.isShown == true && retry.text.toString() == it.getString(R.string.map_retry)
            }
            scenario.onActivity {
                assertEquals("q10", model(it).state.value.criteria.districtId)
                assertEquals(9, model(it).state.value.venues.size)
                val provider = checkNotNull(map(it)?.accessibilityNodeProvider)
                check((1..400).any { id -> provider.createAccessibilityNodeInfo(id)?.contentDescription
                    ?.toString()?.startsWith("Sân cầu lông q10-") == true })
            }
        } finally {
            shell("cmd connectivity airplane-mode disable")
            shell("svc wifi enable")
        }
        awaitView { it.getSystemService(android.net.ConnectivityManager::class.java).activeNetwork != null }
    }

    fun exercise(tablet: Boolean) {
        if (!tablet) onView(withId(R.id.mapToggle)).perform(click())
        scenario.onActivity { model(it).selectVenue(null) }
        awaitView { model(it).state.value.complete && !pager(it).isShown }
        focus(10.779, 106.688, 19.0)
        tapNode("Cụm 2 sân, chạm hai lần để xem sân")
        awaitView { host ->
            val pager = pager(host)
            pager.isShown && (pager.adapter as MapCardAdapter).currentList.map { it.id }.toSet() ==
                setOf("mapdemo-q3-same-1", "mapdemo-q3-same-2")
        }
        scenario.onActivity {
            assertEquals(19.0, checkNotNull(map(it)).zoomLevelDouble, 0.1)
            model(it).selectVenue(null)
        }
        awaitView { !pager(it).isShown }
        focus(10.7735, 106.667, 16.0)
        tapNode("Sân cầu lông q10-1,")
        awaitView { pager(it).isShown && (pager(it).adapter?.itemCount ?: 0) >= 4 }
        val ids = mutableListOf<String>()
        scenario.onActivity { host -> ids.addAll((pager(host).adapter as MapCardAdapter).currentList.map { it.id }) }
        assertEquals("mapdemo-q10-1", ids.first())
        for ((step, index) in listOf(1, 2, 3, 2).withIndex()) {
            val forward = step < 3
            onView(withId(R.id.mapCards)).perform(if (forward) swipeLeft() else swipeRight())
            awaitView {
                val pager = pager(it)
                val position = (pager.adapter as MapCardAdapter).currentList.getOrNull(index)?.position
                    ?: return@awaitView false
                val view = map(it) ?: return@awaitView false
                pager.scrollState == ViewPager2.SCROLL_STATE_IDLE && pager.currentItem == index &&
                    !view.isAnimating && abs(view.mapCenter.latitude - position.lat) < 0.0003 &&
                    abs(view.mapCenter.longitude - position.lng) < 0.0003 &&
                    model(it).map.value.selectedId == ids[index] && !it.findViewById<View>(R.id.searchArea).isShown
            }
        }
        scenario.onActivity { model(it).selectVenue(null) }
        awaitView { !pager(it).isShown }
        comparePrice(tablet)
        scenario.onActivity { model(it).district("q12") }
        awaitView { host ->
            val state = model(host).state.value
            val bounds = map(host)?.boundingBox ?: return@awaitView false
            state.complete && state.venues.size == 5 && state.venues.all {
                it.position?.let { p -> bounds.contains(p.lat, p.lng) } == true
            }
        }
        scenario.onActivity { model(it).amenities(setOf("parking")) }
        awaitView { host -> model(host).state.value.let { it.complete && it.venues.isEmpty() } &&
            host.findViewById<View>(R.id.mapStatusText).isShown }
        var zoom = 0.0
        scenario.onActivity { zoom = checkNotNull(map(it)).zoomLevelDouble }
        onView(withId(R.id.mapZoomOut)).perform(click())
        awaitView {
            val view = map(it) ?: return@awaitView false
            !view.isAnimating && view.zoomLevelDouble < zoom
        }
        // 020 FR-009 deliberately preserves the selected district when clearing other filters.
        onView(withId(R.id.mapClear)).perform(click())
        awaitView { host ->
            val state = model(host).state.value
            state.complete && state.criteria.districtId == "q12" &&
                state.criteria.amenityIds.isEmpty() && state.venues.size == 5
        }
        scenario.onActivity { model(it).district(null) }
        awaitView { model(it).state.value.let { state -> state.complete && state.venues.size == 25 } }
        scenario.onActivity { model(it).keyword("no-location") }
        awaitView { host ->
            val state = model(host).state.value
            val venue = state.venues.singleOrNull()
            val message = host.findViewById<android.widget.TextView>(R.id.mapStatusText)
            state.complete && venue?.id == "mapdemo-no-location" && venue.position == null &&
                message.isShown && message.text.toString() == host.getString(R.string.map_empty)
        }
        if (!tablet) onView(withId(R.id.mapToggle)).perform(click())
        awaitView { cards(it).currentList.singleOrNull()?.id == "mapdemo-no-location" }
    }

    private fun list(host: BookingTestActivity) = host.findViewById<RecyclerView>(R.id.results)
    private fun cards(host: BookingTestActivity) =
        (list(host).adapter as ConcatAdapter).adapters.filterIsInstance<VenueCardAdapter>().single()

    private fun comparePrice(tablet: Boolean) {
        scenario.onActivity {
            val vm = model(it)
            val window = BookingSearchWindow(vm.today().plusDays(1), TimeOfDay(1140), TimeOfDay(1260))
            check(vm.applyFilters(null, null, 100000, emptySet(), window))
        }
        awaitView { host ->
            val state = model(host).state.value
            state.complete && state.venues.any { it.id == "mapdemo-q10-2" && it.windowPricePerHour == 80000L }
        }
        tapNode("Sân cầu lông q10-2,")
        awaitView { model(it).map.value.selectedId == "mapdemo-q10-2" && pager(it).isShown }
        var label = ""
        scenario.onActivity { host ->
            val card = (pager(host).adapter as MapCardAdapter).currentList.first()
            label = host.getString(R.string.search_window_rate, "80.000", "19:00", "21:00")
            assertEquals("mapdemo-q10-2", card.id)
            assertEquals(label, com.example.booking_app.feature.search.ui.VenueCardFormatter(host, card).price)
            if (tablet) assertEquals(card.id, cards(host).selectedId)
        }
        if (!tablet) {
            var date = ""
            scenario.onActivity { date = requireNotNull(model(it).state.value.criteria.window).dateKey() }
            onView(org.hamcrest.Matchers.allOf(withId(R.id.card),
                androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA(withId(R.id.mapCards)),
                androidx.test.espresso.matcher.ViewMatchers.isDisplayed())).perform(click())
            awaitView { it.findViewById<View>(R.id.courtDetailRoot) != null }
            scenario.onActivity {
                val nav = it.supportFragmentManager.primaryNavigationFragment as NavHostFragment
                val args = requireNotNull(nav.navController.currentBackStackEntry?.arguments)
                assertEquals("mapdemo-q10-2", args.getString("venueId"))
                assertEquals(date, args.getString("date"))
                assertEquals("1900", args.getString("startTime"))
                assertEquals("2100", args.getString("endTime"))
            }
            pressBack()
            awaitView { map(it)?.width?.let { width -> width > 0 } == true &&
                model(it).map.value.selectedId == "mapdemo-q10-2" }
            onView(withId(R.id.mapToggle)).perform(click())
        }
        var index = 0
        awaitView { host ->
            index = 1 + cards(host).currentList.indexOfFirst { it.id == "mapdemo-q10-2" }
            index > 0
        }
        scenario.onActivity { list(it).scrollToPosition(index) }
        awaitView { list(it).findViewHolderForAdapterPosition(index)?.itemView?.contentDescription?.contains(label) == true }
        if (tablet) {
            scenario.onActivity { host ->
                val other = if (index == 1) 2 else 1
                list(host).scrollToPosition(other)
                index = other
            }
            awaitView { list(it).findViewHolderForAdapterPosition(index)?.itemView?.isShown == true }
            scenario.onActivity { checkNotNull(list(it).findViewHolderForAdapterPosition(index)).itemView.performClick() }
            awaitView { host ->
                val expected = cards(host).currentList[index - 1].id
                model(host).map.value.selectedId == expected && model(host).map.value.focus != null
            }
        } else {
            onView(withId(R.id.mapToggle)).perform(click())
            scenario.onActivity { assertEquals(100000L, model(it).state.value.criteria.priceMax) }
        }
        scenario.onActivity { model(it).clearFilters() }
        awaitView { model(it).state.value.let { state -> state.complete && state.venues.size == 25 } }
    }
}
