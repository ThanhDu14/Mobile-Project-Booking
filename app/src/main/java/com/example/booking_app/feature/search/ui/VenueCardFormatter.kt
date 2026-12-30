package com.example.booking_app.feature.search.ui

import android.content.Context
import com.example.booking_app.R
import com.example.booking_app.core.location.DistanceFormatter
import com.example.booking_app.feature.search.domain.model.HomeVenue

internal class VenueCardFormatter(context: Context, item: HomeVenue, showFree: Boolean = false) {
    val distance = item.distanceMeters?.let(DistanceFormatter::format)
    val location = item.districtName?.let { district ->
        distance?.let { context.getString(R.string.search_result_distance, district, it) } ?: district
    } ?: distance
    val price = HomeFormat.price(context, item) + if (showFree && item.freeCourts != null) {
        "\n" + context.getString(R.string.search_free_courts, item.freeCourts)
    } else ""
    val rating = HomeFormat.rating(context, item)
    val description = location?.let {
        context.getString(R.string.search_card_description, item.name, it, price, rating)
    } ?: context.getString(R.string.search_card_description_no_district, item.name, price, rating)
}
