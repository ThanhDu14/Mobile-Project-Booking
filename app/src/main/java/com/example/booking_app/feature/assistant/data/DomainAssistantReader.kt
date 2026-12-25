package com.example.booking_app.feature.assistant.data

import com.example.booking_app.core.assistant.*
import com.example.booking_app.feature.account.domain.DistrictRepository
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.schedule.BookingWindow
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.booking_management.domain.*
import com.example.booking_app.feature.booking.domain.repository.RecurringBookingRepository
import com.example.booking_app.feature.courtdetail.domain.VenueDetailRepository
import com.example.booking_app.feature.courtdetail.domain.model.VenueAvailability
import com.example.booking_app.feature.search.domain.*
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

/** Read-only business evidence stays on device. No booking/private records are sent to Gemini. */
class DomainAssistantReader @Inject constructor(
    private val searches: CourtSearchRepository,
    private val bookings: BookingManagementRepository,
    private val venues: VenueDetailRepository,
    private val session: SessionManager,
    private val clock: AppClock,
    private val recurring: RecurringBookingRepository,
    private val districts: DistrictRepository,
) : AssistantReader {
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
        if ((window != null && !window.isBookableAt(now)) ||
            (browseDay != null && !BookingWindow.isDateAllowed(browseDay, now.toLocalDate()))) {
            return@withTimeout AssistantPresentation.create(
                "Chọn giờ sắp tới trong vòng 30 ngày, từ 1 đến 4 giờ liên tục theo mốc 30 phút nhé.", sourceVersion = "040")
        }
        val nearest = patch.sort == "NEAREST"
        val nearby = AssistantAction(AssistantActionKind.OPEN_SEARCH, nearest = true)
        if (nearest && patch.districtId == null && patch.venueQuery == null && patch.amenityIds.isNullOrEmpty() &&
            patch.priceMin == null && patch.priceMax == null && window == null) return@withTimeout AssistantPresentation.create(
            "Nhấn Tìm sân gần tôi để xếp sân theo khoảng cách. Nếu không muốn chia sẻ vị trí, bạn có thể nhập tên quận.",
            actions = listOf(nearby), sourceVersion = "021")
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
        val selected = if (options.randomPick) listOfNotNull(candidates.randomOrNull()) else candidates.take(options.limit)
        val dayLabel = browseDay?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT))
        val windowLabel = window?.let {
            val day = it.date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT))
            "$day · ${it.start.format()}–${it.end.format()}"
        }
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
            val price = hourly?.let { "\nGiá tham khảo từ ${AssistantDisplay.money(it)}/giờ" }.orEmpty()
            val total = venue.windowTotal?.takeIf { window != null }?.let { "\nTổng tiền sân: ${AssistantDisplay.money(it)}" }.orEmpty()
            val rating = if (venue.ratingCount > 0 && venue.ratingAvg.isFinite() && venue.ratingAvg in 0.0..5.0)
                "\nĐánh giá ${String.format(Locale.forLanguageTag("vi-VN"), "%.1f", venue.ratingAvg)}/5 · ${venue.ratingCount} lượt" else "\nChưa có đánh giá"
            AssistantCard(venue.name, (venue.districtName ?: "") + price + total + rating +
                (if (patch.courtLabel != null) "\nChọn ${patch.courtLabel} và kiểm tra lại trên lưới." else "") +
                (if (series) {
                    if (action == null) "\nChưa xác minh được hỗ trợ đặt định kỳ."
                    else "\nChọn lịch định kỳ trên trang đặt sân. Chưa giữ chỗ."
                } else if (dayLabel != null) "\nChưa kiểm tra chỗ trống ngày $dayLabel."
                else if (window == null) "\nChọn ngày/giờ để kiểm tra giá và chỗ trống."
                else "\n$windowLabel\nCòn trống khi kiểm tra. Vui lòng xác nhận lại trên lưới."), action, hourlyPrice = hourly)
        }
        AssistantPresentation.create(
            if (series) "Kết quả tìm cơ sở. Chỉ cơ sở đã xác minh hỗ trợ mới có nút đặt định kỳ."
            else if (nearest) {
                val summary = if (cards.isEmpty()) "Chưa thấy sân phù hợp trong phần đã kiểm tra."
                    else "Có ${cards.size} gợi ý theo bộ lọc, chưa xếp theo khoảng cách."
                "$summary Nút Tìm sân gần tôi mở tìm kiếm riêng theo vị trí, bạn cần chọn lại bộ lọc."
            } else if (cards.isEmpty()) "Chưa có gợi ý${if (options.excludeVenueIds.isNotEmpty()) " khác" else ""} phù hợp trong phần đã kiểm tra. Bạn có thể đổi quận, bỏ lọc giá hoặc chọn giờ khác."
            else if (options.randomPick) "Mình chọn ngẫu nhiên một cơ sở trong danh sách đã tải. Bạn có thể mở xem giờ trống hoặc nhắn “sân khác”."
            else (if (patch.districtId == null && patch.venueQuery == null) "Bạn chưa nêu khu vực, mình gợi ý ${cards.size} cơ sở để tham khảo. " else "Mình gợi ý ${cards.size} cơ sở theo điều kiện bạn đã nêu. ") +
                (if (patch.sort == "PRICE_ASC") "Đang ưu tiên giá thấp. " else "Đang ưu tiên đánh giá hiện có. ") +
                (if (dayLabel != null) "Bạn muốn chơi từ mấy giờ đến mấy giờ ngày $dayLabel để mình kiểm tra sân trống?"
                else if (window == null && patch.districtId != null) "Bạn muốn chơi ngày nào, lúc mấy giờ?" else if (window == null) "Bạn muốn chơi ở quận nào, vào ngày/giờ nào?" else "Giá và lịch cần được kiểm tra lại khi bạn đặt."),
            cards = cards, actions = if (nearest) listOf(nearby) else if (cards.size < 3) listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)) else emptyList(),
            checkedAtMillis = clock.now(), sourceVersion = "Tìm sân 020", complete = page.complete && !page.capped)
    }
    /** A partial summary must stay bounded, even if a cursor repeats during a status change. */
    private suspend fun readTab(uid: String, tab: BookingTab): BookingPage {
        val rows = mutableListOf<BookingDetail>()
        val visited = mutableSetOf<String>()
        var cursor: String? = null
        repeat(3) {
            check(session.currentUid() == uid)
            val page = bookings.getPage(tab, cursor, 10)
            check(session.currentUid() == uid)
            rows += page.bookings.filter { it.userId == uid }
            val next = page.nextCursor ?: return BookingPage(rows, null)
            if (page.bookings.isEmpty() || !visited.add(next)) return BookingPage(rows, next)
            cursor = next
        }
        return BookingPage(rows, cursor)
    }

    override suspend fun myBookings(period: String?): AssistantPresentation = withTimeout(5_000) {
        val uid = session.currentUid() ?: throw AssistantFailure("UNAUTHENTICATED")
        val pages = coroutineScope { BookingTab.entries.map { tab -> async { readTab(uid, tab) } }.awaitAll() }
        check(session.currentUid() == uid)
        val now = clock.now()
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val exactDay = period?.takeIf { '-' in it }?.let { java.time.LocalDate.parse(it) }
        val part = when (period?.substringAfter('_')) {
            "MORNING" -> 0..11 to "buổi sáng (00:00–12:00)"
            "AFTERNOON" -> 12..17 to "buổi chiều (12:00–18:00)"
            "EVENING" -> 18..23 to "buổi tối (18:00–24:00)"
            else -> null
        }
        val range = if (part == null) period else period?.substringBefore('_')
        val active = setOf(RefundPolicy.Status.PENDING, RefundPolicy.Status.CONFIRMED)
        val week = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val requestedStatus = when (range) {
            "CANCELLED" -> RefundPolicy.Status.CANCELLED to "đã hủy"
            "PENDING" -> RefundPolicy.Status.PENDING to "chờ xác nhận"
            "CONFIRMED" -> RefundPolicy.Status.CONFIRMED to "đã xác nhận"
            "COMPLETED" -> RefundPolicy.Status.COMPLETED to "đã hoàn thành"
            else -> null
        }
        val loaded = pages.flatMap { it.bookings }.groupBy { it.bookingId }.values.map { versions -> versions.maxBy { it.updatedAtMillis } }.filter { booking ->
            val start = Instant.ofEpochMilli(booking.startAtMillis).atZone(zone)
            if (part != null && (start.hour !in part.first || booking.status !in active)) return@filter false
            val day = start.toLocalDate()
            if (requestedStatus != null) return@filter booking.status == requestedStatus.first
            if (exactDay != null) return@filter day == exactDay
            when (range) {
                "TODAY" -> day == today
                "TOMORROW" -> day == today.plusDays(1)
                "NEXT_WEEK" -> day >= week.plusDays(7) && day < week.plusDays(14)
                "THIS_WEEKEND" -> day >= week.plusDays(5) && day < week.plusDays(7)
                "THIS_WEEK" -> day >= week && day < week.plusDays(7)
                "UPCOMING" -> booking.startAtMillis >= now && booking.status in active
                else -> true
            }
        }.let { rows ->
            when (range) {
                "RECENT" -> listOfNotNull(rows.maxByOrNull { it.createdAtMillis })
                "UPCOMING", "TODAY", "TOMORROW", "NEXT_WEEK", "THIS_WEEKEND" -> rows.sortedBy { it.startAtMillis }
                else -> rows.sortedByDescending { it.startAtMillis }
            }
        }
        val scope = if (exactDay != null) "ngày " + exactDay.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT))
            else (part?.let { "chờ xác nhận hoặc đã xác nhận, bắt đầu vào ${it.second} " } ?: "") + when (range) {
            "RECENT" -> "được tạo gần nhất"
            "TODAY" -> "hôm nay"
            "TOMORROW" -> "ngày mai"
            "THIS_WEEK" -> "tuần này"
            "NEXT_WEEK" -> "tuần sau"
            "THIS_WEEKEND" -> "thứ Bảy và Chủ nhật tuần này"
            "UPCOMING" -> "sắp tới"
            else -> requestedStatus?.second ?: "phù hợp"
        }
        val complete = pages.all { it.nextCursor == null }
        val cards = loaded.take(3).map { booking -> AssistantCard(
            booking.venueSnapshot.name,
            "${AssistantDisplay.time(booking.startAtMillis)} · ${status(booking.status)}\nTổng tiền đơn: ${AssistantDisplay.money(booking.finance.total)}",
            AssistantAction(AssistantActionKind.OPEN_BOOKING_DETAIL, bookingId = booking.bookingId)) }
        AssistantPresentation.create(
            if (loaded.isEmpty()) "Không có đơn $scope trong phần đã tải. Mở Lịch đặt để xem đầy đủ các nhóm trạng thái."
            else "Có ${loaded.size} đơn $scope trong phần đã tải${if (complete) "." else "; chưa bao phủ toàn bộ lịch sử."} Dưới đây là ${cards.size} đơn. Trạng thái có thể thay đổi sau khi tải.",
            cards = cards, actions = listOf(AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)),
            checkedAtMillis = now, sourceVersion = "Lịch đặt 060", complete = complete)
    }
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
                session.currentUid() == uid && booking?.userId == uid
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
