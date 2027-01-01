package com.example.booking_app.feature.assistant.data

import com.example.booking_app.core.assistant.*
import com.example.booking_app.core.catalog.CatalogRepository
import com.example.booking_app.core.location.DistanceFormatter
import com.example.booking_app.core.location.GeoDistance
import com.example.booking_app.core.location.LocationProvider
import com.example.booking_app.feature.account.domain.DistrictRepository
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.schedule.BookingWindow
import com.example.booking_app.core.schedule.TimeOfDay
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.booking_management.domain.*
import com.example.booking_app.feature.booking.domain.repository.RecurringBookingRepository
import com.example.booking_app.feature.courtdetail.domain.LatestReviewsSource
import com.example.booking_app.feature.courtdetail.domain.PriceTableBuilder
import com.example.booking_app.feature.courtdetail.domain.VenueDetailRepository
import com.example.booking_app.feature.courtdetail.domain.model.DayGroupTitle
import com.example.booking_app.feature.courtdetail.domain.model.VenueCatalog
import com.example.booking_app.feature.courtdetail.domain.model.VenueResult
import com.example.booking_app.feature.courtdetail.domain.model.VenueAvailability
import com.example.booking_app.feature.search.domain.*
import com.google.firebase.firestore.GeoPoint
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/** Read-only business evidence stays on device. No booking/private records are sent to Gemini. */
class DomainAssistantReader @Inject constructor(
    private val searches: CourtSearchRepository,
    private val bookings: BookingManagementRepository,
    private val venues: VenueDetailRepository,
    private val session: SessionManager,
    private val clock: AppClock,
    private val recurring: RecurringBookingRepository,
    private val districts: DistrictRepository,
    private val locationProvider: LocationProvider?,
    private val catalogRepository: CatalogRepository?,
    private val reviewsSource: LatestReviewsSource?,
) : AssistantReader {
    /** Secondary constructor kept for existing unit/UI tests that don't pass optional readers. */
    constructor(
        searches: CourtSearchRepository,
        bookings: BookingManagementRepository,
        venues: VenueDetailRepository,
        session: SessionManager,
        clock: AppClock,
        recurring: RecurringBookingRepository,
        districts: DistrictRepository,
    ) : this(searches, bookings, venues, session, clock, recurring, districts, null, null, null)
    private fun normalizeAreaName(raw: String): String =
        AssistantSearchHints.normalize(raw)
            .removePrefix("thanh pho ")
            .removePrefix("tp ")
            .removePrefix("quan ")
            .removePrefix("huyen ")
            .trim()

    override suspend fun namedDistrictId(name: String): String? {
        val target = normalizeAreaName(name)
        if (target.isEmpty()) return null
        return districts.activeDistricts().singleOrNull {
            it.isActive && normalizeAreaName(it.name) == target
        }?.id
    }

    override suspend fun activeDistrictId(number: String): String? =
        districts.activeDistricts().singleOrNull {
            it.isActive && AssistantSearchHints.normalize(it.name) in setOf("quan $number", "q$number", "q $number")
        }?.id

    private suspend fun supportsRecurring(id: String): Boolean = try {
        recurring.isRecurringAccepted(id, forceRefresh = true).getOrNull() == true
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation =
        searchVenues(SearchConversationUseCase.normalize(patch), options)

    private suspend fun searchVenues(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation = withTimeout(5_000) {
        val series = patch.bookingMode == AssistantBookingMode.RECURRING
        val totalBudget = patch.priceUnit == AssistantPriceUnit.TOTAL
        if ((patch.priceMin != null || patch.priceMax != null) && patch.priceUnit != AssistantPriceUnit.HOUR &&
            (!totalBudget || patch.date == null || patch.startTime == null || patch.endTime == null)) {
            return@withTimeout AssistantPresentation.create(
                "Để tính tổng tiền sân, bạn muốn chơi ngày nào, từ mấy giờ đến mấy giờ?",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)), sourceVersion = "020")
        }
        val date = patch.date?.replace("-", "")
        val window = BookingSearchWindow.parse(date, patch.startTime, patch.endTime)
        // A day can scope a later availability check without blocking today's recommendations.
        val browseDay = if (patch.startTime == null && patch.endTime == null && patch.courtLabel == null && !totalBudget)
            BookingSearchWindow.parseDate(date) else null
        if (window == null && browseDay == null && (patch.date != null || patch.startTime != null || patch.endTime != null)) {
            return@withTimeout AssistantPresentation.create("Bạn hãy cho biết ngày và giờ bắt đầu/kết thúc đầy đủ để tìm đúng khung giờ.", sourceVersion = "020")
        }
        if (window != null && window.end.minutes - window.start.minutes > com.example.booking_app.core.schedule.SlotMath.MAX_SINGLE_MINUTES) {
            return@withTimeout AssistantPresentation.create("Mỗi sân đặt tối đa 4 giờ liên tục. Bạn chọn khung giờ ngắn hơn nhé.", sourceVersion = "040")
        }
        val now = Instant.ofEpochMilli(clock.now()).atZone(BookingWindow.ZONE)
        val today = now.toLocalDate()
        val fmtDate = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT)
        val checkDate = window?.date ?: browseDay
        if (checkDate != null && checkDate.isBefore(today)) {
            return@withTimeout AssistantPresentation.create(
                "Ngày ${checkDate.format(fmtDate)} đã qua rồi, không thể đặt sân cho ngày trước hôm nay. " +
                    "Bạn chọn từ hôm nay (${today.format(fmtDate)}) đến trong vòng 30 ngày tới nhé.",
                sourceVersion = "040",
            )
        }
        if (checkDate != null && !BookingWindow.isDateAllowed(checkDate, today)) {
            return@withTimeout AssistantPresentation.create(
                "Ngày ${checkDate.format(fmtDate)} vượt quá giới hạn đặt trước 30 ngày. " +
                    "Bạn chọn ngày gần hơn trong vòng 30 ngày tới nhé.",
                sourceVersion = "040",
            )
        }
        if (window != null && !window.isBookableAt(now)) {
            if (window.date == today && window.start.minutes <= now.hour * 60 + now.minute) {
                return@withTimeout AssistantPresentation.create(
                    "Khung giờ ${window.start.format()}–${window.end.format()} hôm nay đã qua. Bạn muốn tìm cho khung giờ muộn hơn hôm nay hay ngày mai?",
                    sourceVersion = "040",
                )
            }
            return@withTimeout AssistantPresentation.create(
                "Chọn giờ sắp tới trong vòng 30 ngày, từ 1 đến 4 giờ liên tục theo mốc 30 phút nhé.", sourceVersion = "040")
        }
        val nearest = patch.sort == "NEAREST"
        val nearby = AssistantAction(AssistantActionKind.OPEN_SEARCH, nearest = true)
        if (nearest && patch.districtId == null && patch.venueQuery == null && patch.amenityIds.isNullOrEmpty() &&
            patch.priceMin == null && patch.priceMax == null && window == null) {
            val origin = runCatching { withTimeoutOrNull(2_500) { locationProvider?.current() } }.getOrNull()
            if (origin != null) {
                val page = searches.search(CourtSearchCriteria(boundedCandidates = true), origin).first { it.complete }
                val withDist = page.venues.mapNotNull { v ->
                    val meters = v.distanceMeters ?: v.position?.let {
                        GeoDistance.meters(origin, GeoPoint(it.lat, it.lng))
                    } ?: return@mapNotNull null
                    v to meters
                }.sortedBy { it.second }.take(options.limit)
                if (withDist.isNotEmpty()) {
                    val cards = withDist.map { (v, meters) ->
                        val distLabel = DistanceFormatter.format(meters)
                        val parts = listOfNotNull(
                            "cách $distLabel",
                            v.minPricePerHour?.let { "từ ${AssistantDisplay.money(it)}/giờ" },
                            if (v.ratingCount > 0 && v.ratingAvg.isFinite()) "★ ${String.format(Locale.forLanguageTag("vi-VN"), "%.1f", v.ratingAvg)}" else null,
                            v.districtName?.takeIf { it.isNotBlank() },
                        )
                        AssistantCard(v.name, parts.joinToString(" · "),
                            AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = v.id), hourlyPrice = v.minPricePerHour)
                    }
                    return@withTimeout AssistantPresentation.create(
                        text = "${cards.size} sân gần vị trí hiện tại của bạn nhất (đường chim bay):",
                        cards = cards,
                        actions = listOf(nearby),
                        checkedAtMillis = clock.now(),
                        sourceVersion = "021",
                        complete = page.complete && !page.capped,
                    )
                }
            }
            return@withTimeout AssistantPresentation.create(
                "Nhấn Tìm sân gần tôi để xếp sân theo khoảng cách. Nếu không muốn chia sẻ vị trí, bạn có thể nhập tên quận.",
                actions = listOf(nearby), sourceVersion = "021")
        }
        val criteria = CourtSearchCriteria(keyword = patch.venueQuery.orEmpty(), districtId = patch.districtId,
            requestedCourt = patch.courtLabel.takeIf { window != null },
            priceMin = patch.priceMin, priceMax = patch.priceMax, amenityIds = patch.amenityIds.orEmpty().toSet(), window = window,
            sort = if (nearest) CourtSearchSort.RATING else runCatching { CourtSearchSort.valueOf(patch.sort ?: "RATING") }.getOrDefault(CourtSearchSort.RATING), boundedCandidates = true, totalBudget = totalBudget)
        fun eligible(venue: com.example.booking_app.feature.search.domain.model.HomeVenue): Boolean =
            venue.id !in options.excludeVenueIds && (!totalBudget || criteria.acceptsPrice(venue.windowTotal)) &&
                (window == null || (venue.window == window && (patch.courtLabel == null || patch.venueQuery == null ||
                    normalizedSearchText(venue.name) == normalizedSearchText(patch.venueQuery))))
        // Rating batches arrive in final order. Cancel remaining reads only for broad top-N searches.
        val early = criteria.sort == CourtSearchSort.RATING && window != null && patch.venueQuery == null &&
            patch.courtLabel == null && !options.randomPick
        val page = searches.search(criteria, null).first {
            it.complete || (early && it.venues.count(::eligible) >= options.limit)
        }
        val candidates = page.venues.filter(::eligible)
        val selected = if (options.randomPick) candidates.shuffled().take(options.limit) else candidates.take(options.limit)
        val cards = selected.map { venue ->
            val action = when {
                series -> if (page.complete && !page.capped &&
                    page.venues.count { normalizedSearchText(it.name) == normalizedSearchText(venue.name) } == 1 &&
                    supportsRecurring(venue.id)) AssistantAction(AssistantActionKind.OPEN_RECURRING_BOOKING, venueId = venue.id)
                    else null
                patch.venueQuery != null && window != null -> AssistantAction(AssistantActionKind.OPEN_BOOKING_GRID, venueId = venue.id,
                    date = date, startTime = patch.startTime, endTime = patch.endTime,
                    priceConstraint = patch.priceUnit?.takeIf { patch.priceMax != null || patch.priceMin != null }
                        ?.let { AssistantPriceConstraint(it.name, patch.priceMin, patch.priceMax) },
                    courtId = venue.matchedCourtId.takeIf { patch.courtLabel != null }, matchedCourtName = patch.courtLabel,
                    matchedVenueName = venue.name, quotedHourly = venue.windowPricePerHour)
                else -> AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = venue.id,
                    date = window?.dateKey(), startTime = window?.start?.toHhmm(), endTime = window?.end?.toHhmm())
            }
            val hourly = if (window != null) venue.windowPricePerHour else venue.minPricePerHour
            val total = venue.windowTotal?.takeIf { window != null }
            val parts = listOfNotNull(
                total?.let(AssistantDisplay::money) ?: hourly?.let { "${if (window == null) "từ " else ""}${AssistantDisplay.money(it)}/giờ" },
                if (venue.ratingCount > 0 && venue.ratingAvg.isFinite() && venue.ratingAvg in 0.0..5.0)
                    "★ ${String.format(Locale.forLanguageTag("vi-VN"), "%.1f", venue.ratingAvg)}" else null,
                venue.districtName?.takeIf { patch.districtId == null && it.isNotBlank() },
                if (series && action == null) "chưa nhận đặt định kỳ" else null,
            )
            AssistantCard(venue.name, parts.joinToString(" · "), action, hourlyPrice = hourly)
        }
        // Câu trả lời nhắc lại điều kiện đã hiểu để người dùng thấy ngay nếu trợ lý hiểu sai.
        val area = patch.districtId?.let { id ->
            runCatching { districts.activeDistricts().firstOrNull { it.id == id }?.name }.getOrNull()
        }
        val day = window?.date ?: browseDay
        val dayLabel = day?.let {
            when (it) {
                now.toLocalDate() -> "hôm nay"
                now.toLocalDate().plusDays(1) -> "ngày mai"
                else -> it.format(DateTimeFormatter.ofPattern("dd/MM", Locale.ROOT))
            }
        }
        val price = when {
            patch.priceMin != null && patch.priceMax != null -> "từ ${AssistantDisplay.money(patch.priceMin)} đến ${AssistantDisplay.money(patch.priceMax)}"
            // "dưới 100k" được lưu là 99.999: hiện lại đúng con số người dùng đã nói.
            patch.priceMax != null -> if (patch.priceMax % 1000 == 999L) "dưới ${AssistantDisplay.money(patch.priceMax + 1)}"
                else "tối đa ${AssistantDisplay.money(patch.priceMax)}"
            patch.priceMin != null -> if (patch.priceMin % 1000 == 1L) "trên ${AssistantDisplay.money(patch.priceMin - 1)}"
                else "từ ${AssistantDisplay.money(patch.priceMin)}"
            else -> null
        }?.let { it + if (totalBudget) " cả buổi" else "/giờ" }
        val scope = listOfNotNull(patch.courtLabel, patch.venueQuery?.let { "tại $it" }, area?.let { "ở $it" },
            window?.let { "${it.start.format()}–${it.end.format()}" }, dayLabel, price).joinToString(" ").let { if (it.isEmpty()) "" else " $it" }
        val other = options.excludeVenueIds.isNotEmpty()
        val relax = listOfNotNull("bỏ lọc giá".takeIf { price != null }, "đổi giờ".takeIf { window != null },
            "đổi quận".takeIf { patch.districtId != null }).joinToString(" hoặc ").ifEmpty { "nhắn tên quận khác" }
        val text = when {
            series -> if (cards.isEmpty()) "Chưa tìm thấy cơ sở phù hợp." else "Chọn cơ sở để đặt lịch cố định hằng tuần:"
            nearest -> (if (cards.isEmpty()) "Chưa có sân phù hợp$scope." else "Có ${cards.size} sân$scope, chưa xếp theo khoảng cách.") +
                " Bấm Tìm sân gần tôi để xem theo vị trí."
            cards.isEmpty() -> "Chưa có sân ${if (other) "khác " else ""}${if (window != null) "trống" else "phù hợp"}$scope. Bạn thử $relax nhé."
            options.randomPick -> if (cards.size == 1) "Bạn thử sân này nhé:" else "Bạn thử ${cards.size} sân này nhé:"
            window != null -> "Còn ${cards.size} sân trống$scope:".let { if (page.complete && candidates.size <= cards.size) it else "${cards.size} sân còn trống$scope:" }
            dayLabel != null -> "${cards.size} sân$scope, xếp theo ${if (patch.sort == "PRICE_ASC") "giá" else "đánh giá"}. Bạn muốn chơi mấy giờ?"
            else -> "${cards.size} sân ${when { patch.sort == "PRICE_ASC" -> "giá thấp nhất"; patch.venueQuery != null -> "phù hợp"; else -> "được đánh giá cao" }}$scope:"
        }
        AssistantPresentation.create(text,
            cards = cards, actions = when {
                nearest -> listOf(nearby)
                cards.isEmpty() -> listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH))
                else -> emptyList()
            },
            checkedAtMillis = clock.now(), sourceVersion = "Tìm sân 020", complete = page.complete && !page.capped)
    }

    private fun matchesTokens(venueName: String, wanted: String): Boolean {
        val normVenue = normalizedSearchText(venueName)
        if (normVenue == wanted || normVenue.contains(wanted)) return true
        val tokens = wanted.split(' ').filter { it.isNotBlank() }
        return tokens.isNotEmpty() && tokens.all { normVenue.contains(it) }
    }

    private fun notFoundVenue(name: String): AssistantPresentation = AssistantPresentation.create(
        text = "Mình chưa tìm thấy cơ sở “$name” trong hệ thống SmashNow. Bạn kiểm tra lại tên sân hoặc mở Tìm sân để xem các cơ sở hiện có nhé.",
        actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
        checkedAtMillis = clock.now(),
        sourceVersion = "030",
        complete = true,
    )

    private fun priceLinesFor(groups: List<com.example.booking_app.feature.courtdetail.domain.model.PriceDayGroup>): List<String> =
        groups.map { group ->
            val prices = group.rows.map { it.pricePerHour }
            val low = prices.min(); val high = prices.max()
            "${dayTitle(group.title)}: " + (if (low == high) AssistantDisplay.money(low) else
                "${AssistantDisplay.money(low).removeSuffix(" đ")}–${AssistantDisplay.money(high)}") + "/giờ"
        }

    private fun groupMatchesFilter(title: DayGroupTitle, dayFilter: String?): Boolean {
        if (dayFilter == null) return true
        val days: Set<java.time.DayOfWeek> = when (title) {
            is DayGroupTitle.Single -> setOf(title.day)
            is DayGroupTitle.Pair -> setOf(title.first, title.second)
            is DayGroupTitle.Range -> {
                val out = mutableSetOf<java.time.DayOfWeek>()
                var cur = title.from
                repeat(7) {
                    out += cur
                    if (cur == title.to) return@repeat
                    cur = cur.plus(1)
                }
                out
            }
        }
        return when (dayFilter) {
            "SAT" -> java.time.DayOfWeek.SATURDAY in days
            "SUN" -> java.time.DayOfWeek.SUNDAY in days
            "WEEKEND" -> java.time.DayOfWeek.SATURDAY in days || java.time.DayOfWeek.SUNDAY in days
            "WEEKDAY" -> days.any { it.value in 1..5 }
            else -> true
        }
    }

    override suspend fun venuePrices(name: String): AssistantPresentation? = venuePricesForScope(name, null)

    override suspend fun venuePricesForScope(name: String, dayFilter: String?): AssistantPresentation? = withTimeout(5_000) {
        val page = searches.search(CourtSearchCriteria(keyword = name, boundedCandidates = true), null).first { it.complete }
        val wanted = normalizedSearchText(name)
        val venue = page.venues.firstOrNull { normalizedSearchText(it.name) == wanted }
            ?: page.venues.firstOrNull { normalizedSearchText(it.name).contains(wanted) }
            ?: page.venues.firstOrNull { matchesTokens(it.name, wanted) }
            ?: return@withTimeout notFoundVenue(name)
        val allGroups = PriceTableBuilder.build(venues.loadPriceRules(venue.id), null)
        val filtered = allGroups.filter { groupMatchesFilter(it.title, dayFilter) }.ifEmpty { allGroups }
        val lines = priceLinesFor(filtered)
        val hours = (venues.observeVenue(venue.id, null).first() as? VenueResult.Found)?.venue?.let {
            val open = TimeOfDay.parse(it.openTime); val close = TimeOfDay.parseEnd(it.closeTime)
            if (open == null || close == null) null else "Mở cửa ${open.format()}–${close.format()}."
        }
        val scopeLabel = when (dayFilter) {
            "SAT" -> " (thứ 7)"; "SUN" -> " (Chủ nhật)"; "WEEKEND" -> " (cuối tuần)"; "WEEKDAY" -> " (ngày thường)"; else -> ""
        }
        val text = (listOf(if (lines.isEmpty()) "${venue.name} chưa có bảng giá." else "Giá sân ${venue.name}$scopeLabel:") + lines + listOfNotNull(hours)).joinToString("\n")
        AssistantPresentation.create(text, cards = listOf(AssistantCard(venue.name, "Xem bảng giá và chọn giờ",
            AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = venue.id), hourlyPrice = venue.minPricePerHour)),
            checkedAtMillis = clock.now(), sourceVersion = "030", complete = true)
    }

    override suspend fun resolveVenueByName(name: String): AssistantPresentation? = withTimeout(5_000) {
        val page = searches.search(CourtSearchCriteria(keyword = name, boundedCandidates = true), null).first { it.complete }
        val wanted = normalizedSearchText(name)
        val matched = page.venues.filter { matchesTokens(it.name, wanted) }.take(3)
        if (matched.isEmpty()) return@withTimeout notFoundVenue(name)
        val cards = matched.map { v ->
            val parts = listOfNotNull(
                v.minPricePerHour?.let { "từ ${AssistantDisplay.money(it)}/giờ" },
                if (v.ratingCount > 0 && v.ratingAvg.isFinite()) "★ ${String.format(Locale.forLanguageTag("vi-VN"), "%.1f", v.ratingAvg)}" else null,
                v.districtName?.takeIf { it.isNotBlank() },
            )
            AssistantCard(v.name, parts.joinToString(" · "),
                AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = v.id), hourlyPrice = v.minPricePerHour)
        }
        val header = if (cards.size == 1) "1 sân phù hợp tại ${cards.single().title}:" else "${cards.size} cơ sở khớp “$name”:"
        AssistantPresentation.create(header, cards = cards, checkedAtMillis = clock.now(), sourceVersion = "030", complete = true)
    }

    override suspend fun venueInfo(name: String, aspect: VenueInfoAspect): AssistantPresentation? =
        venueInfo(name, setOf(aspect), ReviewSentiment.ALL)

    override suspend fun venueInfo(
        name: String,
        aspects: Set<VenueInfoAspect>,
        sentiment: ReviewSentiment,
    ): AssistantPresentation? = withTimeout(5_000) {
        val page = searches.search(CourtSearchCriteria(keyword = name, boundedCandidates = true), null).first { it.complete }
        val wanted = normalizedSearchText(name)
        val venue = page.venues.firstOrNull { normalizedSearchText(it.name) == wanted }
            ?: page.venues.firstOrNull { normalizedSearchText(it.name).contains(wanted) }
            ?: page.venues.firstOrNull { matchesTokens(it.name, wanted) }
            ?: return@withTimeout if (name.isNotBlank()) notFoundVenue(name) else null
        val effective = aspects.ifEmpty { setOf(VenueInfoAspect.ALL) }
        val all = VenueInfoAspect.ALL in effective
        val venueCatalog = runCatching {
            catalogRepository?.let { VenueCatalog(it.districts(), it.amenities()) }
        }.getOrNull()
        val detail = (venues.observeVenue(venue.id, venueCatalog).first() as? VenueResult.Found)?.venue
        val addressLine = detail?.address?.takeIf { it.isNotBlank() }?.let { "Địa chỉ: $it." }
            ?: venue.districtName?.takeIf { it.isNotBlank() }?.let { "Khu vực: $it." }
        val hoursLine = detail?.let {
            val open = TimeOfDay.parse(it.openTime); val close = TimeOfDay.parseEnd(it.closeTime)
            if (open == null || close == null) null else "Mở cửa: ${open.format()}–${close.format()}."
        }
        val ratingLine = if (venue.ratingCount > 0 && venue.ratingAvg.isFinite() && venue.ratingAvg in 0.0..5.0) {
            "Đánh giá: ★ ${String.format(Locale.forLanguageTag("vi-VN"), "%.1f", venue.ratingAvg)}/5 (${venue.ratingCount} lượt)."
        } else {
            "${venue.name} hiện chưa có lượt đánh giá nào trên SmashNow."
        }
        val priceSummaryLine = if (all || VenueInfoAspect.PRICE in effective) {
            val lines = runCatching { priceLinesFor(PriceTableBuilder.build(venues.loadPriceRules(venue.id), null)) }.getOrDefault(emptyList())
            when {
                lines.isNotEmpty() -> "Bảng giá: ${lines.joinToString("; ")}."
                venue.minPricePerHour != null -> "Giá tham khảo: từ ${AssistantDisplay.money(venue.minPricePerHour)}/giờ."
                else -> "Bảng giá: chưa có trên hệ thống."
            }
        } else {
            venue.minPricePerHour?.let { "Giá tham khảo: từ ${AssistantDisplay.money(it)}/giờ." }
        }

        val distanceLine: String?
        val extraActions: List<AssistantAction>
        if (VenueInfoAspect.DISTANCE in effective) {
            val origin = runCatching { withTimeoutOrNull(2_500) { locationProvider?.current() } }.getOrNull()
            val target = detail?.location?.let { GeoPoint(it.lat, it.lng) }
                ?: venue.position?.let { GeoPoint(it.lat, it.lng) }
            if (origin != null && target != null) {
                val dist = DistanceFormatter.format(GeoDistance.meters(origin, target))
                distanceLine = "Cách vị trí hiện tại của bạn khoảng $dist (đường chim bay)."
                extraActions = emptyList()
            } else {
                distanceLine = "Chưa lấy được vị trí hiện tại để tính khoảng cách chính xác. Bạn nhấn Tìm sân gần tôi (và bật vị trí) để xem khoảng cách nhé."
                extraActions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH, nearest = true))
            }
        } else {
            distanceLine = null
            extraActions = emptyList()
        }

        val reviewLines = if (VenueInfoAspect.RATING in effective || all) {
            val latest = runCatching { reviewsSource?.latest(venue.id, 20).orEmpty() }.getOrDefault(emptyList())
            if (venue.ratingCount == 0 && latest.isEmpty()) {
                emptyList()
            } else {
                fun snippetOf(body: String) = AssistantInput.truncate(AssistantInput.redactContacts(body.trim()), 90)
                val positive = latest.filter { it.overall >= 4 }
                val negative = latest.filter { it.overall <= 3 }
                val posComments = positive.mapNotNull { r -> r.comment?.trim()?.takeIf { it.isNotEmpty() }?.let { r.overall to snippetOf(it) } }.distinct()
                val negComments = negative.mapNotNull { r -> r.comment?.trim()?.takeIf { it.isNotEmpty() }?.let { r.overall to snippetOf(it) } }.distinct()
                when (sentiment) {
                    ReviewSentiment.NEGATIVE -> when {
                        negComments.isNotEmpty() -> listOf("Phản hồi tiêu cực / cần cải thiện (≤ 3 sao):") +
                            negComments.take(3).map { (stars, body) -> "• ${stars}★: “$body”" }
                        negative.isNotEmpty() -> listOf("Có ${negative.size} lượt chấm ≤ 3 sao nhưng chưa có bình luận chữ.")
                        else -> listOf("Hiện chưa có đánh giá tiêu cực (≤ 3 sao) nào cho ${venue.name}.")
                    }
                    ReviewSentiment.POSITIVE -> when {
                        posComments.isNotEmpty() -> listOf("Phản hồi tích cực (≥ 4 sao):") +
                            posComments.take(3).map { (stars, body) -> "• ${stars}★: “$body”" }
                        positive.isNotEmpty() -> listOf("Có ${positive.size} lượt chấm ≥ 4 sao nhưng chưa có bình luận chữ.")
                        else -> listOf("Hiện chưa có đánh giá tích cực (≥ 4 sao) nào cho ${venue.name}.")
                    }
                    ReviewSentiment.ALL -> when {
                        posComments.isNotEmpty() && negComments.isNotEmpty() -> listOf(
                            "• Điểm tích cực (${posComments.first().first}★): “${posComments.first().second}”",
                            "• Điểm cần cải thiện (${negComments.first().first}★): “${negComments.first().second}”",
                        )
                        posComments.isNotEmpty() -> posComments.take(2).map { (stars, body) -> "• ${stars}★: “$body”" }
                        negComments.isNotEmpty() -> negComments.take(2).map { (stars, body) -> "• ${stars}★: “$body”" }
                        else -> listOf("Các lượt đánh giá hiện chỉ chấm sao, chưa có bình luận chữ.")
                    }
                }
            }
        } else emptyList()

        val amenitiesLine = if (VenueInfoAspect.AMENITIES in effective || all) {
            val names = detail?.amenities?.filter { it.isActive }?.map { it.name }.orEmpty()
            when {
                names.isNotEmpty() -> "Tiện ích: ${names.joinToString(", ")}."
                VenueInfoAspect.AMENITIES in effective -> "Chưa có danh sách tiện ích chi tiết trên hệ thống; bạn mở chi tiết cơ sở để xem thêm."
                else -> null
            }
        } else null

        val courtsLine = if (VenueInfoAspect.COURTS in effective || VenueInfoAspect.AMENITIES in effective) {
            val activeCourts = runCatching { venues.loadCourts(venue.id).count { it.isActive } }.getOrNull()
            if (activeCourts != null && activeCourts > 0) "Quy mô: $activeCourts sân con đang hoạt động." else null
        } else null

        val lines = mutableListOf<String>()
        val header = when {
            effective.size == 1 && VenueInfoAspect.RATING in effective -> "Đánh giá ${venue.name}:"
            effective.size == 1 && VenueInfoAspect.AMENITIES in effective -> "Tiện ích ${venue.name}:"
            else -> "Thông tin ${venue.name}:"
        }
        lines += header
        if (VenueInfoAspect.DISTANCE in effective) distanceLine?.let { lines += it }
        if (VenueInfoAspect.ADDRESS in effective || VenueInfoAspect.DISTANCE in effective || all) addressLine?.let { lines += it }
        if (VenueInfoAspect.RATING in effective || all) {
            lines += ratingLine
            lines += reviewLines
        }
        if (VenueInfoAspect.AMENITIES in effective || all) amenitiesLine?.let { lines += it }
        if (VenueInfoAspect.COURTS in effective || VenueInfoAspect.AMENITIES in effective) courtsLine?.let { lines += it }
        if (VenueInfoAspect.PRICE in effective || VenueInfoAspect.COURTS in effective || all) priceSummaryLine?.let { lines += it }
        if (VenueInfoAspect.ADDRESS in effective || VenueInfoAspect.AMENITIES in effective || VenueInfoAspect.COURTS in effective || all) hoursLine?.let { lines += it }

        val cardDetail = listOfNotNull(
            venue.minPricePerHour?.let { "từ ${AssistantDisplay.money(it)}/giờ" },
            if (venue.ratingCount > 0 && venue.ratingAvg.isFinite()) "★ ${String.format(Locale.forLanguageTag("vi-VN"), "%.1f", venue.ratingAvg)}" else null,
            venue.districtName?.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        AssistantPresentation.create(
            text = lines.joinToString("\n"),
            cards = listOf(AssistantCard(venue.name, cardDetail, AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = venue.id), hourlyPrice = venue.minPricePerHour)),
            actions = extraActions,
            checkedAtMillis = clock.now(),
            sourceVersion = "030",
            complete = true,
        )
    }

    override suspend fun compareVenues(nameA: String, nameB: String): AssistantPresentation? = withTimeout(5_000) {
        val venueCatalog = runCatching { catalogRepository?.let { VenueCatalog(it.districts(), it.amenities()) } }.getOrNull()
        suspend fun loadOne(rawName: String) = run {
            val page = searches.search(CourtSearchCriteria(keyword = rawName, boundedCandidates = true), null).first { it.complete }
            val wanted = normalizedSearchText(rawName)
            val v = page.venues.firstOrNull { normalizedSearchText(it.name) == wanted }
                ?: page.venues.firstOrNull { normalizedSearchText(it.name).contains(wanted) }
                ?: page.venues.firstOrNull { matchesTokens(it.name, wanted) }
                ?: return@run null
            val detail = (venues.observeVenue(v.id, venueCatalog).first() as? VenueResult.Found)?.venue
            val courts = runCatching { venues.loadCourts(v.id).count { it.isActive } }.getOrNull()
            Triple(v, detail, courts)
        }
        val (a, b) = coroutineScope {
            val da = async { loadOne(nameA) }
            val db = async { loadOne(nameB) }
            da.await() to db.await()
        }
        if (a == null && b == null) return@withTimeout notFoundVenue("$nameA và $nameB")
        if (a == null) return@withTimeout notFoundVenue(nameA)
        if (b == null) return@withTimeout notFoundVenue(nameB)

        fun summary(item: Triple<com.example.booking_app.feature.search.domain.model.HomeVenue, com.example.booking_app.feature.courtdetail.domain.model.VenueDetail?, Int?>): String {
            val (v, d, c) = item
            val price = v.minPricePerHour?.let { "từ ${AssistantDisplay.money(it)}/giờ" } ?: "chưa có giá"
            val rating = if (v.ratingCount > 0 && v.ratingAvg.isFinite()) "★ ${String.format(Locale.forLanguageTag("vi-VN"), "%.1f", v.ratingAvg)} (${v.ratingCount})" else "chưa có đánh giá"
            val hours = d?.let {
                val o = TimeOfDay.parse(it.openTime); val cl = TimeOfDay.parseEnd(it.closeTime)
                if (o != null && cl != null) "${o.format()}–${cl.format()}" else null
            }
            val courtStr = c?.takeIf { it > 0 }?.let { "$it sân con" }
            val place = v.districtName?.takeIf { it.isNotBlank() }
            return "• ${v.name}: " + listOfNotNull(price, rating, courtStr, hours, place).joinToString(" · ")
        }
        fun card(v: com.example.booking_app.feature.search.domain.model.HomeVenue) = AssistantCard(
            v.name,
            listOfNotNull(
                v.minPricePerHour?.let { "từ ${AssistantDisplay.money(it)}/giờ" },
                if (v.ratingCount > 0 && v.ratingAvg.isFinite()) "★ ${String.format(Locale.forLanguageTag("vi-VN"), "%.1f", v.ratingAvg)}" else null,
                v.districtName?.takeIf { it.isNotBlank() },
            ).joinToString(" · "),
            AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = v.id),
            hourlyPrice = v.minPricePerHour,
        )
        AssistantPresentation.create(
            text = "So sánh nhanh:\n${summary(a)}\n${summary(b)}",
            cards = listOf(card(a.first), card(b.first)),
            checkedAtMillis = clock.now(),
            sourceVersion = "030",
            complete = true,
        )
    }

    override suspend fun searchByAmenity(
        amenityKeywords: List<String>,
        districtId: String?,
        priceMax: Long?,
        priceUnit: AssistantPriceUnit?,
        limit: Int,
    ): AssistantPresentation? = withTimeout(5_000) {
        val activeAmenities = runCatching { catalogRepository?.amenities()?.filter { it.isActive }.orEmpty() }.getOrDefault(emptyList())
        val synonymGroups = listOf(
            setOf("may lanh", "dieu hoa", "ac"),
            setOf("gui xe", "giu xe", "bai xe", "bai giu xe", "dau xe", "cho gui xe", "cho dau xe"),
            setOf("thue vot", "cho thue vot"),
            setOf("ban cau", "ong cau"),
            setOf("nuoc uong", "can tin", "canteen", "cang tin", "nuoc"),
            setOf("phong tam", "tam rua", "nha ve sinh", "wc"),
            setOf("wifi", "wi fi"),
            setOf("tham", "san tham"),
        )
        fun expanded(kw: String): Set<String> {
            val n = AssistantSearchHints.normalize(kw)
            return synonymGroups.firstOrNull { n in it || it.any { s -> n.contains(s) } } ?: setOf(n)
        }
        val matchedIds = linkedSetOf<String>()
        val unmatched = mutableListOf<String>()
        for (kw in amenityKeywords) {
            val group = expanded(kw)
            val hit = activeAmenities.filter { a ->
                val an = AssistantSearchHints.normalize(a.name)
                group.any { g -> an.contains(g) || g.contains(an) }
            }
            if (hit.isEmpty()) unmatched += kw else hit.forEach { matchedIds += it.id }
        }
        if (unmatched.isNotEmpty() || matchedIds.isEmpty()) {
            val label = unmatched.ifEmpty { amenityKeywords }.joinToString(", ")
            return@withTimeout AssistantPresentation.create(
                text = "Hệ thống hiện chưa có bộ lọc hoặc cơ sở nào ghi nhận tiện ích “$label”. Bạn có thể mở chi tiết từng sân hoặc nhấn Tìm sân để kiểm tra thêm nhé.",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
                checkedAtMillis = clock.now(),
                sourceVersion = "020",
                complete = true,
            )
        }
        if (priceMax != null && priceUnit == AssistantPriceUnit.UNKNOWN) {
            val label = amenityKeywords.joinToString(", ")
            return@withTimeout AssistantPresentation.create(
                text = "Mình sẽ lọc theo tiện ích $label. Bạn nói rõ mức giá dưới ${AssistantDisplay.money(priceMax + if (priceMax % 1000 == 999L) 1 else 0)} là cho mỗi giờ hay cả buổi nhé (ví dụ “dưới 60k/giờ”).",
                sourceVersion = "023",
                checkedAtMillis = clock.now(),
                complete = true,
            )
        }
        val area = districtId?.let { id -> runCatching { districts.activeDistricts().firstOrNull { it.id == id }?.name }.getOrNull() }
        val page = searches.search(
            CourtSearchCriteria(
                districtId = districtId,
                amenityIds = matchedIds,
                priceMax = priceMax?.takeIf { priceUnit == AssistantPriceUnit.HOUR },
                sort = CourtSearchSort.RATING,
                boundedCandidates = true,
            ),
            null,
        ).first { it.complete }
        val chosen = page.venues.take(limit)
        val label = amenityKeywords.joinToString(", ")
        val scope = listOfNotNull(
            area?.let { " ở $it" },
            priceMax?.takeIf { priceUnit == AssistantPriceUnit.HOUR }?.let {
                if (it % 1000 == 999L) " dưới ${AssistantDisplay.money(it + 1)}/giờ" else " tối đa ${AssistantDisplay.money(it)}/giờ"
            },
        ).joinToString("")
        if (chosen.isEmpty()) {
            return@withTimeout AssistantPresentation.create(
                text = "Chưa có sân nào ghi nhận tiện ích $label$scope. Bạn thử bỏ lọc giá hoặc đổi quận nhé.",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
                checkedAtMillis = clock.now(),
                sourceVersion = "020",
                complete = page.complete && !page.capped,
            )
        }
        val cards = chosen.map { v ->
            val parts = listOfNotNull(
                v.minPricePerHour?.let { "từ ${AssistantDisplay.money(it)}/giờ" },
                if (v.ratingCount > 0 && v.ratingAvg.isFinite()) "★ ${String.format(Locale.forLanguageTag("vi-VN"), "%.1f", v.ratingAvg)}" else null,
                v.districtName?.takeIf { districtId == null && it.isNotBlank() },
            )
            AssistantCard(v.name, parts.joinToString(" · "),
                AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = v.id), hourlyPrice = v.minPricePerHour)
        }
        AssistantPresentation.create(
            text = "${cards.size} sân có tiện ích $label$scope:",
            cards = cards,
            checkedAtMillis = clock.now(),
            sourceVersion = "020",
            complete = page.complete && !page.capped,
        )
    }

    override suspend fun searchByOpeningHours(
        minCloseMinutes: Int?,
        maxOpenMinutes: Int?,
        districtId: String?,
        limit: Int,
    ): AssistantPresentation? = withTimeout(5_000) {
        val page = searches.search(
            CourtSearchCriteria(districtId = districtId, sort = CourtSearchSort.RATING, boundedCandidates = true),
            null,
        ).first { it.complete }
        val candidates = page.venues.take(20)
        val withHours = withTimeoutOrNull(3_500) {
            coroutineScope {
                candidates.map { v ->
                    async {
                        val d = (venues.observeVenue(v.id, null).first() as? VenueResult.Found)?.venue ?: return@async null
                        val open = TimeOfDay.parse(d.openTime) ?: return@async null
                        val close = TimeOfDay.parseEnd(d.closeTime) ?: return@async null
                        Triple(v, open, close)
                    }
                }.awaitAll().filterNotNull()
            }
        }.orEmpty()
        val matched = withHours.filter { (_, open, close) ->
            (minCloseMinutes == null || close.minutes >= minCloseMinutes) &&
                (maxOpenMinutes == null || open.minutes <= maxOpenMinutes)
        }.take(limit)
        val area = districtId?.let { id -> runCatching { districts.activeDistricts().firstOrNull { it.id == id }?.name }.getOrNull() }
        val condition = listOfNotNull(
            maxOpenMinutes?.let { "mở từ ${TimeOfDay(it).format()} trở về trước" },
            minCloseMinutes?.let { "mở đến ít nhất ${TimeOfDay(it).format()}" },
        ).joinToString(" và ")
        val scope = area?.let { " ở $it" }.orEmpty()
        if (matched.isEmpty()) {
            return@withTimeout AssistantPresentation.create(
                text = "Hiện chưa có cơ sở nào ghi nhận $condition$scope. Bạn mở Tìm sân để kiểm tra giờ mở cửa chi tiết từng sân nhé.",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
                checkedAtMillis = clock.now(),
                sourceVersion = "020",
                complete = page.complete && !page.capped,
            )
        }
        val cards = matched.map { (v, open, close) ->
            val parts = listOfNotNull(
                "mở ${open.format()}–${close.format()}",
                v.minPricePerHour?.let { "từ ${AssistantDisplay.money(it)}/giờ" },
                v.districtName?.takeIf { districtId == null && it.isNotBlank() },
            )
            AssistantCard(v.name, parts.joinToString(" · "),
                AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = v.id), hourlyPrice = v.minPricePerHour)
        }
        AssistantPresentation.create(
            text = "${cards.size} sân $condition$scope:",
            cards = cards,
            checkedAtMillis = clock.now(),
            sourceVersion = "020",
            complete = page.complete && !page.capped,
        )
    }

    override suspend fun countVenues(districtId: String?): AssistantPresentation? = withTimeout(5_000) {
        val page = searches.search(
            CourtSearchCriteria(districtId = districtId, sort = CourtSearchSort.RATING, boundedCandidates = true),
            null,
        ).first { it.complete }
        val area = districtId?.let { id -> runCatching { districts.activeDistricts().firstOrNull { it.id == id }?.name }.getOrNull() }
        val scope = area?.let { " tại $it" } ?: " tại TP.HCM"
        if (page.venues.isEmpty()) {
            return@withTimeout AssistantPresentation.create(
                text = "Hiện chưa có cơ sở nào đang hoạt động$scope trên SmashNow.",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
                checkedAtMillis = clock.now(),
                sourceVersion = "020",
                complete = page.complete && !page.capped,
            )
        }
        val cards = page.venues.take(3).map { v ->
            val parts = listOfNotNull(
                v.minPricePerHour?.let { "từ ${AssistantDisplay.money(it)}/giờ" },
                if (v.ratingCount > 0 && v.ratingAvg.isFinite()) "★ ${String.format(Locale.forLanguageTag("vi-VN"), "%.1f", v.ratingAvg)}" else null,
                v.districtName?.takeIf { districtId == null && it.isNotBlank() },
            )
            AssistantCard(v.name, parts.joinToString(" · "),
                AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = v.id), hourlyPrice = v.minPricePerHour)
        }
        val total = page.totalCount ?: page.venues.size
        AssistantPresentation.create(
            text = "Hiện SmashNow có $total cơ sở đang hoạt động$scope. Dưới đây là ${cards.size} sân nổi bật:",
            cards = cards,
            actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
            checkedAtMillis = clock.now(),
            sourceVersion = "020",
            complete = page.complete && !page.capped,
        )
    }

    override suspend fun searchLowestRated(districtId: String?, limit: Int): AssistantPresentation? = withTimeout(5_000) {
        val page = searches.search(
            CourtSearchCriteria(districtId = districtId, boundedCandidates = true),
            null,
        ).first { it.complete }
        val area = districtId?.let { id -> runCatching { districts.activeDistricts().firstOrNull { it.id == id }?.name }.getOrNull() }
        val scope = area?.let { " ở $it" }.orEmpty()
        val rated = page.venues.filter { it.ratingCount > 0 && it.ratingAvg.isFinite() }
            .sortedWith(compareBy<com.example.booking_app.feature.search.domain.model.HomeVenue> { it.ratingAvg }.thenByDescending { it.ratingCount })
            .take(limit)
        if (rated.isEmpty()) {
            return@withTimeout AssistantPresentation.create(
                text = "Hiện chưa có cơ sở nào có lượt đánh giá$scope trên SmashNow.",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
                checkedAtMillis = clock.now(),
                sourceVersion = "020",
                complete = page.complete && !page.capped,
            )
        }
        val cards = rated.map { v ->
            val parts = listOfNotNull(
                "★ ${String.format(Locale.forLanguageTag("vi-VN"), "%.1f", v.ratingAvg)} (${v.ratingCount} lượt)",
                v.minPricePerHour?.let { "từ ${AssistantDisplay.money(it)}/giờ" },
                v.districtName?.takeIf { districtId == null && it.isNotBlank() },
            )
            AssistantCard(v.name, parts.joinToString(" · "),
                AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = v.id), hourlyPrice = v.minPricePerHour)
        }
        AssistantPresentation.create(
            text = "${cards.size} sân có điểm đánh giá thấp nhất$scope (trong các sân đã có đánh giá):",
            cards = cards,
            checkedAtMillis = clock.now(),
            sourceVersion = "020",
            complete = page.complete && !page.capped,
        )
    }

    override suspend fun searchByMinRating(minRating: Double, districtId: String?, limit: Int): AssistantPresentation? = withTimeout(5_000) {
        val page = searches.search(
            CourtSearchCriteria(districtId = districtId, sort = CourtSearchSort.RATING, boundedCandidates = true),
            null,
        ).first { it.complete }
        val area = districtId?.let { id -> runCatching { districts.activeDistricts().firstOrNull { it.id == id }?.name }.getOrNull() }
        val matched = page.venues.filter {
            it.ratingCount > 0 && it.ratingAvg.isFinite() && it.ratingAvg >= minRating
        }.take(limit)
        val starLabel = if (minRating % 1.0 == 0.0) "${minRating.toInt()}" else String.format(Locale.forLanguageTag("vi-VN"), "%.1f", minRating)
        val scope = area?.let { " ở $it" }.orEmpty()
        if (matched.isEmpty()) {
            return@withTimeout AssistantPresentation.create(
                text = "Chưa có sân nào đạt từ $starLabel sao trở lên$scope. Bạn thử hạ mức sao hoặc đổi quận nhé.",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
                checkedAtMillis = clock.now(),
                sourceVersion = "020",
                complete = page.complete && !page.capped,
            )
        }
        val cards = matched.map { v ->
            val parts = listOfNotNull(
                v.minPricePerHour?.let { "từ ${AssistantDisplay.money(it)}/giờ" },
                "★ ${String.format(Locale.forLanguageTag("vi-VN"), "%.1f", v.ratingAvg)} (${v.ratingCount} lượt)",
                v.districtName?.takeIf { districtId == null && it.isNotBlank() },
            )
            AssistantCard(v.name, parts.joinToString(" · "),
                AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = v.id), hourlyPrice = v.minPricePerHour)
        }
        AssistantPresentation.create(
            text = "${cards.size} sân đạt từ $starLabel sao trở lên$scope:",
            cards = cards,
            checkedAtMillis = clock.now(),
            sourceVersion = "020",
            complete = page.complete && !page.capped,
        )
    }

    private fun dayTitle(title: DayGroupTitle): String {
        fun name(day: java.time.DayOfWeek) = if (day == java.time.DayOfWeek.SUNDAY) "Chủ nhật" else "Thứ ${day.value + 1}"
        return when (title) {
            is DayGroupTitle.Single -> name(title.day)
            is DayGroupTitle.Pair -> "${name(title.first)}, ${name(title.second)}"
            is DayGroupTitle.Range -> "${name(title.from)} – ${name(title.to)}"
        }
    }

    override suspend fun myBookings(period: String?): AssistantPresentation {
        val now = clock.now()
        val zone = BookingWindow.ZONE
        val more = AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)
        val dates = try {
            MyBookingsAssistantUseCase.range(period, now)
        } catch (_: RuntimeException) {
            return AssistantPresentation.create("Hãy chọn khoảng ngày hợp lệ tối đa 366 ngày hoặc chia nhỏ báo cáo.",
                actions = listOf(more), checkedAtMillis = now, sourceVersion = "060", complete = true)
        }
        val report = DomainAssistantMyBookingsReader(bookings, session, clock).read(dates)
        val part = when (period?.substringAfter('_')) {
            "MORNING" -> 0..11 to "buổi sáng (00:00–12:00)"
            "AFTERNOON" -> 12..17 to "buổi chiều (12:00–18:00)"
            "EVENING" -> 18..23 to "buổi tối (18:00–24:00)"
            else -> null
        }
        val range = if (part == null) period else period?.substringBefore('_')
        val active = setOf(RefundPolicy.Status.PENDING, RefundPolicy.Status.CONFIRMED)

        val requestedStatus = when (range) {
            "CANCELLED" -> RefundPolicy.Status.CANCELLED to "đã hủy"
            "PENDING" -> RefundPolicy.Status.PENDING to "chờ xác nhận"
            "CONFIRMED" -> RefundPolicy.Status.CONFIRMED to "đã xác nhận"
            "COMPLETED" -> RefundPolicy.Status.COMPLETED to "đã hoàn thành"
            "REJECTED" -> RefundPolicy.Status.REJECTED to "bị từ chối"
            else -> null
        }
        val loaded = report.rows.filter { booking ->
            val start = Instant.ofEpochMilli(booking.startAtMillis).atZone(zone)
            when {
                part != null -> start.hour in part.first && booking.status in active
                requestedStatus != null -> booking.status == requestedStatus.first
                range == "UPCOMING" -> booking.status in active
                else -> true
            }
        }.let { rows ->
            when (range) {
                "RECENT" -> listOfNotNull(rows.maxByOrNull { it.createdAtMillis })
                "UPCOMING", "TODAY", "TOMORROW", "NEXT_WEEK", "THIS_WEEKEND" -> rows.sortedBy { it.startAtMillis }
                else -> rows.sortedByDescending { it.startAtMillis }
            }
        }
        val scope = "${AssistantDisplay.time(dates.from)} – ${AssistantDisplay.time(dates.until - 1)} (VN)"
        val cards = loaded.take(3).mapIndexed { index, booking ->
            AssistantCard("${index + 1}. ${booking.venueName}",
                "${AssistantDisplay.time(booking.startAtMillis)} · ${status(booking.status)}\n" +
                    "${BookingReportCalculator.payment(booking.paymentStatus)} · ${booking.finance?.total?.let(AssistantDisplay::money) ?: "Chưa rõ giá"}",
                AssistantAction(AssistantActionKind.OPEN_BOOKING_DETAIL, bookingId = booking.bookingId))
        }
        val summary = buildString {
            if (loaded.isEmpty()) append(if (report.complete) "Bạn không có đơn nào trong khoảng này." else "Chưa thấy đơn phù hợp trong phần đã tải.")
            else {
                append("Bạn có ${loaded.size} đơn")
                append(loaded.groupingBy { it.status }.eachCount().entries.joinToString(", ", " (", ")") { "${it.value} ${status(it.key).lowercase()}" })
                append(if (report.complete) "." else ". Kết quả đang hiển thị chưa đủ cả khoảng.")
                append("\n" + BookingReportCalculator.money(loaded))
            }
            append("\n$scope")
        }
        return AssistantPresentation.create(AssistantInput.truncate(summary, 490), cards = cards,
            actions = listOf(more), checkedAtMillis = report.checkedAt, sourceVersion = report.source, complete = report.complete)
    }

    override suspend fun quote(bookingId: String) =
        DomainAssistantPolicyReader(bookings, session, clock).quote(bookingId)

    override suspend fun validateAction(action: AssistantAction): Boolean = withTimeout(5_000) {
        when (action.kind) {
            AssistantActionKind.OPEN_SEARCH, AssistantActionKind.OPEN_MY_BOOKINGS -> true
            AssistantActionKind.OPEN_VENUE, AssistantActionKind.OPEN_BOOKING_GRID, AssistantActionKind.OPEN_RECURRING_BOOKING -> {
                val id = action.venueId?.takeIf { validId(it) } ?: return@withTimeout false
                if (venues.fetchStatusFromServer(id) != VenueAvailability.ACTIVE) return@withTimeout false
                if (action.kind == AssistantActionKind.OPEN_RECURRING_BOOKING)
                    return@withTimeout supportsRecurring(id)
                if (action.kind == AssistantActionKind.OPEN_BOOKING_GRID) {
                    val uid = session.currentUid() ?: return@withTimeout false
                    val window = BookingSearchWindow.parse(action.date, action.startTime, action.endTime) ?: return@withTimeout false
                    if (!window.isBookableAt(Instant.ofEpochMilli(clock.now()).atZone(ZoneId.of("Asia/Ho_Chi_Minh")))) return@withTimeout false
                    val court = action.courtId
                    if (court != null && (!validId(court) || action.matchedCourtName.isNullOrBlank() ||
                            action.matchedVenueName.isNullOrBlank() || action.quotedHourly == null)) return@withTimeout false
                    // An unnamed court still requires one active court free for the entire window.
                    val name = action.matchedVenueName.orEmpty()
                    val query = CourtSearchCriteria(keyword = name, requestedCourt = action.matchedCourtName,
                        boundedCandidates = true, window = window)
                    val page = searches.search(query, null).first { it.complete }
                    if (page.capped && court != null) return@withTimeout false
                    val results = page.venues
                    val fresh = results.singleOrNull { it.id == id } ?: return@withTimeout false
                    if (name.isNotBlank() && normalizedSearchText(fresh.name) != normalizedSearchText(name)) return@withTimeout false
                    if (court != null && (fresh.matchedCourtId != court ||
                            results.count { normalizedSearchText(it.name) == normalizedSearchText(name) } > 1)) return@withTimeout false
                    action.priceConstraint?.let { price ->
                        val amount = when (price.unit) {
                            "TOTAL" -> fresh.windowTotal
                            "HOUR" -> fresh.windowPricePerHour
                            else -> null
                        } ?: return@withTimeout false
                        if (price.minVnd?.let { amount < it } == true || price.maxVnd?.let { amount > it } == true)
                            return@withTimeout false
                    }
                    if (fresh.window != window || fresh.windowPricePerHour == null || session.currentUid() != uid) return@withTimeout false
                }
                true
            }
            AssistantActionKind.OPEN_BOOKING_DETAIL -> {
                val uid = session.currentUid() ?: return@withTimeout false
                val id = action.bookingId?.takeIf { validId(it) } ?: return@withTimeout false
                val booking = bookings.getBookingFromServer(id)
                session.currentUid() == uid && booking?.userId == uid && booking.bookingId == id
            }
            else -> false
        }
    }
    private fun validId(value: String) = value.matches(Regex("[A-Za-z0-9_-]{1,128}"))
    private fun status(value: RefundPolicy.Status) = when (value) {
        RefundPolicy.Status.HOLD -> "Đang giữ chỗ"; RefundPolicy.Status.PENDING -> "Chờ xác nhận"
        RefundPolicy.Status.CONFIRMED -> "Đã xác nhận"; RefundPolicy.Status.COMPLETED -> "Hoàn thành"
        RefundPolicy.Status.CANCELLED -> "Đã hủy"; RefundPolicy.Status.REJECTED -> "Bị từ chối"
        RefundPolicy.Status.EXPIRED -> "Hết hạn"; RefundPolicy.Status.NO_SHOW -> "Không đến sân"
    }
}
