package com.example.booking_app.feature.dropin.ui.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.feature.dropin.domain.DropInRegistrationReader
import com.example.booking_app.feature.dropin.domain.DropInSessionLookup
import com.example.booking_app.feature.dropin.domain.model.RegistrationStatus
import com.example.booking_app.feature.dropin.domain.model.DropInCursor
import com.example.booking_app.feature.dropin.domain.model.DropInFilter
import com.example.booking_app.feature.dropin.domain.model.DropInSession
import com.example.booking_app.feature.dropin.domain.model.FilterChip
import com.example.booking_app.feature.dropin.domain.model.Page
import com.example.booking_app.feature.dropin.domain.model.SessionStatus
import com.example.booking_app.feature.dropin.domain.usecase.GetDefaultDropInFilter
import com.example.booking_app.feature.dropin.domain.usecase.LoadDropInPage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Trạng thái danh sách buổi (contracts/ui-screens.md mục 2). Không dùng `core.ui.UiState` vì màn hình trống cần
 * biết có đang lọc hay không ([Empty.hasFilter]) để hiện nút "Bỏ bớt bộ lọc". Chip bộ lọc lấy từ
 * [DropInListViewModel.filter] để vẫn hiện được khi danh sách rỗng hoặc lỗi.
 */
sealed interface DropInListUiState {
    data object Loading : DropInListUiState

    data class Content(
        val items: List<DropInSession>,
        val canLoadMore: Boolean,
        val loadingMore: Boolean = false,
    ) : DropInListUiState

    data class Empty(val hasFilter: Boolean) : DropInListUiState

    data class Error(val cause: Throwable) : DropInListUiState
}

sealed interface DropInListEvent {
    data class OpenDetail(val sessionId: String) : DropInListEvent

    /** Tải trang tiếp lỗi: giữ danh sách đang hiện, Fragment báo bằng Snackbar. */
    data class LoadMoreFailed(val cause: Throwable) : DropInListEvent
}

/**
 * Danh sách buổi vãng lai (US1, T024). Bộ lọc ban đầu theo thứ tự ưu tiên: bộ lọc đã lưu trong [SavedStateHandle]
 * (xoay màn hình, process death) → Safe Args `filter` từ AI Assistant (AC 1.8) → bộ lọc đã áp dụng trong phiên
 * ([DropInFilterMemory], rời tab rồi quay lại) → bộ lọc mặc định từ hồ sơ (AC 1.2).
 * Mỗi trang [com.example.booking_app.feature.dropin.domain.model.Page.PAGE_SIZE] buổi.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DropInListViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val loadPage: LoadDropInPage,
    private val getDefaultFilter: GetDefaultDropInFilter,
    private val memory: DropInFilterMemory,
    private val lookup: DropInSessionLookup,
    private val registrations: DropInRegistrationReader,
    private val sessionManager: SessionManager,
) : ViewModel() {

    /** Khách: ẩn lối vào "Lượt vãng lai của tôi". */
    val isGuest: StateFlow<Boolean> = sessionManager.isGuest

    /**
     * Trạng thái lượt sắp tới của mình theo `sessionId` (đăng ký hoặc đang chờ) để thẻ hiện nhãn; một listener
     * chung, không đọc theo từng thẻ. Khách hoặc lỗi → rỗng.
     */
    val myStatuses: StateFlow<Map<String, RegistrationStatus>> = sessionManager.isGuest
        .flatMapLatest { guest ->
            val uid = if (guest) null else sessionManager.currentUid()
            if (uid == null) {
                flowOf(emptyMap())
            } else {
                registrations.observeUpcoming(uid)
                    .map { list -> list.associate { it.sessionId to it.status } }
                    .catch { emit(emptyMap()) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _filter = MutableStateFlow(DropInFilter())
    val filter: StateFlow<DropInFilter> = _filter.asStateFlow()

    private val _uiState = MutableStateFlow<DropInListUiState>(DropInListUiState.Loading)
    val uiState: StateFlow<DropInListUiState> = _uiState.asStateFlow()

    private val _events = Channel<DropInListEvent>(Channel.BUFFERED)
    val events: Flow<DropInListEvent> = _events.receiveAsFlow()

    private var cursor: DropInCursor? = null
    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null
    private var refreshJob: Job? = null

    init {
        loadJob = viewModelScope.launch {
            val initial = savedStateHandle.get<DropInFilterArgs>(KEY_CURRENT_FILTER)?.toFilter()
                ?: savedStateHandle.get<DropInFilterArgs>(ARG_FILTER)?.toFilter()
                ?: aiLinkFilter()
                ?: memory.last
                ?: defaultFilter()
            setFilter(initial)
            loadFirstPage()
        }
    }

    private fun aiLinkFilter(): DropInFilter? {
        val districts = savedStateHandle.get<String>("aiDistrictIds")
        val date = savedStateHandle.get<String>("aiDate")
        val timeSlot = savedStateHandle.get<String>("aiTimeSlot")
        val level = savedStateHandle.get<String>("aiLevel")
        val price = savedStateHandle.get<String>("aiMaxPrice")
        if (listOf(districts, date, timeSlot, level, price).all { it == null }) return null
        return DropInFilterArgs(
            districtIds = districts?.split(',')?.take(10),
            date = com.example.booking_app.core.schedule.BookingSearchWindow.parseDate(date)?.toString(),
            timeSlot = timeSlot,
            level = level,
            maxPrice = price?.toLongOrNull(),
        ).toFilter()
    }

    fun retry() = reload()

    /** Từ bottom sheet bộ lọc (nút "Áp dụng"). */
    fun applyFilter(args: DropInFilterArgs) = applyFilter(args.toFilter())

    fun applyFilter(newFilter: DropInFilter) {
        setFilter(newFilter)
        reload()
    }

    fun onChipRemoved(chip: FilterChip) = applyFilter(_filter.value.without(chip))

    fun clearFilter() = applyFilter(DropInFilter())

    fun onSessionClicked(sessionId: String) {
        _events.trySend(DropInListEvent.OpenDetail(sessionId))
    }

    /** Gọi khi cuộn gần tới cuối danh sách. */
    fun loadMore() {
        val content = _uiState.value as? DropInListUiState.Content ?: return
        val next = cursor
        if (!content.canLoadMore || next == null || loadMoreJob?.isActive == true || loadJob?.isActive == true) return
        _uiState.value = content.copy(loadingMore = true)
        val requested = _filter.value
        loadMoreJob = viewModelScope.launch {
            val result = safeLoad(requested, next)
            val current = _uiState.value as? DropInListUiState.Content ?: return@launch
            result
                .onSuccess { page ->
                    cursor = page.next
                    val merged = (current.items + page.items).distinctBy { it.id }.sortedBy { it.startAt }
                    _uiState.value = DropInListUiState.Content(merged, canLoadMore = page.canLoadMore)
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _uiState.value = current.copy(loadingMore = false)
                    _events.send(DropInListEvent.LoadMoreFailed(error))
                }
        }
    }

    /**
     * Gọi khi danh sách hiện lại (quay về từ chi tiết/vé). Trang tải bằng `get()` một lần nên số chỗ có thể đã cũ
     * (vừa đăng ký, hủy, thêm người): đọc lại các buổi đang hiện và cập nhật tại chỗ, giữ các trang đã tải và vị trí
     * cuộn, không chuyển sang Loading. Buổi đã hủy/kết thúc hoặc cơ sở ngừng hoạt động thì bỏ khỏi danh sách. Đọc
     * lỗi hoặc thiếu buổi nào thì giữ bản cũ của buổi đó.
     */
    fun refreshVisible() {
        val content = _uiState.value as? DropInListUiState.Content ?: return
        if (loadJob?.isActive == true || loadMoreJob?.isActive == true || refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            val latest = try {
                lookup.getByIds(content.items.map { it.id })
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return@launch
            }
            val current = _uiState.value as? DropInListUiState.Content ?: return@launch
            val items = current.items.mapNotNull { old ->
                val now = latest[old.id] ?: return@mapNotNull old
                now.takeIf { it.venueActive && (it.status == SessionStatus.OPEN || it.status == SessionStatus.FULL) }
            }
            _uiState.value = if (items.isEmpty() && !current.canLoadMore) {
                DropInListUiState.Empty(hasFilter = !_filter.value.isEmpty)
            } else {
                current.copy(items = items)
            }
        }
    }

    private fun reload() {
        refreshJob?.cancel()
        loadJob?.cancel()
        loadMoreJob?.cancel()
        loadJob = viewModelScope.launch { loadFirstPage() }
    }

    private suspend fun loadFirstPage() {
        _uiState.value = DropInListUiState.Loading
        cursor = null
        val requested = _filter.value
        safeLoad(requested, null)
            .onSuccess { page ->
                cursor = page.next
                val items = page.items.distinctBy { it.id }.sortedBy { it.startAt }
                _uiState.value = if (items.isEmpty()) {
                    DropInListUiState.Empty(hasFilter = !requested.isEmpty)
                } else {
                    DropInListUiState.Content(items, canLoadMore = page.canLoadMore)
                }
            }
            .onFailure { error ->
                if (error is CancellationException) throw error
                _uiState.value = DropInListUiState.Error(error)
            }
    }

    /** Usecase trả `Result`; phòng khi nó vẫn ném lỗi thì gói lại để không làm sập màn hình. */
    private suspend fun safeLoad(filter: DropInFilter, cursor: DropInCursor?): Result<Page<DropInSession>> =
        try {
            loadPage(filter, cursor)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    private suspend fun defaultFilter(): DropInFilter =
        try {
            getDefaultFilter()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Không đọc được hồ sơ: vẫn mở danh sách không lọc.
            DropInFilter()
        }

    private fun setFilter(value: DropInFilter) {
        _filter.value = value
        savedStateHandle[KEY_CURRENT_FILTER] = DropInFilterArgs.from(value)
        memory.last = value
    }

    companion object {
        /** Tên Safe Args trong `nav_dropin.xml`. */
        const val ARG_FILTER = "filter"
        internal const val KEY_CURRENT_FILTER = "dropin_current_filter"
    }
}
