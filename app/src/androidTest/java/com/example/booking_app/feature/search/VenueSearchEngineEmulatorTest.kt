package com.example.booking_app.feature.search

import android.util.Base64
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.BuildConfig
import com.example.booking_app.core.catalog.FirestoreCatalogDataSource
import com.example.booking_app.core.catalog.FirestoreCatalogRepository
import com.example.booking_app.core.media.PhotoUrlResolver
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.util.SystemAppClock
import com.example.booking_app.feature.search.data.FirestoreCourtSearchRepository
import com.example.booking_app.feature.search.domain.CourtSearchCriteria
import com.example.booking_app.feature.search.domain.CourtSearchSort
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.GeoPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class VenueSearchEngineEmulatorTest {
    @Test fun orderedSearchExamples() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("searchDemo") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(BuildConfig.DEBUG && BuildConfig.SEARCH_INDEXED && context.packageName == "com.example.booking_app.adminlocal")
        val expected = JSONArray(String(Base64.decode(args.getString("expected"), Base64.DEFAULT), Charsets.UTF_8))
        assertEquals(12, expected.length())
        val tomorrow = LocalDate.parse(args.getString("today"), DateTimeFormatter.BASIC_ISO_DATE)
            .plusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE)
        val app = FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
            .setProjectId("demo-smashnow").setApplicationId("1:123456:android:abcd1234")
            .setApiKey("demo-only-key").build(), "search-demo")
        val db = FirebaseFirestore.getInstance(app)
        db.useEmulator("127.0.0.1", 18744)
        val repo = FirestoreCourtSearchRepository(db, FirestoreCatalogRepository(FirestoreCatalogDataSource(db)),
            PhotoUrlResolver("http://127.0.0.1"), SystemAppClock())
        try {
            withTimeout(120_000) {
                if (args.getString("stress") == "true") {
                    val longName = CourtSearchCriteria(keyword = "Victory", districtId = "q10")
                    assertNull(repo.count(longName))
                    for (sort in listOf(CourtSearchSort.RATING, CourtSearchSort.PRICE_ASC, CourtSearchSort.NEAREST)) {
                        val page = repo.search(longName.copy(sort = sort), GeoPoint(10.77, 106.66)).first { it.complete }
                        assertEquals(listOf("demo020-long-victory"), page.venues.map { it.id })
                        assertFalse(page.capped)
                    }
                    val selected = CourtSearchCriteria(keyword = "stress", sort = CourtSearchSort.NEAREST)
                    val capped = repo.search(selected, GeoPoint(10.77, 106.66)).first { it.complete }
                    assertTrue(capped.capped)
                    assertNull(capped.totalCount)
                    assertEquals(150, capped.venues.map { it.id }.distinct().size)
                    val all = repo.search(selected.copy(sort = CourtSearchSort.RATING), null).first { it.complete }
                    assertFalse(all.capped)
                    assertEquals(151, all.venues.map { it.id }.distinct().size)
                    return@withTimeout
                }
                for (i in 0 until expected.length()) {
                    val row = expected.getJSONObject(i)
                    val c = row.getJSONObject("criteria")
                    val amenities = c.optJSONArray("amenityIds") ?: JSONArray()
                    val criteria = CourtSearchCriteria(
                        keyword = c.optString("keyword"),
                        districtId = c.optString("districtId").takeIf { it.isNotEmpty() },
                        priceMin = if (c.has("priceMin")) c.getLong("priceMin") else null,
                        priceMax = if (c.has("priceMax")) c.getLong("priceMax") else null,
                        amenityIds = (0 until amenities.length()).map { amenities.getString(it) }.toSet(),
                        sort = CourtSearchSort.valueOf(c.optString("sort", "RATING")),
                        window = if (c.has("date")) requireNotNull(BookingSearchWindow.parse(
                            tomorrow, c.getString("startTime"), c.getString("endTime"))) else null,
                    )
                    val page = repo.search(criteria, null).first { it.complete }
                    val ids = row.getJSONArray("venueIds")
                    assertEquals("Case ${i + 1}", (0 until ids.length()).map { ids.getString(it) }, page.venues.map { it.id })
                    assertFalse(page.capped || page.isFromCache)
                    if (criteria.window != null) {
                        assertTrue(page.venues.all { (it.freeCourts ?: 0) > 0 })
                        assertEquals(null, page.totalCount)
                    }
                    if (i == 6) assertEquals(2, page.venues.single { it.id == "demo020-04" }.freeCourts)
                    if (i == 2) assertEquals(ids.length(), repo.count(criteria))
                    if (i == 7) assertNull(repo.count(criteria))
                }
                val nearest = repo.search(CourtSearchCriteria(sort = CourtSearchSort.NEAREST), GeoPoint(10.77, 106.66))
                    .first { it.complete }
                assertEquals(27, nearest.totalCount)
                assertEquals("demo020-00", nearest.venues.first().id)
                assertTrue(nearest.venues.all { it.distanceMeters != null })
            }
        } finally {
            app.delete()
        }
    }
}
