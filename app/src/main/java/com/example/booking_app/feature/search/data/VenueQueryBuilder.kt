package com.example.booking_app.feature.search.data

import com.example.booking_app.BuildConfig
import com.example.booking_app.core.text.KeywordGenerator
import com.example.booking_app.core.text.KeywordQuery
import com.example.booking_app.core.text.VietnameseNormalizer
import com.example.booking_app.feature.search.domain.CourtSearchCriteria
import com.example.booking_app.feature.search.domain.CourtSearchSort
import com.google.firebase.firestore.Query

/** V1–V12. Apply limit after building predicates so the same query can be counted. */
internal class VenueQueryBuilder(
    val criteria: CourtSearchCriteria,
    overflowIndexed: Boolean = BuildConfig.SEARCH_KEYWORD_OVERFLOW,
) {
    private val keyword = KeywordQuery.parse(criteria.keyword)
    // Old arrays silently dropped the 61st prefix. Until backfill, rely on the
    // remaining indexes and check the full name locally, even for a single word.
    private val token = keyword?.serverToken.takeIf { overflowIndexed }
    val hasKeyword = keyword != null

    fun matchesName(name: String): Boolean =
        keyword?.matches(VietnameseNormalizer.normalize(name).split(' ')) ?: true

    val district = criteria.districtId
    val localSort = criteria.sort == CourtSearchSort.NEAREST ||
        (criteria.sort == CourtSearchSort.PRICE_ASC && criteria.window != null)
    val byPrice = !localSort && criteria.sort == CourtSearchSort.PRICE_ASC
    val includeUnpriced = byPrice && criteria.priceMin == null && criteria.priceMax == null
    val limit = if (localSort) 151L else 25L
    val minimum = if (criteria.window == null) criteria.priceMin ?: if (byPrice) 0L else null else null
    val maximum = criteria.priceMax.takeUnless { criteria.window != null && criteria.totalBudget }
    // Overflow candidates can be false positives, so a server count would overstate matches.
    val countable = criteria.window == null && criteria.amenityIds.isEmpty() && !hasKeyword

    fun query(venues: Query, unpriced: Boolean = false): Query {
        require(!unpriced || includeUnpriced)
        var q = venues.whereEqualTo("status", "ACTIVE")
        if (district != null) q = q.whereEqualTo("districtId", district)
        if (token != null) q = q.whereArrayContainsAny("nameKeywords", listOf(token, KeywordGenerator.OVERFLOW))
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
