package com.example.booking_app.feature.search.data

import com.example.booking_app.core.text.KeywordQuery
import com.example.booking_app.feature.search.domain.CourtSearchCriteria
import com.example.booking_app.feature.search.domain.CourtSearchSort
import com.google.firebase.firestore.Query

/** V1–V12. Apply limit after building predicates so the same query can be counted. */
internal class VenueQueryBuilder(val criteria: CourtSearchCriteria) {
    private val keyword = KeywordQuery.parse(criteria.keyword)
    val token = keyword?.serverToken
    val district = criteria.districtId
    val localSort = criteria.sort == CourtSearchSort.NEAREST ||
        (criteria.sort == CourtSearchSort.PRICE_ASC && criteria.window != null)
    val byPrice = !localSort && criteria.sort == CourtSearchSort.PRICE_ASC
    val includeUnpriced = byPrice && criteria.priceMin == null && criteria.priceMax == null
    val limit = if (localSort) 151L else 25L
    val minimum = if (criteria.window == null) criteria.priceMin ?: if (byPrice) 0L else null else null
    val maximum = criteria.priceMax.takeUnless { criteria.window != null && criteria.totalBudget }
    val countable = criteria.window == null && criteria.amenityIds.isEmpty() &&
        (keyword == null || keyword.tokens.singleOrNull() == token && token != null)

    fun query(venues: Query, unpriced: Boolean = false): Query {
        require(!unpriced || includeUnpriced)
        var q = venues.whereEqualTo("status", "ACTIVE")
        if (district != null) q = q.whereEqualTo("districtId", district)
        if (token != null) q = q.whereArrayContains("nameKeywords", token)
        if (unpriced) q = q.whereEqualTo("minPricePerHour", null)
        else {
            if (minimum != null) q = q.whereGreaterThanOrEqualTo("minPricePerHour", minimum)
            if (maximum != null) q = q.whereLessThanOrEqualTo("minPricePerHour", maximum)
            if (byPrice) return q.orderBy("minPricePerHour")
        }
        q = q.orderBy("ratingAvg", Query.Direction.DESCENDING).orderBy("ratingCount", Query.Direction.DESCENDING)
        return if (!unpriced && (minimum != null || maximum != null)) q.orderBy("minPricePerHour") else q
    }
}
