package com.example.booking_app.feature.search.data

import com.example.booking_app.core.media.PhotoUrlResolver
import com.example.booking_app.core.pricing.PriceRule
import com.example.booking_app.core.pricing.SlotPricing
import com.example.booking_app.feature.search.domain.hasContinuousCourt
import com.example.booking_app.feature.search.domain.map.CourtMap
import com.example.booking_app.feature.search.domain.map.MapViewport
import com.example.booking_app.feature.search.fixtures.MapFixtures as F
import com.google.firebase.firestore.GeoPoint
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class MapFixtureTest {
    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content
    private val active = F.venues.filter { it["status"]?.jsonPrimitive?.content != "HIDDEN" }
    private val items = active.map { row ->
        val point = row.getValue("location").jsonObject
        val floor = row.getValue("priceRules").jsonArray.minOf { it.jsonObject.text("pricePerHour").toLong() }
        HomeVenueMapper.map(row.text("id"), mapOf("name" to row.text("name"),
            "location" to GeoPoint(point.text("lat").toDouble(), point.text("lng").toDouble()),
            "minPricePerHour" to floor), emptyList(), PhotoUrlResolver("http://127.0.0.1"))
    }

    @Test fun viewportMatchesAllEightListFiltersAndExcludesInvalidCoordinates() {
        assertEquals(26, F.venues.size)
        assertEquals(25, items.size)
        val viewport = MapViewport(11.1, 10.5, 107.0, 106.3, 12.0)
        val days = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        for (c in F.criteria) {
            val results = items.filterIndexed { i, item ->
                val row = active[i]
                val amenities = row["amenityIds"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
                if (c.districtId != null && c.districtId != row.text("districtId")) return@filterIndexed false
                if (!c.matchesVenue(item, amenities)) return@filterIndexed false
                val window = c.window ?: return@filterIndexed true
                val rules = row.getValue("priceRules").jsonArray.mapIndexed { n, value ->
                    val r = value.jsonObject
                    val range = r.text("days").split("-")
                    val iso = (days.indexOf(range.first()) + 1..days.indexOf(range.last()) + 1).toList()
                    PriceRule(n.toString(), iso, r.text("start"), r.text("end"),
                        (r.text("pricePerHour").toLong() + 1999) / 2000 * 2000, "NORMAL")
                }
                val total = SlotPricing.priceForWindow(rules, window.date, window.start, window.end)
                    ?: return@filterIndexed false
                val ids = row.getValue("courts").jsonArray.indices.map { "court-" + (it + 1).toString().padStart(2, '0') }.toSet()
                c.acceptsWindowPrice(SlotPricing.perHour(total, window.start, window.end), total) &&
                    hasContinuousCourt(ids, window, F.occupied[item.id].orEmpty(), 0)
            }
            val shown = CourtMap.visible(results, viewport).venues
            assertEquals(results.filter { it.position != null }, shown)
            assertFalse(shown.any { it.id == "mapdemo-hidden" || it.id == "mapdemo-no-location" })
            if (c.window != null) assertFalse(shown.any { it.id in F.occupied })
            assertTrue(shown.any { it.id == "mapdemo-q10-3" })
        }
    }

    @Test fun nearbyUsesEntireResultNotJustFirstPage() {
        val seed = items.take(10)
        assertTrue(CourtMap.nearby(seed, F.p2).isEmpty())
        assertEquals("demo-nu-cuoi", CourtMap.nearby(seed, F.p1).first().id)
        assertEquals(8, CourtMap.nearby(items, F.p3, 300.0).size)
        val nearby = CourtMap.nearby(items, F.p2)
        assertEquals(10, nearby.size)
        assertTrue(nearby.zipWithNext().all { (a,b) -> a.distanceMeters!! <= b.distanceMeters!! })
        assertTrue(nearby.any { it.id == "mapdemo-q3-3" })
    }
}
