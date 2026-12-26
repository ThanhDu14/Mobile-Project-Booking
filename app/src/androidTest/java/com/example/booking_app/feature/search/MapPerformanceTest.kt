package com.example.booking_app.feature.search

import android.os.SystemClock
import android.util.Log
import android.widget.FrameLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.BuildConfig
import com.example.booking_app.core.catalog.FirestoreCatalogDataSource
import com.example.booking_app.core.catalog.FirestoreCatalogRepository
import com.example.booking_app.core.media.PhotoUrlResolver
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.schedule.TimeOfDay
import com.example.booking_app.core.util.SystemAppClock
import com.example.booking_app.feature.booking.BookingTestActivity
import com.example.booking_app.feature.search.data.FirestoreCourtSearchRepository
import com.example.booking_app.feature.search.domain.CourtSearchCriteria
import com.example.booking_app.feature.search.domain.map.CourtMap
import com.example.booking_app.feature.search.domain.map.MapViewport
import com.example.booking_app.feature.search.domain.model.LatLng
import com.example.booking_app.feature.search.ui.map.CourtMapController
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView

/** Disposable LTE AVD only. No adb reverse, no device coordinates and no writes. */
@HiltAndroidTest
class MapPerformanceTest {
    @get:Rule val rule = HiltAndroidRule(this)

    @Test fun sharedSearchToMap() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("mapLte") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(BuildConfig.DEBUG && BuildConfig.SEARCH_INDEXED && context.packageName == "com.example.booking_app.adminlocal")
        check(android.os.Build.HARDWARE in setOf("ranchu", "goldfish"))
        val app = FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
            .setProjectId("demo-smashnow").setApplicationId("1:123456:android:abcd1234")
            .setApiKey("demo-only-key").build(), "map-lte")
        val db = FirebaseFirestore.getInstance(app)
        db.useEmulator("10.0.2.2", 18744)
        val catalog = FirestoreCatalogRepository(FirestoreCatalogDataSource(db))
        val window = BookingSearchWindow(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1), TimeOfDay(1140), TimeOfDay(1260))
        val empty = CourtSearchCriteria()
        val timed = empty.copy(window = window)
        rule.inject()
        ActivityScenario.launch(BookingTestActivity::class.java).use { scenario ->
            lateinit var controller: CourtMapController
            lateinit var map: MapView
            scenario.onActivity { host ->
                val container = FrameLayout(host)
                host.setContentView(container)
                controller = CourtMapController(container, host, object : CourtMapController.Listener {
                    override fun onViewportChanged(viewport: MapViewport, byUser: Boolean) = Unit
                    override fun onMarkerTapped(venueId: String) = Unit
                    override fun onEmptyTapped() = Unit
                    override fun onTilesFailed() = Unit
                })
                map = container.getChildAt(0) as MapView
                map.setUseDataConnection(false)
                controller.restore(null)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            repeat(20) { round ->
                val repo = FirestoreCourtSearchRepository(db, catalog, PhotoUrlResolver("http://127.0.0.1"), SystemAppClock())
                listOf(empty, timed, timed, empty, empty.copy(districtId = "q12"), empty).forEachIndexed { index, criteria ->
                    val center = when (index) {
                        3 -> GeoPoint(10.784, 106.686)
                        4 -> GeoPoint(10.85, 106.65)
                        else -> GeoPoint(10.7735, 106.667)
                    }
                    scenario.onActivity {
                        controller.render(emptyList(), null)
                        map.controller.setZoom(if (index == 4) 11.0 else 13.0)
                        map.controller.setCenter(center)
                    }
                    InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                    Log.d("MapBench", "start $round $index")
                    val start = SystemClock.elapsedRealtime()
                    var first = -1L
                    var size = 0
                    runBlocking {
                        repo.search(criteria, null).collect { page ->
                            scenario.onActivity {
                                if (index == 5) {
                                    size = CourtMap.nearby(page.venues, LatLng(10.799, 106.648)).size
                                } else {
                                    val venues = CourtMap.visible(page.venues, checkNotNull(controller.viewport())).venues
                                    controller.render(venues, null)
                                    size = venues.size
                                }
                                if (first < 0 && size > 0) first = SystemClock.elapsedRealtime() - start
                            }
                        }
                    }
                    check(size > 0)
                    Log.d("MapBench", "end $round $index $first " + (SystemClock.elapsedRealtime() - start))
                }
            }
        }
        app.delete()
    }
}
