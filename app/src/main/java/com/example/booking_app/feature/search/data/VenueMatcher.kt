package com.example.booking_app.feature.search.data

import com.example.booking_app.feature.search.domain.CourtSearchCriteria
import com.example.booking_app.feature.search.domain.matchesVenueName
import com.example.booking_app.feature.search.domain.model.HomeVenue

internal fun CourtSearchCriteria.matchesVenue(venue: HomeVenue, amenities: List<String>): Boolean {
    if (!matchesVenueName(keyword, venue.name) || !amenities.containsAll(amenityIds)) return false
    val minimum = venue.minPricePerHour
    if (window == null) return acceptsPrice(minimum)
    if (priceMin == null && priceMax == null) return true
    // A short session's total can be lower than its hourly rate.
    return minimum != null && (totalBudget || priceMax == null || minimum <= priceMax)
}
