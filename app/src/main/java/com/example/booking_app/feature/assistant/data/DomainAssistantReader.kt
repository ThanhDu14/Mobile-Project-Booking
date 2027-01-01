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
    override suspend fun namedDistrictId(name: String): String? =
        districts.activeDistricts().singleOrNull {
            it.isActive && AssistantSearchHints.normalize(it.name).removePrefix("quan ").removePrefix("huyen ") == name
        }?.id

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

    override suspend fun venuePrices(name: String): AssistantPresentation? = withTimeout(5_000) {
        val page = searches.search(CourtSearchCriteria(keyword = name, boundedCandidates = true), null).first { it.complete }
        val wanted = normalizedSearchText(name)
        val venue = page.venues.singleOrNull { normalizedSearchText(it.name) == wanted } ?: page.venues.singleOrNull()
            ?: return@withTimeout null
        val groups = PriceTableBuilder.build(venues.loadPriceRules(venue.id), null)
        val lines = groups.map { group ->
            val prices = group.rows.map { it.pricePerHour }
            val low = prices.min(); val high = prices.max()
            "${dayTitle(group.title)}: " + (if (low == high) AssistantDisplay.money(low) else
                "${AssistantDisplay.money(low).removeSuffix(" đ")}–${AssistantDisplay.money(high)}") + "/giờ"
        }
        val hours = (venues.observeVenue(venue.id, null).first() as? VenueResult.Found)?.venue?.let {
            val open = TimeOfDay.parse(it.openTime); val close = TimeOfDay.parseEnd(it.closeTime)
            if (open == null || close == null) null else "Mở cửa ${open.format()}–${close.format()}."
        }
        val text = (listOf(if (lines.isEmpty()) "${venue.name} chưa có bảng giá." else "Giá sân ${venue.name}:") + lines + listOfNotNull(hours)).joinToString("\n")
        AssistantPresentation.create(text, cards = listOf(AssistantCard(venue.name, "Xem bảng giá và chọn giờ",
            AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = venue.id), hourlyPrice = venue.minPricePerHour)),
            checkedAtMillis = clock.now(), sourceVersion = "030", complete = true)
    }

    override suspend fun venueInfo(name: String, aspect: VenueInfoAspect): AssistantPresentation? = withTimeout(5_000) {
        val page = searches.search(CourtSearchCriteria(keyword = name, boundedCandidates = true), null).first { it.complete }
        val wanted = normalizedSearchText(name)
        val venue = page.venues.singleOrNull { normalizedSearchText(it.name) == wanted }
            ?: page.venues.firstOrNull { normalizedSearchText(it.name).contains(wanted) }
            ?: page.venues.singleOrNull()
            ?: return@withTimeout null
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
            "Đánh giá: chưa có lượt đánh giá nào."
        }
        val priceLine = venue.minPricePerHour?.let { "Giá tham khảo: từ ${AssistantDisplay.money(it)}/giờ." }

        val distanceLine: String?
        val extraActions: List<AssistantAction>
        if (aspect == VenueInfoAspect.DISTANCE) {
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

        val reviewLines = if (aspect == VenueInfoAspect.RATING) {
            val latest = runCatching { reviewsSource?.latest(venue.id, 3).orEmpty() }.getOrDefault(emptyList())
            latest.mapNotNull { r ->
                val body = r.comment?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val snippet = AssistantInput.truncate(AssistantInput.redactContacts(body), 90)
                "• ${r.overall}★: “$snippet”"
            }.take(2)
        } else emptyList()

        val amenitiesLine = if (aspect == VenueInfoAspect.AMENITIES || aspect == VenueInfoAspect.ALL) {
            val names = detail?.amenities?.filter { it.isActive }?.map { it.name }.orEmpty()
            when {
                names.isNotEmpty() -> "Tiện ích: ${names.joinToString(", ")}."
                aspect == VenueInfoAspect.AMENITIES -> "Chưa có danh sách tiện ích chi tiết trên hệ thống; bạn mở chi tiết cơ sở để xem thêm."
                else -> null
            }
        } else null

        val courtsLine = if (aspect == VenueInfoAspect.COURTS || aspect == VenueInfoAspect.AMENITIES) {
            val activeCourts = runCatching { venues.loadCourts(venue.id).count { it.isActive } }.getOrNull()
            if (activeCourts != null && activeCourts > 0) "Quy mô: $activeCourts sân con đang hoạt động." else null
        } else null

        val lines = when (aspect) {
            VenueInfoAspect.DISTANCE -> listOfNotNull("${venue.name}:", distanceLine, addressLine)
            VenueInfoAspect.ADDRESS -> listOfNotNull("${venue.name}:", addressLine, hoursLine)
            VenueInfoAspect.RATING -> listOfNotNull("Đánh giá ${venue.name}:", ratingLine) + reviewLines
            VenueInfoAspect.AMENITIES -> listOfNotNull("Tiện ích ${venue.name}:", amenitiesLine, courtsLine, hoursLine)
            VenueInfoAspect.COURTS -> listOfNotNull("Thông tin ${venue.name}:", courtsLine, hoursLine, priceLine)
            VenueInfoAspect.ALL -> listOfNotNull("Thông tin ${venue.name}:", addressLine, ratingLine, hoursLine, priceLine, amenitiesLine)
        }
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
