package com.example.booking_app.feature.search.domain.usecase

import com.example.booking_app.feature.search.domain.CourtSearchCriteria
import com.example.booking_app.feature.search.domain.CourtSearchRepository
import com.google.firebase.firestore.GeoPoint

class SearchVenues(private val repository: CourtSearchRepository) {
    operator fun invoke(criteria: CourtSearchCriteria, origin: GeoPoint?) = repository.search(criteria, origin)
}
