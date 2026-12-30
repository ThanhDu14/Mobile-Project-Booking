package com.example.booking_app.feature.search.fixtures

import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.feature.search.domain.CourtSearchCriteria
import com.example.booking_app.feature.search.domain.OccupiedSlot
import com.example.booking_app.feature.search.domain.model.LatLng
import kotlinx.serialization.json.*
import java.io.File

internal object MapFixtures {
    val p1 = LatLng(10.7990, 106.6480)
    val p2 = LatLng(10.7769, 106.7009)
    val p3 = LatLng(10.7735, 106.6670)
    fun rows(file: String) = Json.parseToJsonElement(File("../scripts/seed/$file.json").readText())
        .jsonObject.getValue("venues").jsonArray.map { it.jsonObject }
        .filterNot { it.getValue("id").jsonPrimitive.content.startsWith("demo-virtual-") }
    val venues = rows("venues") + rows("map-demo")
    val window = checkNotNull(BookingSearchWindow.parse("20261227", "1900", "2100"))
    val criteria = listOf(
        CourtSearchCriteria(), CourtSearchCriteria(keyword = "cau long"),
        CourtSearchCriteria(districtId = "q10"), CourtSearchCriteria(priceMax = 100000),
        CourtSearchCriteria(amenityIds = setOf("parking")), CourtSearchCriteria(window = window),
        CourtSearchCriteria(window = window, priceMax = 100000),
        CourtSearchCriteria("cau long", "q10", priceMax = 100000, amenityIds = setOf("parking"), window = window),
    )
    val occupied = listOf("mapdemo-q10-1", "mapdemo-q3-1", "demo-k3").associateWith { id ->
        venues.single { it.getValue("id").jsonPrimitive.content == id }.getValue("courts").jsonArray.indices.map {
            OccupiedSlot("court-" + (it + 1).toString().padStart(2, '0'), window.start, "BOOKED", null)
        }
    }
}
