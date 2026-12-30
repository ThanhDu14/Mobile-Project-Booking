package com.example.booking_app.feature.search.ui

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.booking_app.core.catalog.Amenity
import com.example.booking_app.core.catalog.CatalogRepository
import com.example.booking_app.core.catalog.District
import com.example.booking_app.core.location.GeoDistance
import com.example.booking_app.core.location.LocationProvider
import com.example.booking_app.core.network.AppError
import com.example.booking_app.core.network.FunctionHttpException
import com.example.booking_app.core.network.parseFunctionErrorCode
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.schedule.BookingWindow
import com.example.booking_app.core.schedule.SlotMath
import com.example.booking_app.core.schedule.TimeOfDay
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.session.SessionState
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.search.domain.AiCourtFilter
import com.example.booking_app.feature.search.domain.AiCourtParse
import com.example.booking_app.feature.search.domain.AiQueryHistory
import com.example.booking_app.feature.search.domain.AiSearchUsage
import com.example.booking_app.feature.search.domain.CourtAiApi
import com.example.booking_app.feature.search.domain.CourtSearchCriteria
import com.example.booking_app.feature.search.domain.CourtSearchRepository
import com.example.booking_app.feature.search.domain.CourtSearchSort
import com.example.booking_app.feature.search.domain.ReviewClaim
import com.example.booking_app.feature.search.domain.ReviewPreference
import com.example.booking_app.feature.search.domain.ReviewRecommendation
import com.example.booking_app.feature.search.domain.ReviewSource
import com.example.booking_app.feature.search.domain.Relaxation
import com.example.booking_app.feature.search.domain.RelaxationPlanner
import com.example.booking_app.feature.search.domain.SearchHistory
import com.example.booking_app.feature.search.domain.SearchHistoryEntry
import com.example.booking_app.feature.search.domain.SearchHistoryRepository
import com.example.booking_app.feature.search.domain.VoiceError
import com.example.booking_app.feature.search.domain.VoiceEvent
import com.example.booking_app.feature.search.domain.VoiceInput
import com.example.booking_app.feature.search.domain.model.HomeVenue
import com.example.booking_app.feature.search.domain.model.LatLng
import com.example.booking_app.feature.search.domain.map.CourtMap
import com.example.booking_app.feature.search.domain.map.MapViewport
import com.google.firebase.firestore.GeoPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** Giới hạn ký tự của câu hỏi AI (khớp `counterMaxLength` của ô nhập). */
private const val AI_INPUT_MAX = 200

/** Máy tính bảng: chọn sân từ danh sách thì phóng ít nhất tới mức thấy rõ khu phố. */
private const val LIST_FOCUS_ZOOM = 14.0

/** "Vị trí của tôi" chỉ tìm lại khi vị trí mới cách vị trí đã dùng hơn mức này (khoảng cách trên thẻ làm tròn 0,1 km). */
private const val RESEARCH_DISTANCE_METERS = 100.0

enum class SearchNotice { MAP_TOO_WIDE, MAP_DISTRICT_DROPPED, AI_ERROR, QUOTA, LOCKED, SOURCE_UNAVAILABLE, INVALID_WINDOW, INVALID_DATE, DROPPED_FILTERS, OFF_TOPIC, LOCATION_UNAVAILABLE, HISTORY_DATE_PAST, VOICE_NO_MATCH, VOICE_NETWORK }

data class CourtSearchUiState(
    val criteria: CourtSearchCriteria = CourtSearchCriteria(),
    val districts: List<District> = emptyList(),
    val amenities: List<Amenity> = emptyList(),
    val catalogReady: Boolean = false,
    val venues: List<HomeVenue> = emptyList(),
    val shownCount: Int = 20,
    val searchStartedAt: Long = 0L,
    val loading: Boolean = false,
    val complete: Boolean = true,
    val failed: Boolean = false,
    val capped: Boolean = false,
    val guest: Boolean = true,
    val aiInput: String = "",
    /** Câu đang nghe được, hiện tạm trong ô tìm; `null` khi không nghe. */
    val voiceText: String? = null,
    /** Khách bấm tìm mà không có sân trùng tên: phải đăng nhập mới tìm tiếp bằng cả câu. */
    val loginPrompt: Boolean = false,
    /** Lịch sử tìm kiếm trên Firestore (spec 020 US4), mới nhất trước; khách luôn rỗng. */
    val history: List<SearchHistoryEntry> = emptyList(),
    /** Micro ở ô AI (spec 022 US4): ẩn khi máy không có dịch vụ nhận dạng. */
    val voiceAvailable: Boolean = false,
    val listening: Boolean = false,
    /** Người dùng đã từ chối quyền micro: micro mờ, bấm thì gợi ý mở cài đặt. */
    val voiceDenied: Boolean = false,
    val aiBusy: Boolean = false,
    val reviewBusy: Boolean = false,
    val usage: AiSearchUsage? = null,
    val clarification: AiCourtParse? = null,
    val preference: ReviewPreference? = null,
    val recommendations: List<ReviewRecommendation> = emptyList(),
    /** Gợi ý nới điều kiện khi lần tìm có lọc ra 0 sân (spec 022 US6), tối đa 3, mỗi gợi ý có ≥ 1 sân. */
    val relaxations: List<Relaxation> = emptyList(),
    val notice: SearchNotice? = null,
    /** "Sân gần bạn" (spec 021 US4): trạng thái vị trí và vị trí đã lấy (chỉ dùng trên máy, FR-015). */
    val nearbyStatus: NearbyStatus = NearbyStatus.NEED_LOCATION,
    val nearbyLocation: LatLng? = null,
)

enum class NearbyStatus { NEED_LOCATION, LOCATING, UNAVAILABLE, READY }

/** Một đánh giá gốc: nguyên văn và chiều nhận định (`null` khi không rõ). */
data class ReviewSourceItem(val comment: String, val supports: Boolean?)

/** Lý do xin quyền vị trí: sắp xếp "Gần nhất" (020), "Vị trí của tôi" trên bản đồ, "Sân gần bạn" (021). */
enum class LocationReason { SORT, MAP, NEARBY }

/** Lệnh đưa bản đồ tới [center] một lần; [id] tăng mỗi lần để lệnh giống nhau vẫn được thực hiện lại. */
data class MapFocus(val center: LatLng, val zoom: Double, val id: Int)

/**
 * Trạng thái chế độ bản đồ (spec 021), tách khỏi [CourtSearchUiState] để kéo bản đồ không vẽ lại cả màn hình.
 * Giữ trong ViewModel nên mở chi tiết sân rồi quay lại vẫn đúng vùng, mức phóng và sân đang chọn (FR-009).
 */
data class CourtMapState(
    val visible: Boolean = false,
    val viewport: MapViewport? = null,
    val selectedId: String? = null,
    /** Sân được chạm trên bản đồ: thứ tự thẻ tính theo khoảng cách tới sân này và giữ nguyên khi vuốt (FR-008). */
    val cardAnchorId: String? = null,
    // Keep the original card order while the camera follows a swipe.
    val cardViewport: MapViewport? = null,
    val myLocation: LatLng? = null,
    /** Người dùng đã kéo/phóng sau lần tải gần nhất: hiện nút "Tìm ở khu vực này" khi có ích (FR-005). */
    val moved: Boolean = false,
    val focus: MapFocus? = null,
)

sealed interface CourtSearchEffect {
    data object ManualFilters : CourtSearchEffect
    /** Nghe xong: mở bàn phím để xem lại câu rồi bấm tìm. */
    data object VoiceDone : CourtSearchEffect
    data class Policy(val topic: String?) : CourtSearchEffect
    data class DropIn(val link: Uri) : CourtSearchEffect
    data class ChooseWindow(val date: LocalDate?, val suggestion: BookingSearchWindow? = null) : CourtSearchEffect
    /** Xin quyền vị trí; [reason] quyết định làm gì khi có kết quả ([CourtSearchViewModel.locationResult]). */
    data class RequestLocation(val reason: LocationReason = LocationReason.SORT) : CourtSearchEffect
    /** Đánh giá gốc đã qua SOURCE (kiểm tra phiên bản), hiển thị trong bottom sheet. */
    data class Sources(val venueId: String, val items: List<ReviewSourceItem>) : CourtSearchEffect
    data class Explanation(val venueId: String, val claims: List<ReviewClaim>) : CourtSearchEffect
}

@HiltViewModel
class CourtSearchViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: CourtSearchRepository,
    private val ai: CourtAiApi,
    private val catalog: CatalogRepository,
    private val location: LocationProvider,
    private val session: SessionManager,
    private val clock: AppClock,
    private val searchHistory: SearchHistoryRepository,
    private val voice: VoiceInput,
) : ViewModel() {
    private val searchVenues = com.example.booking_app.feature.search.domain.usecase.SearchVenues(repository)
    private val _state = MutableStateFlow(
        CourtSearchUiState(criteria = restoredCriteria(), aiInput = savedState.get<String>("aiInput")
            ?.takeIf { session.currentUid() != null && session.currentUid() == savedState.get<String>("aiDraftUid") }.orEmpty()),
    )
    val state = _state.asStateFlow()
    private val _effects = Channel<CourtSearchEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var searchJob: Job? = null
    private var submitJob: Job? = null
    private var recommendJob: Job? = null
    private var parseJob: Job? = null
    private var reviewJob: Job? = null
    private var usageJob: Job? = null
    private var usageUid: String? = null
    private var usageDay: LocalDate? = null
    private var historyJob: Job? = null
    private var voiceJob: Job? = null
    private var relaxJob: Job? = null
    private val _voiceLevel = MutableStateFlow(0f)

    /** Âm lượng micro 0..1 khi đang nghe; tách khỏi [state] vì cập nhật vài chục lần mỗi giây. */
    val voiceLevel = _voiceLevel.asStateFlow()
    private var origin: GeoPoint? = null
    private var locationEpoch = 0L

    /**
     * AI yêu cầu "Gần nhất" khi chưa có vị trí: chờ kết quả định vị rồi mới lưu lịch sử một lần (có vị trí thì lưu bản
     * "Gần nhất", không có thì lưu bản theo đánh giá), thay vì lưu cả hai.
     */
    private var recordWhenLocated = false
    private var focusId = 0

    private val _map = MutableStateFlow(CourtMapState(visible = savedState["mapVisible"] ?: false))
    val map: StateFlow<CourtMapState> = _map.asStateFlow()
    private var searchGeneration = 0

    init {
        _state.update { it.copy(voiceAvailable = voice.isAvailable()) }
        loadCatalog()
        viewModelScope.launch {
            session.sessionState.filter { it is SessionState.SignedIn || it is SessionState.SignedOut }
                .map { (it as? SessionState.SignedIn)?.uid }.distinctUntilChanged().collect { uid ->
                parseJob?.cancel()
                stopVoice()
                recommendJob?.cancel()
                reviewJob?.cancel()
                _state.update { it.copy(
                    guest = uid == null, usage = null, aiBusy = false, reviewBusy = false,
                    preference = null, recommendations = emptyList(), clarification = null,
                    aiInput = if (uid == null) "" else it.aiInput, notice = null,
                    loginPrompt = false,
                ) }
                if (uid == null || savedState.get<String>("aiDraftUid") != uid) {
                    savedState["aiInput"] = ""
                    _state.update { it.copy(aiInput = "") }
                }
                savedState["aiDraftUid"] = uid
                observeHistory(uid)
                refreshUsage()
            }
        }
        search()
    }

    fun today(): LocalDate = now().toLocalDate()

    fun loadCatalog() = viewModelScope.launch {
        try {
            val districts = catalog.districts().filter { it.isActive }
            val amenities = catalog.amenities().filter { it.isActive }
            _state.update { it.copy(districts = districts, amenities = amenities, catalogReady = true) }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // The next filter interaction can retry loading the catalog.
        }
    }

    fun keyword(value: String) {
        if (value == state.value.criteria.keyword) return
        change(state.value.criteria.copy(keyword = value), preference = null, debounce = true)
    }

    fun district(id: String?) {
        change(state.value.criteria.copy(districtId = id))
        recordSearch()
    }

    fun amenities(ids: Set<String>) {
        change(state.value.criteria.copy(amenityIds = ids))
        recordSearch()
    }

    fun price(min: Long?, max: Long?) {
        change(state.value.criteria.copy(priceMin = min, priceMax = max))
        recordSearch()
    }

    fun timeChoices(day: LocalDate, start: TimeOfDay?): List<TimeOfDay> {
        val instant = now()
        return (0..48).map { TimeOfDay(it * 30) }.filter { time ->
            if (start != null) BookingSearchWindow(day, start, time).isBookableAt(instant)
            else time.minutes <= 1380 && BookingSearchWindow(day, time, time.plusMinutes(60)).isBookableAt(instant)
        }
    }

    suspend fun previewCount(criteria: CourtSearchCriteria): Int? {
        delay(400)
        return try {
            repository.count(criteria)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    fun applyFilters(districtId: String?, min: Long?, max: Long?, amenities: Set<String>, window: BookingSearchWindow?): Boolean {
        if (min != null && max != null && min > max) return false
        if (window != null && !window.isBookableAt(now())) return false
        change(state.value.criteria.copy(districtId = districtId, priceMin = min, priceMax = max,
            amenityIds = amenities, window = window))
        recordSearch()
        return true
    }

    fun window(window: BookingSearchWindow?): Boolean {
        if (window != null && !window.isBookableAt(now())) {
            _state.update { it.copy(notice = SearchNotice.INVALID_WINDOW) }
            return false
        }
        change(state.value.criteria.copy(window = window))
        recordSearch()
        return true
    }

    fun lockSeconds(usage: AiSearchUsage?): Long = usage?.lockedUntil?.let { value ->
        runCatching { ((Instant.parse(value).toEpochMilli() - clock.now() + 999) / 1000).coerceAtLeast(0) }
            .getOrDefault(0)
    } ?: 0

    fun sort(sort: CourtSearchSort) {
        if (sort != CourtSearchSort.NEAREST) {
            change(state.value.criteria.copy(sort = sort))
            recordSearch()
            return
        }
        if (!location.hasPermission()) {
            _effects.trySend(CourtSearchEffect.RequestLocation(LocationReason.SORT))
            return
        }
        withCurrentLocation { point ->
            if (point == null) {
                _state.update { it.copy(notice = SearchNotice.LOCATION_UNAVAILABLE) }
                recordPendingAiSearch()
            } else {
                origin = point
                change(state.value.criteria.copy(sort = sort))
                recordSearch()
            }
        }
    }

    fun clearFilters() {
        val current = state.value.criteria
        change(CourtSearchCriteria(keyword = current.keyword, districtId = current.districtId, sort = current.sort), null)
        recordSearch()
    }

    fun removePreference() {
        recommendJob?.cancel()
        reviewJob?.cancel()
        _state.update { it.copy(preference = null, recommendations = emptyList(), reviewBusy = false) }
    }

    fun retry() = search()

    /**
     * Bấm tìm trên bàn phím. Có sân khớp tên thì đó là kết quả và được lưu vào lịch sử (FR-021). Không có thì đọc cả
     * câu thành bộ lọc (spec 022), nên người chỉ gõ tên sân không phải chờ và không tốn lượt AI.
     */
    fun submitKeyword() {
        submitJob?.cancel()
        search()
        val query = state.value.criteria.keyword.trim()
        if (query.isEmpty()) {
            recordSearch()
            return
        }
        val generation = searchGeneration
        submitJob = viewModelScope.launch {
            val done = state.first {
                generation != searchGeneration || it.failed || it.venues.isNotEmpty() || (it.complete && !it.loading)
            }
            if (generation != searchGeneration || done.failed) return@launch
            if (done.venues.isNotEmpty()) recordSearch() else understand(query, generation)
        }
    }

    private suspend fun understand(query: String, generation: Int) {
        if (session.currentUid() == null) {
            _state.update { it.copy(loginPrompt = true) }
            return
        }
        // Câu trước còn đang chờ máy chủ: đợi xong mới gửi, mỗi lúc chỉ một yêu cầu (FR-002).
        state.first { !it.aiBusy || generation != searchGeneration }
        if (generation != searchGeneration) return
        val usage = state.value.usage
        val blocked = when {
            lockSeconds(usage) > 0 -> SearchNotice.LOCKED
            usage?.remaining == 0 -> SearchNotice.QUOTA
            else -> null
        }
        if (blocked != null) {
            _state.update { it.copy(notice = blocked) }
            return
        }
        input(query)
        submitAi()
    }

    /**
     * Lưu bộ điều kiện hiện tại vào lịch sử (FR-021): chỉ khi đã đăng nhập và có từ khóa hợp lệ
     * hoặc ít nhất một bộ lọc. Lỗi ghi (mất mạng, Rules) không ảnh hưởng việc tìm.
     */
    fun recordSearch() {
        val uid = session.currentUid() ?: return
        val criteria = state.value.criteria
        if (!SearchHistory.worthSaving(criteria)) return
        val current = state.value.history
        val prune = current.size >= SearchHistory.LIMIT && current.none { it.id == SearchHistory.idOf(criteria) }
        viewModelScope.launch {
            try {
                searchHistory.record(uid, criteria, prune)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // History is best effort; the search itself already ran.
            }
        }
    }

    /**
     * Chạy lại một mục lịch sử (FR-023, US4-3): khung giờ đã qua bị bỏ kèm thông báo "Ngày đã qua";
     * quận/tiện ích không còn trong danh mục bị bỏ kèm thông báo chung. Mục được đưa lên đầu.
     */
    fun applyHistory(entry: SearchHistoryEntry) {
        val current = state.value
        var criteria = entry.criteria
        var notice: SearchNotice? = null
        val window = criteria.window
        if (window != null && !window.isBookableAt(now())) {
            criteria = criteria.copy(window = null)
            notice = SearchNotice.HISTORY_DATE_PAST
        }
        if (current.catalogReady) {
            val district = criteria.districtId?.takeIf { id -> current.districts.any { it.id == id } }
            val amenities = criteria.amenityIds.filter { id -> current.amenities.any { it.id == id } }.toSet()
            if (district != criteria.districtId || amenities != criteria.amenityIds) {
                criteria = criteria.copy(districtId = district, amenityIds = amenities)
                notice = notice ?: SearchNotice.DROPPED_FILTERS
            }
        }
        // Vị trí không được lưu (FR-014): thiếu vị trí hiện tại thì sắp xếp theo đánh giá.
        if (criteria.sort == CourtSearchSort.NEAREST && origin == null) {
            criteria = criteria.copy(sort = CourtSearchSort.RATING)
        }
        change(criteria, preference = null)
        notice?.let { value -> _state.update { it.copy(notice = value) } }
        recordSearch()
    }

    fun deleteHistory(id: String) {
        val uid = session.currentUid() ?: return
        _state.update { it.copy(history = it.history.filterNot { entry -> entry.id == id }) }
        viewModelScope.launch {
            try {
                searchHistory.delete(uid, id)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The listener restores the entry if the delete did not reach the server.
            }
        }
    }

    fun clearHistory() {
        val uid = session.currentUid() ?: return
        val ids = state.value.history.map { it.id }
        _state.update { it.copy(history = emptyList()) }
        viewModelScope.launch {
            try {
                searchHistory.clear(uid, ids)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The listener restores the entries if the delete did not reach the server.
            }
        }
    }

    private fun observeHistory(uid: String?) {
        historyJob?.cancel()
        _state.update { it.copy(history = emptyList()) }
        if (uid == null) return
        historyJob = viewModelScope.launch {
            try {
                searchHistory.observe(uid).collect { entries ->
                    if (session.currentUid() == uid) _state.update { it.copy(history = entries) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Without history the search screen keeps working.
            }
        }
    }

    fun loadMore() {
        _state.update { if (it.shownCount > it.venues.size || (it.complete && it.shownCount == it.venues.size)) it
            else it.copy(shownCount = it.shownCount + 20) }
    }

    fun input(value: String) {
        if (session.currentUid() == null || value == state.value.aiInput) return
        savedState["aiDraftUid"] = session.currentUid()
        savedState["aiInput"] = value
        _state.update {
            it.copy(
                aiInput = value, clarification = null, notice = null,
            )
        }
    }

    /** Quay lại màn hình (có thể từ Cài đặt): quyền đã bật thì bỏ trạng thái micro mờ. */
    fun voicePermissionChecked(granted: Boolean) {
        if (granted && state.value.voiceDenied) _state.update { it.copy(voiceDenied = false) }
    }

    /** Kết quả xin quyền micro; `true` thì bắt đầu nghe luôn. */
    fun voicePermission(granted: Boolean) {
        _state.update { it.copy(voiceDenied = !granted) }
        if (granted) startVoice()
    }

    /**
     * Nghe một câu và điền vào ô tìm (spec 022 US4). Không tự gửi nên không tốn lượt AI.
     * Bấm micro lần nữa thì dừng và giữ phần đã nghe. Lỗi nhận dạng giữ lại chữ cũ và hiện gợi ý gõ tay.
     */
    fun toggleVoice() {
        if (state.value.listening) finishVoice() else startVoice()
    }

    /** Dừng nghe và giữ phần đã nghe được trong ô tìm. */
    fun finishVoice() {
        val heard = state.value.voiceText
        stopVoice()
        useVoiceText(heard)
    }

    private fun useVoiceText(text: String?) {
        if (text.isNullOrBlank()) return
        keyword(text)
        _effects.trySend(CourtSearchEffect.VoiceDone)
    }

    fun stopVoice() {
        voiceJob?.cancel()
        voiceJob = null
        _voiceLevel.value = 0f
        _state.update { it.copy(listening = false, voiceText = null) }
    }

    private fun hear(text: String) {
        val value = text.take(AI_INPUT_MAX)
        input(value)
        _state.update { it.copy(voiceText = value) }
    }

    private fun startVoice() {
        if (session.currentUid() == null || !state.value.voiceAvailable || state.value.aiBusy) return
        voiceJob?.cancel()
        val before = state.value.aiInput
        _state.update { it.copy(listening = true, notice = null, clarification = null) }
        voiceJob = viewModelScope.launch {
            try {
                voice.listen().collect { event ->
                    when (event) {
                        VoiceEvent.Ready -> Unit
                        is VoiceEvent.Level -> _voiceLevel.value = event.value
                        is VoiceEvent.Partial -> hear(event.text)
                        is VoiceEvent.Final -> {
                            hear(event.text)
                            useVoiceText(state.value.voiceText)
                        }
                        is VoiceEvent.Error -> {
                            input(before)
                            _state.update { it.copy(notice = if (event.kind == VoiceError.NETWORK) {
                                SearchNotice.VOICE_NETWORK
                            } else SearchNotice.VOICE_NO_MATCH) }
                        }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                input(before)
                _state.update { it.copy(notice = SearchNotice.VOICE_NO_MATCH) }
            } finally {
                _voiceLevel.value = 0f
                _state.update { it.copy(listening = false, voiceText = null) }
            }
        }
    }

    fun submitAi() {
        val uid = session.currentUid() ?: return
        val current = state.value
        val query = current.aiInput.trim()
        if (current.aiBusy || current.usage?.remaining == 0 || lockSeconds(current.usage) > 0 ||
            query.isEmpty() || current.aiInput.codePointCount(0, current.aiInput.length) > AI_INPUT_MAX) return
        val generation = searchGeneration
        // Gửi khi micro còn nghe: dừng trước, nếu không kết quả nhận dạng đến muộn sẽ ghi đè câu đã gửi và xóa
        // câu hỏi chọn ngày AI vừa trả về.
        if (current.listening) stopVoice()
        _state.update { it.copy(aiBusy = true, clarification = null, notice = null) }
        parseJob = viewModelScope.launch {
            try {
                val response = ai.parse(AiQueryHistory.mask(query))
                if (session.currentUid() != uid) return@launch
                usageJob?.cancel()
                _state.update { it.copy(usage = response.usage) }
                if (generation != searchGeneration || state.value.aiInput.trim() != query) return@launch
                when (response.result.intent) {
                    "faq" -> _effects.send(CourtSearchEffect.Policy(response.result.faqTopic))
                    "off_topic" -> _state.update { it.copy(notice = SearchNotice.OFF_TOPIC) }
                    "unclear" -> {
                        if ("WINDOW_TOO_SHORT" in response.result.dropped && response.result.filter?.type != "DROP_IN") {
                            applyAi(response.result)
                            _state.update { it.copy(notice = SearchNotice.INVALID_WINDOW) }
                            _effects.send(CourtSearchEffect.ChooseWindow(BookingSearchWindow.parseDate(response.result.filter?.date)))
                        } else _state.update { it.copy(
                            clarification = response.result,
                            notice = if ("INVALID_DATE" in response.result.dropped) SearchNotice.INVALID_DATE else null,
                        ) }
                    }
                    else -> applyAi(response.result)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (session.currentUid() == uid) {
                    if (error == AppError.Locked || error == AppError.NotSignedIn || error == AppError.AccountDeleted) return@launch
                    val notice = aiNotice(error)
                    if (notice == SearchNotice.QUOTA) _state.update {
                        val usage = it.usage ?: AiSearchUsage(0, 0, 10)
                        it.copy(usage = usage.copy(attempts = usage.limit))
                    }
                    if (generation == searchGeneration && state.value.aiInput.trim() == query) {
                        _state.update { it.copy(notice = notice) }
                    }
                    refreshUsage()
                }
            } finally {
                if (session.currentUid() == uid) _state.update { it.copy(aiBusy = false) }
            }
        }
    }

    fun clarificationDates(result: AiCourtParse): List<LocalDate> {
        val filter = result.filter
        val choices = filter?.dateChoices.orEmpty().mapNotNull(BookingSearchWindow::parseDate)
        if (choices.isNotEmpty()) return choices
        BookingSearchWindow.parseDate(filter?.date)?.let { return listOf(it) }
        val today = today()
        val saturday = today.plusDays(((6 - today.dayOfWeek.value + 7) % 7).toLong())
        return (listOf(today, today.plusDays(1), saturday)).distinct().filter { it != today || periodWindow(it, filter?.partOfDay ?: "EVENING") != null }
    }

    fun availablePeriods(result: AiCourtParse): List<String> {
        val filter = result.filter ?: return emptyList()
        val date = BookingSearchWindow.parseDate(filter.date) ?: return emptyList()
        if (filter.start != null || filter.dateChoices.isNotEmpty()) return emptyList()
        return listOf("MORNING", "AFTERNOON", "EVENING").filter { periodWindow(date, it) != null }
    }

    fun clarify(date: LocalDate, period: String? = null) {
        val result = state.value.clarification ?: return
        _state.update { it.copy(notice = null) }
        val filter = result.filter ?: AiCourtFilter()
        val dateKey = date.format(DateTimeFormatter.BASIC_ISO_DATE)
        val requested = BookingSearchWindow.parse(dateKey, filter.start, filter.end)?.takeIf {
            it.isBookableAt(now()) || it.end.minutes - it.start.minutes > SlotMath.MAX_SINGLE_MINUTES
        }
        val window = requested ?: periodWindow(date, period ?: filter.partOfDay ?: "EVENING")
        if (window == null && filter.type != "DROP_IN") {
            useManualClarification()
            return
        }
        applyAi(result.copy(filter = filter.copy(
            date = dateKey, dateChoices = emptyList(), start = window?.start?.toHhmm(), end = window?.end?.toHhmm(),
            partOfDay = period ?: filter.partOfDay ?: "EVENING",
        )))
    }

    fun useManualClarification() {
        val result = state.value.clarification ?: return
        _state.update { it.copy(notice = null) }
        if (result.filter?.type == "DROP_IN") {
            applyAi(result)
            return
        }
        applyAi(result.copy(filter = result.filter?.copy(date = null, start = null, end = null)))
        _effects.trySend(CourtSearchEffect.ManualFilters)
    }

    fun explain(venueId: String) {
        val current = state.value
        val preference = current.preference ?: return
        val recommendation = current.recommendations.firstOrNull { it.venueId == venueId } ?: return
        runReviewAction(venueId) {
            val explanation = ai.explain(venueId, preference, recommendation.sources)
            CourtSearchEffect.Explanation(venueId, explanation.claims) to explanation.usage
        }
    }

    /** Mở một nguồn, ví dụ từ một dòng trong "Vì sao phù hợp?". */
    fun source(venueId: String, source: ReviewSource, supports: Boolean? = null) {
        runReviewAction(venueId) {
            CourtSearchEffect.Sources(venueId, listOf(ReviewSourceItem(ai.source(venueId, source), supports))) to null
        }
    }

    /** Mở mọi nguồn của một đề xuất (tối đa 3). Nguồn nào hết hiệu lực thì cả đề xuất bị bỏ như trước. */
    fun sources(venueId: String) {
        val recommendation = state.value.recommendations.firstOrNull { it.venueId == venueId } ?: return
        runReviewAction(venueId) {
            val items = recommendation.sources.map { source ->
                ReviewSourceItem(
                    ai.source(venueId, source),
                    recommendation.quotes.firstOrNull { it.reviewId == source.reviewId }?.supports,
                )
            }
            CourtSearchEffect.Sources(venueId, items) to null
        }
    }

    fun refreshUsageOnResume() {
        val uid = session.currentUid() ?: return
        if (usageUid == uid && usageDay == today() && usageJob?.isActive == true) return
        refreshUsage()
    }

    fun refreshUsage() {
        usageJob?.cancel()
        val uid = session.currentUid() ?: return
        usageUid = uid
        usageDay = today()
        usageJob = viewModelScope.launch {
            try {
                val usage = ai.usage()
                if (session.currentUid() == uid) _state.update { it.copy(usage = usage) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // A failed usage read leaves the manual search available.
            }
        }
    }

    private fun runReviewAction(
        venueId: String,
        request: suspend () -> Pair<CourtSearchEffect, AiSearchUsage?>,
    ) {
        val uid = session.currentUid() ?: return
        if (state.value.reviewBusy || state.value.recommendations.none { it.venueId == venueId }) return
        val generation = searchGeneration
        _state.update { it.copy(reviewBusy = true, notice = null) }
        reviewJob = viewModelScope.launch {
            try {
                val (effect, usage) = request()
                if (session.currentUid() != uid || generation != searchGeneration || state.value.preference == null) return@launch
                if (usage != null) {
                    usageJob?.cancel()
                    _state.update { it.copy(usage = usage) }
                }
                _effects.send(effect)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (generation == searchGeneration && session.currentUid() == uid) {
                    val notice = aiNotice(error)
                    _state.update { it.copy(notice = notice, recommendations =
                        if (notice == SearchNotice.SOURCE_UNAVAILABLE) it.recommendations.filterNot { item -> item.venueId == venueId }
                        else it.recommendations) }
                    refreshUsage()
                }
            } finally {
                if (generation == searchGeneration && session.currentUid() == uid) _state.update { it.copy(reviewBusy = false) }
            }
        }
    }

    private fun applyAi(result: AiCourtParse) {
        val filter = result.filter ?: AiCourtFilter()
        if (filter.type == "DROP_IN") {
            _state.update { it.copy(clarification = null, notice = if (result.dropped.isEmpty()) null else SearchNotice.DROPPED_FILTERS) }
            _effects.trySend(CourtSearchEffect.DropIn(dropInLink(filter)))
            return
        }
        val requestedSort = CourtSearchSort.entries.firstOrNull { it.name == filter.sort } ?: CourtSearchSort.RATING
        val current = state.value
        val district = filter.districtId?.takeIf { id -> !current.catalogReady || current.districts.any { it.id == id } }
        val amenities = filter.amenityIds.filter { id ->
            !current.catalogReady || current.amenities.any { it.id == id }
        }.toSet()
        val requestedWindow = BookingSearchWindow.parse(filter.date, filter.start, filter.end)
        val time = now()
        val window = requestedWindow?.takeIf { it.isBookableAt(time) }
        // A whole morning or afternoon from 022 can exceed the maximum for one booking.
        // Offer a valid sub-window for confirmation, including when the user specified both ends.
        val suggestion = requestedWindow?.takeIf {
            it.end.minutes - it.start.minutes > SlotMath.MAX_SINGLE_MINUTES
        }?.let { it.copy(end = it.start.plusMinutes(SlotMath.MAX_SINGLE_MINUTES)) }
            ?.takeIf { it.isBookableAt(time) }
        val dropped = result.dropped.isNotEmpty() || district != filter.districtId ||
            amenities.size != filter.amenityIds.size || (requestedWindow != null && window == null)
        val criteria = CourtSearchCriteria(
            keyword = filter.keyword.orEmpty(),
            districtId = district,
            priceMin = filter.priceMin,
            priceMax = filter.priceMax,
            amenityIds = amenities,
            window = window,
            sort = if (requestedSort == CourtSearchSort.NEAREST && origin == null) CourtSearchSort.RATING else requestedSort,
        )
        change(criteria, ReviewPreference.entries.firstOrNull { it.name == result.preference })
        if (dropped) _state.update { it.copy(notice = if ("INVALID_DATE" in result.dropped) SearchNotice.INVALID_DATE else SearchNotice.DROPPED_FILTERS) }
        if (suggestion != null) {
            _state.update { it.copy(notice = SearchNotice.INVALID_WINDOW) }
            _effects.trySend(CourtSearchEffect.ChooseWindow(suggestion.date, suggestion))
        }
        // AI-filled filters are saved like a manual search (spec 020 US4), not the question itself.
        if (requestedSort == CourtSearchSort.NEAREST && origin == null) {
            recordWhenLocated = true
            sort(requestedSort)
        } else if (suggestion == null) recordSearch()
    }

    private fun change(
        requested: CourtSearchCriteria,
        preference: ReviewPreference? = state.value.preference,
        debounce: Boolean = false,
    ) {
        // Mọi đường vào (hộp giá, bảng lọc, AI, lịch sử, gợi ý nới) đều qua đây nên giá luôn lưu được vào lịch sử.
        val criteria = requested.withRoundedPrices()
        // Người dùng đổi điều kiện khác trong lúc chờ vị trí: lần lưu đang chờ không còn đúng.
        recordWhenLocated = false
        save(criteria)
        _state.update { it.copy(criteria = criteria, preference = preference, clarification = null, notice = null,
            loginPrompt = false) }
        _map.update { it.copy(moved = false, selectedId = null, cardAnchorId = null, cardViewport = null) }
        search(debounce)
    }

    private fun search(debounce: Boolean = false) {
        searchJob?.cancel()
        recommendJob?.cancel()
        reviewJob?.cancel()
        relaxJob?.cancel()
        val started = clock.elapsedRealtime()
        val generation = ++searchGeneration
        val criteria = state.value.criteria
        val preference = state.value.preference
        _state.update { it.copy(
            venues = emptyList(), shownCount = 20, loading = true, complete = false, searchStartedAt = started,
            failed = false, capped = false, recommendations = emptyList(), reviewBusy = false,
            relaxations = emptyList(),
        ) }
        searchJob = viewModelScope.launch {
            if (debounce) delay(300)
            var requestedRecommendations = false
            try {
                var firstPage = true
                searchVenues(criteria, origin).collect { page ->
                    if (generation != searchGeneration) return@collect
                    _state.update { it.copy(
                        venues = page.venues, loading = page.venues.isEmpty() && !page.complete,
                        complete = page.complete, capped = page.capped,
                    ) }
                    if (firstPage && (page.complete || page.venues.isNotEmpty())) {
                        if (com.example.booking_app.BuildConfig.DEBUG) {
                            android.util.Log.d("SearchTiming", "firstPageMs=" + (clock.elapsedRealtime() - started))
                        }
                        firstPage = false
                    }
                    if (!requestedRecommendations && preference != null && state.value.preference == preference &&
                        page.venues.isNotEmpty() && (page.venues.size >= 30 || page.complete)) {
                        requestedRecommendations = true
                        recommend(preference, page.venues.take(30).map { it.id }, generation)
                    }
                    // Suspend the upstream Firestore flow until another page is actually needed.
                    // The map and recommendations need candidates beyond the visible list.
                    if (!page.complete && page.venues.size >= state.value.shownCount &&
                        (preference == null || requestedRecommendations)) {
                        combine(state, _map) { ui, map ->
                            map.visible || ui.shownCount > page.venues.size ||
                                (!criteria.hasFilters() && ui.nearbyStatus == NearbyStatus.READY)
                        }.first { it }
                    }
                }
                val done = state.value
                if (generation == searchGeneration && done.complete && done.venues.isEmpty() && criteria.hasFilters()) {
                    suggestRelaxations(criteria, generation)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                if (generation == searchGeneration) _state.update { it.copy(loading = false, failed = true) }
            }
        }
    }

    /** Bấm một gợi ý nới điều kiện: áp dụng như đổi bộ lọc bằng tay (chip đổi theo, sửa tiếp được). */
    /** Chuyển Danh sách / Bản đồ (FR-001). Hai chế độ dùng chung tiêu chí và kết quả nên không mất bộ lọc. */
    fun showMap(visible: Boolean) {
        savedState["mapVisible"] = visible
        _map.update {
            if (visible) it.copy(visible = true) else it.copy(visible = false, selectedId = null, cardAnchorId = null)
        }
    }

    /** Bản đồ báo vùng đang xem; [byUser] khi người dùng kéo/phóng (không tự tải lại, FR-004). */
    fun mapMoved(viewport: MapViewport, byUser: Boolean) {
        if (byUser && state.value.notice == SearchNotice.MAP_TOO_WIDE) {
            _state.update { it.copy(notice = null) }
        }
        _map.update { it.copy(viewport = viewport, moved = it.moved || byUser,
            cardViewport = if (byUser) null else it.cardViewport) }
    }

    /** Only the visible region and marker are restored, never permission, GPS fix or distances. */
    fun restoreMap(viewport: MapViewport, selected: String?) {
        if (map.value.viewport != null) return
        _map.update { it.copy(visible = true, viewport = viewport, selectedId = selected, cardAnchorId = selected) }
    }

    /**
     * Chạm marker ([fromCard] = false) đặt lại thứ tự thẻ quanh sân đó (FR-007); vuốt thẻ ([fromCard] = true) chỉ đổi
     * marker được làm nổi bật (FR-008); `null` khi chạm vùng trống thì ẩn thẻ (FR-010).
     */
    fun selectVenue(id: String?, fromCard: Boolean = false) {
        _map.update {
            when {
                id == null -> it.copy(selectedId = null, cardAnchorId = null, cardViewport = null)
                fromCard -> {
                    val position = state.value.venues.firstOrNull { venue -> venue.id == id }?.position
                    val focus = position?.let { point ->
                        MapFocus(point, it.viewport?.zoom ?: CourtMap.DEFAULT_ZOOM, ++focusId)
                    }
                    it.copy(selectedId = id, cardViewport = it.cardViewport ?: it.viewport, focus = focus)
                }
                else -> it.copy(selectedId = id, cardAnchorId = id, cardViewport = null)
            }
        }
    }

    /**
     * Máy tính bảng: chạm thẻ trong danh sách là chọn sân (spec 021 FR-023): marker nổi bật, thẻ tóm tắt hiện, bản đồ
     * di tới sân với mức phóng ít nhất [LIST_FOCUS_ZOOM] (giữ mức đang xem nếu đã gần hơn).
     */
    fun selectFromList(id: String) {
        val position = state.value.venues.firstOrNull { it.id == id }?.position
        _map.update {
            val zoom = maxOf(it.viewport?.zoom ?: CourtMap.DEFAULT_ZOOM, LIST_FOCUS_ZOOM)
            it.copy(
                visible = true,
                selectedId = id,
                cardAnchorId = id,
                cardViewport = null,
                focus = position?.let { p -> MapFocus(p, zoom, ++focusId) } ?: it.focus,
            )
        }
    }

    /**
     * "Tìm ở khu vực này" (FR-005): kết quả đã gồm mọi sân khớp bộ lọc nên chỉ cần bỏ lọc quận (kèm thông báo) để
     * bản đồ hiện đủ sân trong vùng đang xem.
     */
    fun searchThisArea() {
        val criteria = state.value.criteria
        if (criteria.districtId == null) {
            _map.update { it.copy(moved = false) }
            return
        }
        val region = map.value.viewport
        if (region != null && CourtMap.meters(LatLng(region.north, region.east),
                LatLng(region.south, region.west)) > 30_000.0) {
            _state.update { it.copy(notice = SearchNotice.MAP_TOO_WIDE) }
            return
        }
        change(criteria.copy(districtId = null))
        _state.update { it.copy(notice = SearchNotice.MAP_DISTRICT_DROPPED) }
        recordSearch()
    }

    /** "Vị trí của tôi" (FR-011, FR-012): chỉ xin quyền khi người dùng bấm. */
    fun locateOnMap() {
        if (!location.hasPermission()) {
            _effects.trySend(CourtSearchEffect.RequestLocation(LocationReason.MAP))
            return
        }
        withCurrentLocation { point ->
            if (point == null) {
                _state.update { it.copy(notice = SearchNotice.LOCATION_UNAVAILABLE) }
                return@withCurrentLocation
            }
            val here = LatLng(point.latitude, point.longitude)
            _map.update { it.copy(myLocation = here, focus = MapFocus(here, CourtMap.FOCUS_ZOOM, ++focusId)) }
            // Cùng một vị trí cho "Sân gần bạn": quyền vừa cấp trên bản đồ thì dải không còn mời "Bật vị trí".
            _state.update { it.copy(nearbyStatus = NearbyStatus.READY, nearbyLocation = here) }
            // Vị trí chỉ dùng trên máy để tính khoảng cách (FR-014, FR-015), không lưu vào tiêu chí hay lịch sử.
            // Mỗi lần định vị lệch vài mét: chỉ tìm lại khi thật sự đổi chỗ, không tải lại danh sách mỗi lần bấm.
            val previous = origin
            if (previous == null || GeoDistance.meters(previous, point) > RESEARCH_DISTANCE_METERS) {
                origin = point
                search()
            }
        }
    }

    /** Kết quả hộp thoại xin quyền vị trí, theo lý do đã xin. */
    fun locationResult(reason: LocationReason, granted: Boolean) {
        when (reason) {
            LocationReason.SORT -> if (granted) sort(CourtSearchSort.NEAREST)
                else {
                    _state.update { it.copy(notice = SearchNotice.LOCATION_UNAVAILABLE) }
                    recordPendingAiSearch()
                }
            LocationReason.MAP -> if (granted) locateOnMap()
                else _state.update { it.copy(notice = SearchNotice.LOCATION_UNAVAILABLE) }
            LocationReason.NEARBY -> if (granted) locateNearby()
                else _state.update { it.copy(notice = SearchNotice.LOCATION_UNAVAILABLE) }
        }
    }

    /** Khi màn hình hiện: đã có quyền thì lấy vị trí luôn; chưa có thì chỉ mời bật vị trí, không tự hỏi (FR-012). */
    fun refreshLocationPermission() {
        if (location.hasPermission()) {
            if (state.value.nearbyStatus == NearbyStatus.NEED_LOCATION) startNearby()
        } else {
            clearLocation()
        }
    }

    // A fix can arrive after a trip to Settings, even after permission has been granted again.
    private fun withCurrentLocation(onResult: (GeoPoint?) -> Unit) {
        val epoch = locationEpoch
        viewModelScope.launch {
            val point = try {
                location.current()
            } catch (_: SecurityException) {
                null
            }
            if (epoch != locationEpoch) return@launch
            if (!location.hasPermission()) {
                clearLocation()
                return@launch
            }
            onResult(point)
        }
    }

    private fun clearLocation() {
        locationEpoch++
        if (origin == null && map.value.myLocation == null && state.value.nearbyStatus == NearbyStatus.NEED_LOCATION &&
            state.value.criteria.sort != CourtSearchSort.NEAREST) return
        val loadingDistances = origin != null && !state.value.complete
        origin = null
        _map.update { it.copy(myLocation = null, focus = null) }
        _state.update { it.copy(nearbyLocation = null, nearbyStatus = NearbyStatus.NEED_LOCATION,
            venues = it.venues.map { venue -> venue.copy(distanceMeters = null) }) }
        if (state.value.criteria.sort == CourtSearchSort.NEAREST) {
            change(state.value.criteria.copy(sort = CourtSearchSort.RATING))
        } else if (loadingDistances) {
            // A later page from the old query would otherwise put the distances back.
            search()
        }
    }

    fun startNearby() {
        val status = state.value.nearbyStatus
        if (status == NearbyStatus.READY || status == NearbyStatus.LOCATING) return
        if (location.hasPermission()) locateNearby()
    }

    /** Nút "Bật vị trí" / "Thử lại" của mục "Sân gần bạn" (FR-018). */
    fun enableNearby() {
        if (!location.hasPermission()) _effects.trySend(CourtSearchEffect.RequestLocation(LocationReason.NEARBY))
        else locateNearby()
    }

    /**
     * "Xem tất cả trên bản đồ" (FR-017): mở bản đồ quanh vị trí với [zoom]. "Tìm rộng hơn" (FR-018) gọi với [wider]:
     * phóng vừa đủ để thấy sân gần nhất (đặt zoom cố định thì ở xa trung tâm vẫn có thể không thấy sân nào).
     */
    fun openNearbyMap(zoom: Double, wider: Boolean = false) {
        val here = state.value.nearbyLocation ?: return
        val nearest = if (wider) {
            state.value.venues.mapNotNull { it.position?.let { p -> CourtMap.meters(here, p) } }.minOrNull()
        } else null
        val target = nearest?.let { CourtMap.zoomToShow(it, here.lat) } ?: zoom
        _map.update {
            it.copy(visible = true, myLocation = here, focus = MapFocus(here, target, ++focusId), selectedId = null, cardAnchorId = null)
        }
    }

    private fun locateNearby() {
        _state.update { it.copy(nearbyStatus = NearbyStatus.LOCATING) }
        withCurrentLocation { point ->
            if (point == null) {
                _state.update { it.copy(nearbyStatus = NearbyStatus.UNAVAILABLE) }
                return@withCurrentLocation
            }
            val here = LatLng(point.latitude, point.longitude)
            _state.update { it.copy(nearbyStatus = NearbyStatus.READY, nearbyLocation = here) }
            _map.update { it.copy(myLocation = here) }
        }
    }

    /** Không lấy được vị trí cho yêu cầu "Gần nhất" của AI: lưu lần tìm đã chạy (theo đánh giá). */
    private fun recordPendingAiSearch() {
        if (!recordWhenLocated) return
        recordWhenLocated = false
        recordSearch()
    }

    fun applyRelaxation(relaxation: Relaxation) {
        change(relaxation.criteria)
        recordSearch()
    }

    /**
     * Tính gợi ý nới điều kiện trong app (US6-2: không gọi AI, không trừ lượt). Lỗi đọc dữ liệu thì
     * không hiện gợi ý, màn hình giữ trạng thái rỗng thường (US6-4).
     */
    private fun suggestRelaxations(criteria: CourtSearchCriteria, generation: Int) {
        val probes = RelaxationPlanner.probes(criteria, now())
        if (probes.isEmpty()) return
        relaxJob = viewModelScope.launch {
            try {
                val relaxations = RelaxationPlanner.pick(probes, repository.variantPrices(probes.map { it.criteria }))
                if (generation == searchGeneration) _state.update { it.copy(relaxations = relaxations) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Suggestions are optional; the empty state stays as is.
            }
        }
    }

    private fun recommend(preference: ReviewPreference, ids: List<String>, generation: Int) {
        val uid = session.currentUid() ?: return
        recommendJob = viewModelScope.launch {
            try {
                val recommendations = ai.recommend(preference, ids)
                if (session.currentUid() == uid && generation == searchGeneration && state.value.preference == preference) {
                    _state.update { it.copy(recommendations = recommendations.filter { item -> item.venueId in ids }.take(3)) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Availability and booking still use the main results.
            }
        }
    }

    private fun now() = Instant.ofEpochMilli(clock.now()).atZone(BookingWindow.ZONE)

    private fun periodWindow(date: LocalDate, period: String): BookingSearchWindow? {
        val (from, until) = when (period) {
            "MORNING" -> 5 to 11
            "NOON" -> 11 to 13
            "AFTERNOON" -> 13 to 18
            else -> 18 to 22
        }
        val time = now()
        val start = if (date == time.toLocalDate()) {
            maxOf(from * 60, (time.hour * 60 + time.minute) / 30 * 30 + 30)
        } else from * 60
        if (start >= until * 60) return null
        return BookingSearchWindow(date, TimeOfDay(start), TimeOfDay(minOf(until * 60, start + SlotMath.MAX_SINGLE_MINUTES))).takeIf { it.isBookableAt(time) }
    }

    private fun dropInLink(filter: AiCourtFilter): Uri {
        val start = TimeOfDay.parse(filter.start)
        val part = filter.partOfDay ?: start?.hour?.let { hour ->
            when (hour) {
                in 5..10 -> "MORNING"
                in 11..12 -> "NOON"
                in 13..17 -> "AFTERNOON"
                in 18..22 -> "EVENING"
                else -> null
            }
        }
        return Uri.parse("smashnow://dropin/list").buildUpon().apply {
            filter.districtId?.let { appendQueryParameter("districtIds", it) }
            filter.date?.let { appendQueryParameter("date", it) }
            part?.let { appendQueryParameter("timeSlot", it) }
            filter.level?.let { appendQueryParameter("level", it) }
            filter.priceMax?.let { appendQueryParameter("maxPrice", it.toString()) }
        }.build()
    }

    private fun aiNotice(error: Exception): SearchNotice =
        when (parseFunctionErrorCode(((error as? AppError.Unknown)?.cause as? FunctionHttpException)?.body)) {
            "QUOTA_EXCEEDED" -> SearchNotice.QUOTA
            "AI_LOCKED" -> SearchNotice.LOCKED
            "SOURCE_UNAVAILABLE" -> SearchNotice.SOURCE_UNAVAILABLE
            else -> SearchNotice.AI_ERROR
        }

    private fun restoredCriteria(): CourtSearchCriteria = CourtSearchCriteria(
        keyword = savedState["keyword"] ?: "",
        districtId = savedState["districtId"],
        priceMin = savedState["priceMin"],
        priceMax = savedState["priceMax"],
        amenityIds = savedState.get<ArrayList<String>>("amenityIds").orEmpty().toSet(),
        window = BookingSearchWindow.parse(savedState["date"], savedState["startTime"], savedState["endTime"])
            ?.takeIf { it.isBookableAt(now()) },
        sort = CourtSearchSort.entries.firstOrNull { it.name == savedState.get<String>("sort") }
            ?.takeUnless { it == CourtSearchSort.NEAREST } ?: CourtSearchSort.RATING,
    ).withRoundedPrices()

    private fun save(criteria: CourtSearchCriteria) {
        savedState["keyword"] = criteria.keyword
        savedState["districtId"] = criteria.districtId
        savedState["priceMin"] = criteria.priceMin
        savedState["priceMax"] = criteria.priceMax
        savedState["amenityIds"] = ArrayList(criteria.amenityIds)
        savedState["date"] = criteria.window?.dateKey()
        savedState["startTime"] = criteria.window?.start?.toHhmm()
        savedState["endTime"] = criteria.window?.end?.toHhmm()
        savedState["sort"] = criteria.sort.name
    }
}
