package com.example.booking_app.feature.search.data

import com.example.booking_app.core.catalog.CatalogRepository
import com.example.booking_app.core.location.GeoDistance
import com.example.booking_app.core.location.VenueArea
import com.example.booking_app.core.media.PhotoUrlResolver
import com.example.booking_app.core.network.awaitWithTimeout
import com.example.booking_app.core.pricing.PriceRuleMapper
import com.example.booking_app.core.pricing.SlotPricing
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.schedule.BookingWindow
import com.example.booking_app.core.schedule.TimeOfDay
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.search.domain.CourtSearchCriteria
import com.example.booking_app.feature.search.domain.CourtSearchPage
import com.example.booking_app.feature.search.domain.CourtSearchRepository
import com.example.booking_app.feature.search.domain.CourtSearchSort
import com.example.booking_app.feature.search.domain.OccupiedSlot
import com.example.booking_app.BuildConfig
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.QuerySnapshot
import com.example.booking_app.feature.search.domain.hasContinuousCourt
import com.example.booking_app.feature.search.domain.matchesVenueName
import com.example.booking_app.feature.search.domain.normalizedSearchText
import com.example.booking_app.feature.search.domain.model.HomeVenue
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.GeoPoint
import com.google.firebase.firestore.Source
import com.example.booking_app.core.pricing.PriceRule
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.flow
import java.time.Instant
import javax.inject.Inject

class FirestoreCourtSearchRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val catalog: CatalogRepository,
    private val photoResolver: PhotoUrlResolver,
    private val clock: AppClock,
) : CourtSearchRepository {

    private val cache = VenueStaticCache<VenueStatic>(clock::elapsedRealtime)

    // Old venues can lack indexed fields. Opt in only after the index and backfill rollout.
    private val indexed get() = BuildConfig.SEARCH_INDEXED

    override suspend fun count(criteria: CourtSearchCriteria): Int? {
        val plan = VenueQueryBuilder(criteria)
        if (!indexed || !plan.countable || plan.localSort) return null
        val venues = firestore.collection("venues")
        suspend fun countPhase(unpriced: Boolean) = plan.query(venues, unpriced).count()
            .get(AggregateSource.SERVER).awaitWithTimeout().count.toInt()
        return countPhase(false) + if (plan.includeUnpriced) countPhase(true) else 0
    }

    override fun search(criteria: CourtSearchCriteria, origin: GeoPoint?) = flow {
        val reads = SearchReads()
        val venues = firestore.collection("venues")
        val plan = VenueQueryBuilder(criteria)
        val districts = catalog.districts()
        val order = ResultSorter.order(criteria.sort, criteria.totalBudget)
        val window = criteria.window
        if (window != null && !window.isBookableAt(Instant.ofEpochMilli(clock.now()).atZone(BookingWindow.ZONE))) {
            emit(CourtSearchPage(emptyList(), complete = true, capped = false))
            return@flow
        }
        fun candidate(document: DocumentSnapshot): Candidate? {
            val data = document.data ?: return null
            val venue = HomeVenueMapper.map(document.id, data, districts, photoResolver)
            val amenities = (data["amenityIds"] as? List<*>)?.filterIsInstance<String>().orEmpty()
            if (!criteria.matchesVenue(venue, amenities)) return null
            val location = (data["location"] as? GeoPoint)?.takeIf { VenueArea.contains(it.latitude, it.longitude) }
            val distance = if (origin != null && location != null) GeoDistance.meters(origin, location) else null
            return Candidate(venue.copy(distanceMeters = distance), data["openTime"] as? String, data["closeTime"] as? String)
        }
        suspend fun evaluate(batch: List<Candidate>): List<HomeVenue> {
            if (window == null) return batch.map { it.venue }
            return batch.chunked(AVAILABILITY_BATCH_SIZE).flatMap { chunk ->
                coroutineScope {
                    chunk.map { async { matchWindow(it, window, criteria, reads) } }.awaitAll().filterNotNull()
                }
            }
        }
        val matches = mutableListOf<HomeVenue>()
        if (indexed && !plan.localSort && !criteria.boundedCandidates) {
            val pages = VenuePages<DocumentSnapshot, HomeVenue>(plan.includeUnpriced, { cursor, unpriced ->
                val query = plan.query(venues, unpriced).limit(plan.limit)
                val page = (cursor?.let { query.startAfter(it) } ?: query).get(Source.SERVER)
                    .awaitWithTimeout().also(reads::add)
                page.documents to page.metadata.isFromCache
            }, { evaluate(it.mapNotNull(::candidate)) })
            while (pages.hasMore) {
                matches += pages.nextPage()
                emit(CourtSearchPage(matches.toList(), !pages.hasMore, false, pages.fromCache))
            }
            return@flow
        }

        val active = venues.whereEqualTo("status", "ACTIVE")
        val legacy = criteria.districtId?.let { active.whereEqualTo("districtId", it) } ?: active
        val browseAll = !indexed && !criteria.boundedCandidates && !criteria.hasFilters() && !plan.localSort
        val snapshots = if (browseAll) {
            val all = mutableListOf<DocumentSnapshot>()
            val query = legacy.orderBy(FieldPath.documentId()).limit(BROWSE_PAGE_SIZE)
            do {
                val page = (all.lastOrNull()?.let { query.startAfter(it) } ?: query)
                    .get(Source.SERVER).awaitWithTimeout().also(reads::add).documents
                all.addAll(page)
            } while (page.size == BROWSE_PAGE_SIZE.toInt())
            all
        } else if (indexed && !criteria.boundedCandidates && plan.localSort && plan.hasKeyword) {
            // Apply the 150-candidate cap to matching names, not unrelated names
            // returned by the compatibility scan or by the overflow marker.
            val query = plan.query(venues).limit(plan.limit)
            matchingNameCandidates(MAX_VENUES + 1, { cursor: DocumentSnapshot? ->
                (cursor?.let { query.startAfter(it) } ?: query).get(Source.SERVER)
                    .awaitWithTimeout().also(reads::add).documents
            }) { plan.matchesName(it.getString("name").orEmpty()) }
        } else {
            val query = if (indexed && !criteria.boundedCandidates) plan.query(venues) else legacy
            query.limit(MAX_VENUES + 1L).get(Source.SERVER).awaitWithTimeout().also(reads::add).documents
        }
        val capped = !browseAll && snapshots.size > MAX_VENUES
        val candidates = (if (browseAll) snapshots else snapshots.take(MAX_VENUES)).mapNotNull(::candidate)
        if (window == null) {
            val results = candidates.map { it.venue }.sortedWith(order)
            emit(CourtSearchPage(results, true, capped, totalCount = results.size.takeUnless { capped }))
            return@flow
        }
        if (criteria.sort == CourtSearchSort.PRICE_ASC && !criteria.totalBudget) {
            val pages = WindowPricePages(candidates, { it.venue.minPricePerHour ?: 0L }, order, ::evaluate)
            do {
                matches += pages.nextPage()
                emit(CourtSearchPage(matches.toList(), !pages.hasMore, capped))
            } while (pages.hasMore)
            return@flow
        }
        val ordered = candidates.sortedWith(compareBy(order) { it.venue })
        for (batch in ordered.chunked(AVAILABILITY_BATCH_SIZE)) {
            val found = evaluate(batch)
            matches += found
            if (!criteria.totalBudget && found.isNotEmpty()) {
                emit(CourtSearchPage(matches.toList(), complete = false, capped = capped))
            }
        }
        emit(CourtSearchPage(matches.sortedWith(order), complete = true, capped = capped))
    }

    private suspend fun matchWindow(
        candidate: Candidate,
        window: BookingSearchWindow,
        criteria: CourtSearchCriteria,
        reads: SearchReads,
    ): HomeVenue? {
        val opens = TimeOfDay.parse(candidate.opens) ?: return null
        val closes = TimeOfDay.parseEnd(candidate.closes) ?: return null
        if (window.start < opens || window.end > closes) return null
        val id = candidate.venue.id
        val static = if (criteria.boundedCandidates || criteria.requestedCourt != null) loadStatic(id, reads)
            else cache.get(id) { loadStatic(id, reads) }
        val total = SlotPricing.priceForWindow(static.rules, window.date, window.start, window.end) ?: return null
        val perHour = SlotPricing.perHour(total, window.start, window.end)
        if (!criteria.acceptsWindowPrice(perHour, total)) return null
        val label = criteria.requestedCourt
        val ids = if (label == null) static.courtIds else {
            val target = normalizedSearchText(label)
            setOf(static.names.filterValues { normalizedSearchText(it) == target }.keys.singleOrNull() ?: return null)
        }
        val occupied = loadBusy(id, window.dateKey(), reads)
        val now = clock.now()
        val free = ids.count { hasContinuousCourt(setOf(it), window, occupied, now) }
        if (free == 0) return null
        return candidate.venue.copy(windowPricePerHour = perHour, windowTotal = total, window = window,
            freeCourts = free, matchedCourtId = if (label != null) ids.single() else null)
    }

    override suspend fun variantPrices(variants: List<CourtSearchCriteria>): List<List<Long?>> = coroutineScope {
        if (variants.isEmpty()) return@coroutineScope emptyList()
        val scope = this
        val districts = catalog.districts()
        val now = Instant.ofEpochMilli(clock.now()).atZone(BookingWindow.ZONE)
        // Đọc chung giữa các biến thể: danh sách sân theo quận, bảng giá + sân con theo sân, lịch bận theo sân và ngày.
        val pools = ConcurrentHashMap<String, Deferred<List<Probe>>>()
        val statics = ConcurrentHashMap<String, Deferred<VenueStatic>>()
        val busy = ConcurrentHashMap<String, Deferred<List<OccupiedSlot>>>()

        fun pool(districtId: String?): Deferred<List<Probe>> = pools.computeIfAbsent(districtId.orEmpty()) {
            scope.async(start = CoroutineStart.LAZY) {
                val venues = firestore.collection("venues").whereEqualTo("status", "ACTIVE")
                val query = districtId?.let { venues.whereEqualTo("districtId", it) } ?: venues
                query.limit(MAX_VENUES.toLong()).get(Source.SERVER).awaitWithTimeout().documents.mapNotNull { document ->
                    val data = document.data ?: return@mapNotNull null
                    Probe(
                        HomeVenueMapper.map(document.id, data, districts, photoResolver),
                        (data["amenityIds"] as? List<*>)?.filterIsInstance<String>().orEmpty(),
                        data["openTime"] as? String,
                        data["closeTime"] as? String,
                    )
                }
            }
        }

        suspend fun windowPrice(probe: Probe, window: BookingSearchWindow, variant: CourtSearchCriteria): Long? {
            val opens = TimeOfDay.parse(probe.opens) ?: return null
            val closes = TimeOfDay.parseEnd(probe.closes) ?: return null
            if (window.start < opens || window.end > closes) return null
            val id = probe.venue.id
            val static = statics.computeIfAbsent(id) {
                scope.async(start = CoroutineStart.LAZY) { loadStatic(id) }
            }.await()
            val total = SlotPricing.priceForWindow(static.rules, window.date, window.start, window.end) ?: return null
            val perHour = SlotPricing.perHour(total, window.start, window.end)
            if (!variant.acceptsPrice(perHour)) return null
            val occupied = busy.computeIfAbsent("$id|${window.dateKey()}") {
                scope.async(start = CoroutineStart.LAZY) { loadBusy(id, window.dateKey()) }
            }.await()
            return perHour.takeIf { hasContinuousCourt(static.courtIds, window, occupied, clock.now()) }
        }

        variants.map { variant ->
            val matching = pool(variant.districtId).await().filter { probe ->
                matchesVenueName(variant.keyword, probe.venue.name) && probe.amenities.containsAll(variant.amenityIds)
            }
            val window = variant.window
            when {
                window == null -> matching.map { it.venue.minPricePerHour }.filter(variant::acceptsPrice)
                !window.isBookableAt(now) -> emptyList()
                else -> matching.chunked(AVAILABILITY_BATCH_SIZE).flatMap { batch ->
                    batch.map { probe -> async { windowPrice(probe, window, variant) } }.awaitAll().filterNotNull()
                }
            }
        }
    }

    private suspend fun loadStatic(venueId: String, reads: SearchReads? = null): VenueStatic = coroutineScope {
        val venue = firestore.collection("venues").document(venueId)
        val rules = async { venue.collection("priceRules").get(Source.SERVER).awaitWithTimeout() }
        val courts = async { venue.collection("courts").whereEqualTo("isActive", true).get(Source.SERVER).awaitWithTimeout() }
        VenueStatic(
            rules.await().also { reads?.add(it) }.documents.mapNotNull { doc -> PriceRuleMapper.fromFirestore(doc.id, doc.data.orEmpty()) },
            courts.await().also { reads?.add(it) }.documents.associate { it.id to it.getString("name").orEmpty() },
        )
    }

    private suspend fun loadBusy(venueId: String, dateKey: String, reads: SearchReads? = null): List<OccupiedSlot> =
        firestore.collection("slots").whereEqualTo("venueId", venueId).whereEqualTo("date", dateKey)
            .whereIn("status", listOf("BOOKED", "BLOCKED", "HELD")).get(Source.SERVER).awaitWithTimeout()
            .also { reads?.add(it) }.documents.mapNotNull { doc ->
                val courtId = doc.getString("courtId") ?: return@mapNotNull null
                val start = TimeOfDay.parse(doc.getString("startTime")) ?: return@mapNotNull null
                val status = doc.getString("status") ?: return@mapNotNull null
                OccupiedSlot(courtId, start, status, (doc.get("holdExpiresAt") as? Timestamp)?.toDate()?.time)
            }

    private class SearchReads {
        private val total = java.util.concurrent.atomic.AtomicInteger()
        fun add(snapshot: QuerySnapshot) {
            if (BuildConfig.DEBUG) {
                val reads = total.addAndGet(snapshot.size().coerceAtLeast(1))
                android.util.Log.d("SearchReads", "reads=$reads")
                android.util.Log.d("MapReads", "sharedSearchReads=$reads")
            }
        }
    }

    private data class Candidate(val venue: HomeVenue, val opens: String?, val closes: String?)

    /** Sân ứng viên khi đếm biến thể: giữ tiện ích để lọc lại theo từng biến thể. */
    private data class Probe(val venue: HomeVenue, val amenities: List<String>, val opens: String?, val closes: String?)

    private class VenueStatic(val rules: List<PriceRule>, val names: Map<String, String>) {
        val courtIds get() = names.keys
    }

    private companion object {
        const val MAX_VENUES = 150
        const val BROWSE_PAGE_SIZE = 100L
        const val AVAILABILITY_BATCH_SIZE = 6
    }
}
