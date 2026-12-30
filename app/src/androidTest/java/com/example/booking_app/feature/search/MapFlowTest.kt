package com.example.booking_app.feature.search

import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.core.catalog.CatalogDataSource
import com.example.booking_app.core.catalog.CatalogRepository
import com.example.booking_app.core.catalog.FirestoreCatalogDataSource
import com.example.booking_app.core.catalog.FirestoreCatalogRepository
import com.example.booking_app.core.di.SearchCoreModule
import com.example.booking_app.core.location.LocationProvider
import com.example.booking_app.BuildConfig
import com.example.booking_app.feature.search.domain.map.CourtMap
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
@dagger.hilt.android.testing.UninstallModules(SearchCoreModule::class)
class MapFlowTest {
    // Exercise the real catalog and Firestore without requesting the phone's location.
    @dagger.Module
    @dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
    abstract class CatalogBindings {
        @dagger.Binds abstract fun data(source: FirestoreCatalogDataSource): CatalogDataSource
        @dagger.Binds abstract fun repository(repo: FirestoreCatalogRepository): CatalogRepository
    }

    @Volatile private var granted = false
    @Volatile private var disabledLocation: LocationProvider? = null
    private val emptyArea = InstrumentationRegistry.getArguments().getString("nearbyEmpty") == "true"

    @dagger.hilt.android.testing.BindValue @JvmField
    val location: LocationProvider = object : LocationProvider {
        override fun hasPermission() = disabledLocation?.hasPermission() ?: granted
        override suspend fun current() = when {
            disabledLocation != null -> disabledLocation?.current()
            !granted -> null
            emptyArea -> com.google.firebase.firestore.GeoPoint(10.7769, 106.7009)
            else -> com.google.firebase.firestore.GeoPoint(10.799, 106.648)
        }
    }

    @get:Rule val hilt = HiltAndroidRule(this)

    @Test fun markerOpensDetailAndReturnsToSameCamera() {
        val listen = InstrumentationRegistry.getArguments().getString("listen") == "true"
        assumeTrue(emptyArea || listen || InstrumentationRegistry.getArguments().getString("mapDemo") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(BuildConfig.DEBUG && BuildConfig.SEARCH_INDEXED && BuildConfig.USE_EMULATOR != "true")
        check(context.packageName == "com.example.booking_app.adminlocal" && FirebaseApp.getApps(context).isEmpty())
        val app = FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
            .setProjectId("demo-smashnow").setApplicationId("1:123456:android:021abcde")
            .setApiKey("demo-only-key").build())
        val auth = FirebaseAuth.getInstance(app)
        auth.useEmulator("127.0.0.1", 18745)
        // The isolated debug package can retain a previous demo login across APK upgrades.
        auth.signOut()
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
                // Copy only the test window. Venue thumbnails can be hardware bitmaps.
                val copied = CompletableFuture<Bitmap>()
                scenario.onActivity { host ->
                    val root = host.window.decorView
                    root.postOnAnimation {
                        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                        PixelCopy.request(host.window, bitmap, { result ->
                            if (result == PixelCopy.SUCCESS) copied.complete(bitmap)
                            else {
                                bitmap.recycle()
                                copied.completeExceptionally(IllegalStateException("PixelCopy $label failed: $result"))
                            }
                        }, Handler(Looper.getMainLooper()))
                    }
                }
                val bitmap = copied.get(5, TimeUnit.SECONDS)
                try {
                    java.io.File(context.cacheDir, "map-$label.png").outputStream().use {
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                } finally {
                    bitmap.recycle()
                }
            }
            val tablet = context.resources.getBoolean(R.bool.search_two_pane)
            val nearby = NearbyDeviceChecks(scenario, ::model, ::map, ::capture, ::awaitView) { granted = it }
            if (emptyArea) {
                check(!tablet)
                nearby.runEmptyArea()
                return@use
            }
            if (listen) {
                awaitView { model(it).state.value.catalogReady && model(it).state.value.complete }
                granted = true
                scenario.onActivity {
                    val vm = model(it)
                    vm.district("tan-binh")
                    vm.amenities(setOf("parking"))
                    vm.sort(com.example.booking_app.feature.search.domain.CourtSearchSort.NEAREST)
                }
                awaitView {
                    val list = it.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.results)
                    val card = list.findViewHolderForAdapterPosition(1)?.itemView
                    model(it).state.value.complete && card?.contentDescription?.contains("550 m") == true
                }
                scenario.onActivity { host ->
                    val list = host.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.results)
                    val card = checkNotNull(list.findViewHolderForAdapterPosition(1)).itemView
                    checkTouchTarget(card)
                    checkTouchTarget(host.findViewById(R.id.sort))
                    checkTouchTarget(host.findViewById(R.id.amenities))
                    val filters = host.findViewById<android.view.ViewGroup>(R.id.filters)
                    (0 until filters.childCount).forEach { checkTouchTarget(filters.getChildAt(it)) }
                    val item = model(host).state.value.venues.first()
                    assertEquals("demo-nu-cuoi", item.id)
                    val label = com.example.booking_app.feature.search.ui.VenueCardFormatter(host, item).description
                    assertEquals(label, card.contentDescription.toString())
                }
                awaitView { !it.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.results).isAnimating }
                waitForListener("list")
                scenario.onActivity { host ->
                    val vm = model(host)
                    vm.showMap(true)
                    vm.locateOnMap()
                }
                awaitView { host ->
                    val view = map(host) ?: return@awaitView false
                    val provider = view.accessibilityNodeProvider ?: return@awaitView false
                    kotlin.math.abs(view.zoomLevelDouble - 15.0) < 0.05 && (1..300).any {
                        provider.createAccessibilityNodeInfo(it)?.contentDescription?.contains("Nụ Cười, 550 m") == true
                    }
                }
                waitForListener("map")
                return@use
            }
            if (InstrumentationRegistry.getArguments().getString("mapCold") == "true") {
                check(!tablet)
                awaitView { model(it).state.value.venues.size >= 20 }
                MapDeviceChecks(scenario, ::model, ::map, ::awaitView).offlineFirstOpen()
                return@use
            }
            awaitView { model(it).state.value.venues.size >= 20 }
            if (!tablet) onView(withId(R.id.mapToggle)).perform(click())
            awaitView { model(it).state.value.complete && (map(it)?.width ?: 0) > 0 }
            val checks = MapDeviceChecks(scenario, ::model, ::map, ::awaitView)
            if (InstrumentationRegistry.getArguments().getString("audit") == "true") {
                awaitView { host ->
                    val viewport = model(host).map.value.viewport ?: return@awaitView false
                    kotlin.math.abs(viewport.zoom - 12.0) < 0.05 &&
                        CourtMap.meters(viewport.center, CourtMap.DEFAULT_CENTER) < 100
                }
                onView(withId(R.id.mapStatusText)).check(matches(isDisplayed()))
                    .check(matches(withText(R.string.map_no_location)))
            }
            if (tablet) capture("T1")
            else scenario.onActivity { host ->
                checkTouchTarget(host.findViewById(R.id.mapToggle))
                checkTouchTarget(host.findViewById(R.id.myLocation))
                checkTouchTarget(host.findViewById(R.id.mapFilters))
            }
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
            if (InstrumentationRegistry.getArguments().getString("cluster") == "true") {
                waitForListener("cluster")
                awaitView { (map(it)?.zoomLevelDouble ?: 0.0) > 12.5 }
                return@use
            }
            checks.expandCluster()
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
            if (InstrumentationRegistry.getArguments().getString("mapSystem") == "true") {
                check(!tablet)
                checks.systemOnAvd()
                checks.locationOff { disabledLocation = com.example.booking_app.core.location.AndroidLocationProvider(context) }
                return@use
            }
            if (!tablet) nearby.run()
            if (InstrumentationRegistry.getArguments().getString("audit") == "true") {
                checks.exercise(tablet)
            }
        }
    }
}
