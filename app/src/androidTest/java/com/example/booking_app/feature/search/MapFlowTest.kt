package com.example.booking_app.feature.search

import android.content.Intent
import android.os.SystemClock
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.BuildConfig
import com.example.booking_app.R
import com.example.booking_app.feature.booking.BookingTestActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Only run with the isolated manifest, Hilt test application and fresh search-demo data. */
@HiltAndroidTest
class MapFlowTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Test fun markerOpensDetailAndReturnsToSameCamera() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("mapDemo") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(BuildConfig.DEBUG && BuildConfig.SEARCH_INDEXED && BuildConfig.USE_EMULATOR != "true")
        check(context.packageName == "com.example.booking_app.adminlocal" && FirebaseApp.getApps(context).isEmpty())
        val app = FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
            .setProjectId("demo-smashnow").setApplicationId("1:123456:android:abcd1234")
            .setApiKey("demo-only-key").build())
        val auth = FirebaseAuth.getInstance(app)
        auth.useEmulator("127.0.0.1", 18745)
        check(auth.currentUser == null)
        FirebaseFirestore.getInstance(app).useEmulator("127.0.0.1", 18744)
        hilt.inject()
        val intent = Intent(context, BookingTestActivity::class.java).putExtra("assistantGraph", true)
        ActivityScenario.launch<BookingTestActivity>(intent).use { scenario ->
            scenario.onActivity { host ->
                val nav = NavHostFragment()
                host.supportFragmentManager.beginTransaction().replace(R.id.nav_host_fragment, nav)
                    .setPrimaryNavigationFragment(nav).commitNow()
                val controller = nav.navController
                controller.graph = controller.navInflater.inflate(R.navigation.nav_player).apply {
                    setStartDestination(R.id.courtSearchFragment)
                }
            }
            fun awaitView(condition: (BookingTestActivity) -> Boolean) {
                val end = SystemClock.elapsedRealtime() + 15000
                do {
                    var ready = false
                    scenario.onActivity { ready = condition(it) }
                    if (ready) return
                    SystemClock.sleep(100)
                } while (SystemClock.elapsedRealtime() < end)
                error("Timed out at $condition")
            }
            fun model(host: BookingTestActivity): com.example.booking_app.feature.search.ui.CourtSearchViewModel {
                val nav = host.supportFragmentManager.primaryNavigationFragment!!
                val search = nav.childFragmentManager.primaryNavigationFragment!!
                return androidx.lifecycle.ViewModelProvider(search)[com.example.booking_app.feature.search.ui.CourtSearchViewModel::class.java]
            }
            fun map(host: BookingTestActivity) = host.findViewById<android.widget.FrameLayout>(R.id.mapHost)
                ?.getChildAt(0) as? org.osmdroid.views.MapView
            fun capture(label: String) {
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                scenario.onActivity { host ->
                    val root = host.window.decorView
                    val bitmap = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
                    root.draw(android.graphics.Canvas(bitmap))
                    java.io.File(context.cacheDir, "map-$label.png").outputStream().use {
                        check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                    }
                    bitmap.recycle()
                }
            }
            val tablet = context.resources.getBoolean(R.bool.search_two_pane)
            awaitView { model(it).state.value.venues.size >= 20 }
            if (!tablet) onView(withId(R.id.mapToggle)).perform(click())
            awaitView { model(it).state.value.complete && (map(it)?.width ?: 0) > 0 }
            if (tablet) capture("T1")
            scenario.onActivity { host ->
                val view = checkNotNull(map(host))
                view.controller.setCenter(org.osmdroid.util.GeoPoint(10.7735, 106.6670))
            }
            awaitView { host ->
                val provider = map(host)?.accessibilityNodeProvider ?: return@awaitView false
                (1..100).any {
                    provider.createAccessibilityNodeInfo(it)?.contentDescription?.toString()?.startsWith("Cụm 8 sân") == true
                }
            }
            capture("K3")
            scenario.onActivity { host ->
                val state = model(host).state.value
                assertEquals(25, state.venues.size)
                assertEquals(null, state.venues.single { it.id == "mapdemo-no-location" }.position)
                assertEquals(false, state.venues.any { it.id == "mapdemo-hidden" })
                val view = checkNotNull(map(host))
                view.controller.setZoom(17.0)
                view.controller.setCenter(org.osmdroid.util.GeoPoint(10.77275, 106.6655))
            }
            var clicked = false
            awaitView { host ->
                val view = checkNotNull(map(host))
                val provider = view.accessibilityNodeProvider ?: return@awaitView false
                val id = (1..100).firstOrNull {
                    provider.createAccessibilityNodeInfo(it)?.contentDescription?.toString()
                        ?.startsWith("Sân cầu lông q10-1,") == true
                } ?: return@awaitView false
                clicked = provider.performAction(id, android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK, null)
                clicked
            }
            check(clicked)
            awaitView { model(it).map.value.selectedId == "mapdemo-q10-1" &&
                it.findViewById<android.view.View>(R.id.card)?.isShown == true }
            capture("K5")
            val pager = isDescendantOfA(withId(R.id.mapCards))
            onView(org.hamcrest.Matchers.allOf(withId(R.id.card), pager, isDisplayed())).perform(click())
            awaitView { it.findViewById<android.view.View>(R.id.courtDetailRoot) != null }
            pressBack()
            awaitView { map(it)?.width?.let { w -> w > 0 } == true }
            scenario.onActivity {
                val view = checkNotNull(map(it))
                assertEquals("mapdemo-q10-1", model(it).map.value.selectedId)
                assertEquals(17.0, view.zoomLevelDouble, 0.1)
                assertEquals(10.77275, view.mapCenter.latitude, 0.0003)
                assertEquals(106.6655, view.mapCenter.longitude, 0.0003)
            }
        }
    }
}
