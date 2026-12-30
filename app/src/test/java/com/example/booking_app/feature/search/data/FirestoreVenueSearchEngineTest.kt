package com.example.booking_app.feature.search.data

import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.feature.search.domain.*
import com.example.booking_app.feature.search.domain.model.HomeVenue
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class FirestoreVenueSearchEngineTest {
    private fun venue(n: Int) = HomeVenue("v$n", "Sân $n", null, null, n * 1000L, 4.0, 5)

    @Test fun cursorIsLastReadAndFourBatchesCanYieldAnEmptyPage() = runTest {
        val calls = mutableListOf<Int?>()
        val pages = VenuePages<Int, Int>(false, { cursor, _ ->
            calls.add(cursor)
            ((cursor ?: 0) + 1..130).take(25) to (cursor == 50)
        }, { docs -> docs.filter { it > 100 } })
        assertTrue(pages.nextPage().isEmpty())
        assertTrue(pages.hasMore && pages.fromCache)
        assertEquals(listOf(null, 25, 50, 75), calls)
        assertEquals((101..120).toList(), pages.nextPage())
        assertEquals((121..130).toList(), pages.nextPage())
        assertFalse(pages.hasMore)
        assertEquals(listOf(100, 125), calls.takeLast(2))
    }

    @Test fun consumeLeftoversBeforeReadingMoreAndOnlyThenAppendUnpriced() = runTest {
        val calls = mutableListOf<Boolean>()
        val pages = VenuePages<Int, Int>(true, { cursor, unpriced ->
            calls += unpriced
            (if (unpriced) listOf(40) else ((cursor ?: 0) + 1..39).take(25)) to false
        }, { it })
        assertEquals((1..20).toList(), pages.nextPage())
        assertEquals(listOf(false), calls)
        assertEquals((21..40).toList(), pages.nextPage())
        assertEquals(listOf(false, false, true), calls)
        assertFalse(pages.hasMore)
    }

    @Test fun lazyWindowPagesRespectBoundsTiesAndFourBatchLimit() = runTest {
        val order = ResultSorter.order(CourtSearchSort.PRICE_ASC)
        val all = (1..150).map(::venue)
        var reads = 0
        val priced = all.map { it.copy(windowPricePerHour = it.minPricePerHour) }
        val pages = WindowPricePages(priced.reversed(), { it.minPricePerHour!! }, order) {
            reads += it.size
            it
        }
        assertEquals(priced.take(20), pages.nextPage())
        assertEquals(20, reads)
        val costly = all.mapIndexed { i, v -> v.copy(windowPricePerHour = v.minPricePerHour!! + (i % 9) * 12000) }
        val mixed = WindowPricePages(costly, { it.minPricePerHour!! }, order) { it }
        val results = mutableListOf<HomeVenue>()
        while (mixed.hasMore) results += mixed.nextPage()
        assertEquals(costly.sortedWith(order), results)
        var batches = 0
        val empty = WindowPricePages(all, { 0L }, order) { batches++; emptyList() }
        assertTrue(empty.nextPage().isEmpty())
        assertEquals(4, batches)
        assertTrue(empty.hasMore)
    }

    @Test fun matchingRequiresAllAmenitiesAndACompatiblePriceFloor() {
        val c = CourtSearchCriteria(amenityIds = setOf("parking", "shower"), priceMax = 80000,
            window = requireNotNull(BookingSearchWindow.parse("20261227", "1900", "2100")))
        val both = c.amenityIds.toList()
        assertTrue(c.matchesVenue(venue(80), both))
        assertFalse(c.matchesVenue(venue(81), both))
        assertFalse(c.matchesVenue(venue(80), listOf("parking")))
        assertFalse(c.matchesVenue(venue(80).copy(minPricePerHour = null), both))
        assertTrue(c.copy(priceMin = 70000).matchesVenue(venue(50), both))
    }

    @Test fun sortByDisplayedPriceAndDistanceWithRatingTieBreak() {
        val top = venue(1).copy(ratingAvg = 5.0, distanceMeters = 6.0, windowPricePerHour = 3000)
        val next = venue(2).copy(distanceMeters = 6.0, windowPricePerHour = 2000)
        val near = venue(3).copy(distanceMeters = 1.0, minPricePerHour = null, ratingCount = 0)
        val input = listOf(next, near, top)
        assertEquals(listOf(top, next, near), input.sortedWith(ResultSorter.order(CourtSearchSort.RATING)))
        assertEquals(listOf(next, top, near), input.sortedWith(ResultSorter.order(CourtSearchSort.PRICE_ASC)))
        assertEquals(listOf(near, top, next), input.sortedWith(ResultSorter.order(CourtSearchSort.NEAREST)))
    }

    @Test fun cacheCoalescesReadersAndExpiresAtTenMinutes() = runTest {
        var now = 0L
        var loads = 0
        val cache = VenueStaticCache<Int> { now }
        val results = List(8) { async { cache.get("a") { delay(1); ++loads } } }.awaitAll()
        assertEquals(List(8) { 1 }, results)
        now = 599999
        assertEquals(1, cache.get("a") { ++loads })
        now++
        assertEquals(2, cache.get("a") { ++loads })
        assertTrue(runCatching { cache.get("b") { error("offline") } }.isFailure)
        assertEquals(3, cache.get("b") { ++loads })
    }
}
