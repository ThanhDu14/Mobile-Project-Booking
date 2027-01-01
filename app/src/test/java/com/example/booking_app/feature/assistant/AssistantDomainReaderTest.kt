package com.example.booking_app.feature.assistant

import com.example.booking_app.core.assistant.*
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.pricing.PriceRule
import com.example.booking_app.core.pricing.SlotPricing
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.assistant.data.DomainAssistantReader
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.booking_management.domain.BookingManagementRepository
import com.example.booking_app.feature.booking_management.domain.BookingRangePage
import com.example.booking_app.feature.courtdetail.domain.VenueDetailRepository
import com.example.booking_app.feature.courtdetail.domain.model.VenueAvailability
import com.example.booking_app.feature.search.domain.*
import com.example.booking_app.feature.search.domain.model.HomeVenue
import io.mockk.*
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class AssistantDomainReaderTest {
    private val search = mockk<CourtSearchRepository>()
    private val bookings = mockk<BookingManagementRepository>()
    private val venues = mockk<VenueDetailRepository>()
    private val session = mockk<SessionManager> { every { currentUid() } returns "a" }
    private val clock = mockk<AppClock> { every { now() } returns 1_796_440_000_000L }
    private fun reader() = DomainAssistantReader(search, bookings, venues, session, clock, mockk(), mockk())
    @Test fun `hourly operator results match 020 before limiting cards`() = runTest {
        val prices = listOf(99999L, 100000L, 100001L, null)
        val rows = mapOf("dưới" to listOf("v0"), "tối đa" to listOf("v0", "v1"),
            "trên" to listOf("v2"), "từ" to listOf("v1", "v2"))
        every { search.search(any(), null) } answers {
            val criteria = firstArg<CourtSearchCriteria>()
            val available = prices.mapIndexedNotNull { index, price ->
                if (criteria.acceptsPrice(price)) HomeVenue("v$index", "Cơ sở $index", "Quận 1", null, price!!, 4.0, 1) else null
            }
            flowOf(CourtSearchPage(available, complete = true, capped = false))
        }
        for ((operator, ids) in rows) {
            val parsed = requireNotNull(AssistantLocalSearch.parse("Sân $operator 100k/giờ"))
            val result = reader().search(AssistantPatch(priceMin = parsed.min, priceMax = parsed.max, priceUnit = AssistantPriceUnit.HOUR))
            assertEquals(operator, ids, result.cards.map { it.action?.venueId })
        }
        val incomplete = reader().search(AssistantPatch(date = "2026-12-20", startTime = "1800"))
        assertTrue(incomplete.cards.isEmpty())
        assertTrue(incomplete.text.contains("giờ"))
        verify(exactly = 4) { search.search(any(), null) }
    }

    @Test fun recurringIsVenueOnlyAndRequiresFreshUnambiguousSupport() = runTest {
        val repository = mockk<com.example.booking_app.feature.booking.domain.repository.RecurringBookingRepository>()
        val reader = DomainAssistantReader(search, bookings, venues, session, clock, repository, mockk())
        val venue = HomeVenue("v1", "CLB A", "Q1", null, 100000, 4.0, 1)
        val page = CourtSearchPage(listOf(venue), complete = true, capped = false)
        every { search.search(match { it.window == null && it.requestedCourt == null }, null) } returns flowOf(page)
        coEvery { venues.fetchStatusFromServer("v1") } returns VenueAvailability.ACTIVE
        val criteria = AssistantPatch(venueQuery = "CLB A", bookingMode = AssistantBookingMode.RECURRING,
            date = "2020-02-02", startTime = "1700", endTime = "1800", courtLabel = "Sân 1")
        coEvery { repository.isRecurringAccepted("v1", true) } returns Result.success(true)
        val action = requireNotNull(reader.search(criteria).cards.single().action)
        assertEquals(AssistantActionKind.OPEN_RECURRING_BOOKING, action.kind)
        assertEquals("v1", action.venueId)
        assertNull(action.date)
        assertNull(action.courtId)
        coEvery { repository.isRecurringAccepted("v1", true) } returns Result.success(false)
        assertFalse(reader.validateAction(action))
        assertNull(reader.search(criteria).cards.single().action)
        coEvery { repository.isRecurringAccepted("v1", true) } throws java.io.IOException()
        assertNull(reader.search(criteria).cards.single().action)
        coEvery { repository.isRecurringAccepted("v1", true) } returns Result.success(true)
        every { search.search(any(), null) } returns flowOf(page.copy(venues = listOf(venue, venue.copy(id = "v2"))))
        assertTrue(reader.search(criteria).cards.all { it.action == null })
    }

    @Test fun verifiedWindowAppearsOnCardAndMatchesNavigation() = runTest {
        val patch = AssistantPatch(date = "2026-12-19", startTime = "1930", endTime = "2100")
        val window = requireNotNull(com.example.booking_app.core.schedule.BookingSearchWindow.parse("20261219", "1930", "2100"))
        val venue = HomeVenue("v1", "A", "Quận 12", null, 40000, 4.0, 1, windowPricePerHour = 100000, window = window)
        every { search.search(match { it.window == window }, null) } returns
            flowOf(CourtSearchPage(listOf(venue, venue.copy(id = "v2", window = null)), complete = true, capped = false))
        val result = reader().search(patch)
        val card = result.cards.single()
        assertTrue(result.text.contains("19/12"))
        assertTrue(result.text.contains("19:30–21:00"))
        assertEquals("20261219", card.action?.date)
        assertEquals("1930", card.action?.startTime)
        assertEquals("2100", card.action?.endTime)
        assertEquals(100000L, card.hourlyPrice)
    }

    @Test fun `nearest hands location to native search only on click`() = runTest {
        val result = reader().search(AssistantPatch(sort = "NEAREST"))
        assertEquals(AssistantActionKind.OPEN_SEARCH, result.actions.single().kind)
        assertTrue(result.actions.single().nearest)
        assertTrue(result.cards.isEmpty())
        verify(exactly = 0) { search.search(any(), any()) }
    }

    @Test fun `pick from remaining district candidates and never fabricate an empty result`() = runTest {
        every { search.search(match { it.districtId == "tb" }, null) } returns flowOf(CourtSearchPage(listOf(
            HomeVenue("v1", "A", "Tân Bình", null, 40000, 4.0, 3),
            HomeVenue("v2", "B", "Tân Bình", null, 60000, 4.5, 5)
        ), complete = true, capped = false))
        val area = AssistantPatch(districtId = "tb")
        val options = AssistantSearchOptions(excludeVenueIds = setOf("v1"), randomPick = true)
        val picked = reader().search(area, options)
        assertEquals("v2", picked.cards.single().action?.venueId)
        assertTrue(picked.actions.isEmpty())
        val empty = reader().search(area, options.copy(excludeVenueIds = setOf("v1", "v2")))
        assertTrue(empty.cards.isEmpty())
        assertTrue(empty.text.contains("Chưa có"))
    }

    @Test fun `public results are bounded and total budget is never treated as hourly price`() = runTest {
        val result = reader().search(AssistantPatch(priceMax = 100000, priceUnit = AssistantPriceUnit.TOTAL))
        assertTrue(result.cards.isEmpty()); assertTrue(result.text.contains("tổng"))
        verify(exactly = 0) { search.search(any(), any()) }
        every { search.search(any(), null) } returns flowOf(CourtSearchPage((1..8).map {
            HomeVenue("v$it", "Cơ sở $it", "Quận 1", null, 100000, 4.5, 10)
        }, complete = true, capped = true))
        val loaded = reader().search(AssistantPatch(venueQuery = "Cơ sở"))
        assertEquals(3, loaded.cards.size); assertFalse(loaded.complete)
        assertEquals(AssistantActionKind.OPEN_VENUE, loaded.cards.first().action?.kind)
        assertNotNull(loaded.checkedAtMillis)
    }
    @Test fun `recommend one real venue without filters and explain the basis without claiming availability`() = runTest {
        every { search.search(any(), null) } returns flowOf(CourtSearchPage(listOf(
            HomeVenue("v1", "Cơ sở đã gợi ý", "Quận 12", null, 80000, 4.9, 20),
            HomeVenue("v2", "Cơ sở phù hợp", "Quận 12", null, 90000, 4.7, 8)
        ), complete = true, capped = false))
        val result = reader().search(AssistantPatch(), AssistantSearchOptions(limit = 1, excludeVenueIds = setOf("v1")))
        assertEquals(1, result.cards.size)
        assertEquals("v2", result.cards.single().action?.venueId)
        assertTrue(result.cards.single().detail.contains("4,7"))
        assertTrue(result.text.contains("đánh giá cao"))
        assertFalse(result.text.contains("còn trống"))
        verify { search.search(match { it.boundedCandidates }, null) }
    }
    @Test fun `booking summary only reports the loaded scope and foreign booking is never opened`() = runTest {
        coEvery { bookings.getRangePage(any(), any()) } returns BookingRangePage(emptyList(), "next")
        val result = reader().myBookings("THIS_WEEK")
        assertFalse(result.complete); assertTrue(result.text.contains("phần đã tải"))
        coEvery { bookings.getBookingFromServer("foreign") } returns null
        assertFalse(reader().validateAction(AssistantAction(AssistantActionKind.OPEN_BOOKING_DETAIL, bookingId = "foreign")))
    }
    @Test fun `hidden venue cannot open and unknown model destination is rejected`() = runTest {
        coEvery { venues.fetchStatusFromServer("hidden") } returns VenueAvailability.SUSPENDED
        assertFalse(reader().validateAction(AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = "hidden")))
        assertFalse(reader().validateAction(AssistantAction(AssistantActionKind.OPEN_GUIDE, guideTopic = "unknown")))
    }
    @Test fun `price operators respect the hourly boundaries of manual search`() = runTest {
        val prices = listOf(99999L, 100000L, 100001L, null)
        for ((op, expected) in mapOf("dưới" to listOf(0), "tối đa" to listOf(0, 1), "trên" to listOf(2), "từ" to listOf(1, 2))) {
            val local = AssistantLocalSearch.parse("Tìm sân Quận 12 $op 100k/giờ")!!
            every { search.search(any(), null) } answers {
                val criteria = firstArg<CourtSearchCriteria>()
                assertEquals("q12", criteria.districtId)
                val venues = prices.mapIndexedNotNull { index, price ->
                    if (!criteria.acceptsPrice(price)) null else HomeVenue("v$index", "Sân $index", "Quận 12", null, price, 4.5, 10)
                }
                flowOf(CourtSearchPage(venues, complete = true, capped = false))
            }
            val result = reader().search(AssistantPatch(districtId = "q12", priceMin = local.min, priceMax = local.max, priceUnit = AssistantPriceUnit.HOUR))
            assertEquals(op, expected.map { "v$it" }, result.cards.map { it.action?.venueId })
        }
    }

    @Test fun `zero bound, invalid range and reader errors are never disguised as empty`() = runTest {
        every { search.search(any(), null) } returns flowOf(CourtSearchPage(emptyList(), complete = true, capped = false))
        val zero = AssistantLocalSearch.parse("Tìm sân dưới 0k/h")!!
        assertTrue(zero.emptyRange)
        val overflow = AssistantLocalSearch.parse("Sân trên 1000000000đ/h")!!
        assertTrue(overflow.emptyRange)
        every { search.search(any(), null) } throws IllegalStateException("network down")
        assertTrue(runCatching { reader().search(AssistantPatch(districtId = "q12")) }.isFailure)
        coEvery { bookings.getRangePage(any(), any()) } throws IllegalStateException("offline")
        assertTrue(runCatching { reader().myBookings("TODAY") }.isFailure)
    }

    @Test fun totalBudgetUsesTwoHourCourtQuoteBeforeDiscountOrDepositAndWaitsForCompletePage() = runTest {
        val window = requireNotNull(BookingSearchWindow.parse("20261219", "1800", "2000"))
        val patch = AssistantPatch(date = "2026-12-19", startTime = "1800", endTime = "2000",
            districtId = "q10", priceUnit = AssistantPriceUnit.TOTAL, priceMax = 149000L)
        val days = (1..7).toList()
        fun quote(peak: Long) = requireNotNull(SlotPricing.priceForWindow(listOf(
            PriceRule("early", days, "1800", "1900", 60000L, "NORMAL"),
            PriceRule("late", days, "1900", "2000", peak, "PEAK")
        ), window.date, window.start, window.end))
        val expensive = HomeVenue("a", "Sân A", "Quận 10", null, 45000, 4.0, 1,
            windowPricePerHour = 75000, window = window, windowTotal = quote(90000L))
        val exact = expensive.copy(id = "b", name = "Sân B", windowTotal = quote(89000L))
        assertEquals(150000L, expensive.windowTotal)
        // A 30% deposit or a 10k voucher would fit. Neither changes the original court price.
        assertTrue(quote(90000L) * 30 / 100 < patch.priceMax!!)
        assertTrue(quote(90000L) - 10000 < patch.priceMax!!)
        every { search.search(match { it.window == window && it.districtId == "q10" &&
            it.totalBudget && it.priceMax == 149000L }, null) } returns flowOf(
            CourtSearchPage(emptyList(), false, false),
            CourtSearchPage(listOf(expensive, exact), true, false)
        )
        val result = reader().search(patch)
        assertEquals("b", result.cards.single().action?.venueId)
        assertTrue(result.cards.single().detail.contains(AssistantDisplay.money(149000)))
        every { search.search(any(), null) } returns flowOf(CourtSearchPage(listOf(expensive), true, false))
        val empty = reader().search(patch)
        assertTrue(empty.complete && empty.cards.isEmpty())
        assertTrue(empty.text.contains("bỏ lọc giá"))
        verify(exactly = 2) { search.search(any(), null) }
        verify(exactly = 0) { search.search(match { it.priceMax == null || it.districtId == null }, null) }
    }

    @Test fun totalsComeFromActualSlotsAndRatingCanStopBeforeTheNextBatch() = runTest {
        val patch = AssistantPatch(date = "2026-12-19", startTime = "1930", endTime = "2100",
            priceUnit = AssistantPriceUnit.TOTAL, priceMax = 199999L)
        val window = requireNotNull(com.example.booking_app.core.schedule.BookingSearchWindow.parse("20261219", "1930", "2100"))
        val venue = HomeVenue("ok", "A", "Quận 12", null, 40000, 4.0, 1,
            windowPricePerHour = 120000, window = window, windowTotal = 180000)
        var batches = 0
        every { search.search(any(), null) } answers {
            val criteria = firstArg<CourtSearchCriteria>()
            assertTrue(criteria.totalBudget)
            assertFalse(criteria.acceptsWindowPrice(133333, 200000))
            assertTrue(criteria.acceptsWindowPrice(133332, 199999))
            kotlinx.coroutines.flow.flow {
                batches++
                emit(CourtSearchPage(listOf(venue.copy(id = "over", windowTotal = 200000),
                    venue.copy(id = "unknown", windowTotal = null), venue), false, false))
                batches++
                emit(CourtSearchPage(listOf(venue.copy(id = "cheap", windowTotal = 150000)), true, false))
            }
        }
        val result = reader().search(patch, AssistantSearchOptions(1))
        assertEquals("ok", result.cards.single().action?.venueId)
        assertTrue(result.cards.single().detail.contains(AssistantDisplay.money(180000)))
        assertFalse(result.complete)
        assertEquals(1, batches)
        val cheapest = reader().search(patch.copy(sort = "PRICE_ASC"), AssistantSearchOptions(1))
        assertEquals("cheap", cheapest.cards.single().action?.venueId)
        assertEquals(3, batches)
    }

    @Test fun nearbyWithBudgetKeepsStrictLimitAndDoesNotClaimDistance() = runTest {
        every { search.search(match { it.priceMax == 79999L && it.sort == CourtSearchSort.RATING }, null) } returns
            flowOf(CourtSearchPage(listOf(HomeVenue("v1", "A", "Q1", null, 70000, 4.0, 1)), true, false))
        val result = reader().search(AssistantPatch(sort = "NEAREST", priceMax = 79999, priceUnit = AssistantPriceUnit.HOUR))
        assertEquals("v1", result.cards.single().action?.venueId)
        assertTrue(result.text.contains("chưa xếp theo khoảng cách"))
        assertTrue(result.actions.single().nearest)
    }

    @Test fun expiredWindowsAreNotReportedAsSoldOutOrSentToLocationSearch() = runTest {
        val result = reader().search(AssistantPatch(date = "2026-12-04", startTime = "1700", endTime = "1900", sort = "NEAREST"))
        assertTrue(result.text.contains("30 ngày"))
        assertTrue(result.actions.isEmpty())
        verify(exactly = 0) { search.search(any(), any()) }
    }

    @Test fun s1DateWithoutHoursListsRatedVenuesWithoutClaimingAvailability() = runTest {
        val venue = HomeVenue("v1", "A", "Quận 12", null, 40000, 4.5, 2)
        every { search.search(match { it.sort == CourtSearchSort.RATING && it.window == null }, null) } returns
            flowOf(CourtSearchPage(listOf(venue), true, false))
        val result = reader().search(AssistantPatch(date = "2026-12-05", sort = "RATING"))
        assertEquals(1, result.cards.size)
        val card = result.cards.single()
        assertTrue(result.text.contains("đánh giá"))
        assertTrue(result.text.contains("ngày mai") || result.text.contains("hôm nay") || result.text.contains("05/12"))
        assertFalse(card.detail.contains("Còn trống"))
        assertNull(card.action?.date)
        assertEquals(AssistantActionKind.OPEN_VENUE, card.action?.kind)
    }

    @Test fun invalidOrIncompleteWindowNeverBroadensIntoVenueRecommendations() = runTest {
        val day = AssistantPatch(date = "2026-12-05", sort = "RATING")
        for (patch in listOf(day.copy(date = "2026-02-31"), day.copy(startTime = "1800"),
            day.copy(endTime = "2000"), day.copy(courtLabel = "Sân 2"),
            day.copy(priceUnit = AssistantPriceUnit.TOTAL, priceMax = 150000))) {
            assertTrue(reader().search(patch).cards.isEmpty())
        }
        verify(exactly = 0) { search.search(any(), any()) }
    }
}
