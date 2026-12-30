package com.example.booking_app.feature.search.data

import com.example.booking_app.feature.search.domain.CourtSearchSort
import com.example.booking_app.feature.search.domain.VenueOrder
import com.example.booking_app.feature.search.domain.model.HomeVenue

internal object ResultSorter {
    fun order(sort: CourtSearchSort, total: Boolean = false): Comparator<HomeVenue> = when (sort) {
        CourtSearchSort.RATING -> VenueOrder.byRating
        CourtSearchSort.PRICE_ASC -> compareBy<HomeVenue> {
            if (total) it.windowTotal ?: Long.MAX_VALUE
            else it.windowPricePerHour ?: it.minPricePerHour ?: Long.MAX_VALUE
        }.then(VenueOrder.byRating)
        CourtSearchSort.NEAREST -> compareBy<HomeVenue> {
            it.distanceMeters ?: Double.POSITIVE_INFINITY
        }.then(VenueOrder.byRating)
    }
}
