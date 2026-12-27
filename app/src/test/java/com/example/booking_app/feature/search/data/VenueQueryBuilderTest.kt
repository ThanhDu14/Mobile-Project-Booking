package com.example.booking_app.feature.search.data

import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.text.KeywordGenerator
import com.example.booking_app.feature.search.domain.matchesVenueName
import kotlinx.coroutines.test.runTest
import com.example.booking_app.feature.search.domain.CourtSearchCriteria
import com.example.booking_app.feature.search.domain.CourtSearchSort
import com.google.firebase.firestore.Query
import io.mockk.*
import org.junit.Assert.*
import org.junit.Test

class VenueQueryBuilderTest {
    @Test fun ratingQueryCoversAllEightIndexes() {
        for (mask in 0..7) {
            val filters = CourtSearchCriteria(
                keyword = if (mask and 1 != 0) "hòa bình" else "",
                districtId = "q10".takeIf { mask and 2 != 0 },
                priceMin = 50000L.takeIf { mask and 4 != 0 },
                priceMax = 100000L.takeIf { mask and 4 != 0 },
            )
            val query = mockk<Query>()
            every { query.whereEqualTo(any<String>(), any()) } returns query
            every { query.whereArrayContainsAny(any<String>(), any()) } returns query
            every { query.whereGreaterThanOrEqualTo(any<String>(), any()) } returns query
            every { query.whereLessThanOrEqualTo(any<String>(), any()) } returns query
            every { query.orderBy(any<String>(), any()) } returns query
            every { query.orderBy(any<String>()) } returns query
            val plan = VenueQueryBuilder(filters, overflowIndexed = true)
            plan.query(query)
            assertEquals(25L, plan.limit)
            assertFalse(plan.localSort)
            verifyOrder {
                query.whereEqualTo("status", "ACTIVE")
                if (mask and 2 != 0) query.whereEqualTo("districtId", "q10")
                if (mask and 1 != 0) query.whereArrayContainsAny("nameKeywords", listOf("binh", "~"))
                if (mask and 4 != 0) {
                    query.whereGreaterThanOrEqualTo("minPricePerHour", 50000L)
                    query.whereLessThanOrEqualTo("minPricePerHour", 100000L)
                }
                query.orderBy("ratingAvg", Query.Direction.DESCENDING)
                query.orderBy("ratingCount", Query.Direction.DESCENDING)
                if (mask and 4 != 0) query.orderBy("minPricePerHour")
            }
            confirmVerified(query)
        }
    }

    private val longName = "Badminton International Celebration Championship Recreation Sports Victory"

    @Test fun truncatedNamesSurviveIndexedSearchAndStillRequireAllWords() {
        val keys = KeywordGenerator.generate(longName)
        assertEquals(60, keys.size)
        assertEquals("~", keys.last())
        assertEquals("victor", KeywordGenerator.generate(longName.dropLast(1)).last())
        for (overflow in listOf(false, true)) {
            val criteria = CourtSearchCriteria(keyword = "sports Victory", districtId = "q10")
            val plan = VenueQueryBuilder(criteria, overflowIndexed = overflow)
            val query = mockk<Query>()
            every { query.whereEqualTo(any<String>(), any()) } returns query
            every { query.orderBy(any<String>(), any()) } returns query
            every { query.whereArrayContainsAny(any<String>(), any()) } returns query
            plan.query(query)
            verify(exactly = 1) { query.whereEqualTo("districtId", "q10") }
            verify(exactly = if (overflow) 1 else 0) {
                query.whereArrayContainsAny("nameKeywords", listOf("victory", "~"))
            }
            assertTrue(plan.matchesName(longName))
            assertTrue(matchesVenueName(criteria.keyword, longName))
            assertFalse(plan.matchesName(longName.replace("Sports", "Racing")))
            assertFalse(plan.matchesName(longName.dropLast(1)))
            assertFalse(VenueQueryBuilder(criteria.copy(keyword = "victory"), overflow).countable)
        }
    }

    @Test fun localSortCapsMatchesAfterSkippingUnrelatedOverflowPages() = runTest {
        val plan = VenueQueryBuilder(CourtSearchCriteria(keyword = "victory", sort = CourtSearchSort.NEAREST))
        val cursors = mutableListOf<Int?>()
        val result = matchingNameCandidates(3, { cursor: Int? ->
            cursors.add(cursor)
            ((cursor ?: 0) + 1..12).take(3)
        }) { plan.matchesName(if (it in 5..9) longName else "Other") }
        assertEquals(listOf(5, 6, 7), result)
        assertEquals(listOf(null, 3, 6), cursors)
    }

    @Test fun pricePhasesCountAndNearest() {
        val c = CourtSearchCriteria(sort = CourtSearchSort.PRICE_ASC)
        val plan = VenueQueryBuilder(c)
        assertTrue(plan.includeUnpriced)
        assertEquals(0L, plan.minimum)
        assertTrue(plan.countable)
        assertFalse(VenueQueryBuilder(c.copy(priceMax = 80000)).includeUnpriced)
        assertEquals(60000L, VenueQueryBuilder(c.copy(priceMin = 60000)).minimum)
        val window = requireNotNull(BookingSearchWindow.parse("20261227", "1900", "2100"))
        for (local in listOf(c.copy(window = window), c.copy(sort = CourtSearchSort.NEAREST))) {
            assertTrue(VenueQueryBuilder(local).localSort)
            assertEquals(151L, VenueQueryBuilder(local).limit)
        }
        assertFalse(VenueQueryBuilder(c.copy(keyword = "a b")).countable)
        assertFalse(VenueQueryBuilder(c.copy(keyword = "hoa binh")).countable)
        assertFalse(VenueQueryBuilder(c.copy(window = window)).countable)
    }
}
