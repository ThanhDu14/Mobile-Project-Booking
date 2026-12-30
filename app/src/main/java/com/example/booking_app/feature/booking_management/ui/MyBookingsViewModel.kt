package com.example.booking_app.feature.booking_management.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.booking_app.feature.booking_management.domain.BookingDetail
import com.example.booking_app.feature.booking_management.domain.BookingManagementRepository
import com.example.booking_app.feature.booking_management.domain.BookingTab
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface MyBookingsState {
    data object Loading : MyBookingsState
    data class Content(val bookings: List<BookingDetail>, val nextCursor: String?) : MyBookingsState
    data object Empty : MyBookingsState
    data class Error(val message: String, val unsupported: Boolean = false) : MyBookingsState
}

@HiltViewModel
class MyBookingsViewModel @Inject constructor(
    private val repository: BookingManagementRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<MyBookingsState>(MyBookingsState.Loading)
    val state: StateFlow<MyBookingsState> = _state.asStateFlow()

    private val _tabCounts = MutableStateFlow<Map<BookingTab, Int>>(emptyMap())
    val tabCounts: StateFlow<Map<BookingTab, Int>> = _tabCounts.asStateFlow()

    private val _selectedTab = MutableStateFlow(BookingTab.UPCOMING)
    val selectedTab: StateFlow<BookingTab> = _selectedTab.asStateFlow()

    private var currentTab = BookingTab.UPCOMING
    private var cursor: String? = null
    private var loaded = emptyList<BookingDetail>()
    private var loadJob: Job? = null
    private var invalidationJob: Job? = null

    init {
        viewModelScope.launch {
            try {
                repository.observeTabCounts().collect { counts ->
                    _tabCounts.value = counts
                }
            } catch (_: Exception) {}
        }
    }

    fun selectTab(tab: BookingTab, forceReload: Boolean = false) {
        val sameTab = (currentTab == tab)
        currentTab = tab
        _selectedTab.value = tab
        if (sameTab && !forceReload && _state.value is MyBookingsState.Content) {
            return
        }
        loadFirstPage()
        invalidationJob?.cancel()
        invalidationJob = viewModelScope.launch {
            try {
                repository.observeTabInvalidations(tab).collect {
                    if (currentTab == tab) loadFirstPage()
                }
            } catch (_: UnsupportedOperationException) {
                // Loading reports the unsupported repository contract to the user.
            } catch (_: Exception) {
                // Ignore transient listener issues without destroying successfully loaded state
            }
        }
    }

    fun loadFirstPage() {
        loadJob?.cancel()
        cursor = null
        loaded = emptyList()
        loadPage(replace = true)
    }

    fun loadNextPage() {
        // Mỗi lần cuộn gần cuối đều gọi hàm này; khi trang sau đang tải dở thì bỏ qua, nếu không cùng một
        // cursor được tải nhiều lần và trang đó bị nối lặp vào danh sách.
        if (cursor != null && _state.value is MyBookingsState.Content && loadJob?.isActive != true) {
            loadPage(replace = false)
        }
    }

    private fun loadPage(replace: Boolean) {
        val tab = currentTab
        if (replace) _state.value = MyBookingsState.Loading
        loadJob = viewModelScope.launch {
            try {
                val page = repository.getPage(tab, if (replace) null else cursor, 10)
                if (currentTab != tab || !kotlinx.coroutines.currentCoroutineContext().isActive) return@launch
                loaded = (if (replace) page.bookings else loaded + page.bookings)
                    .groupBy { it.bookingId }.values.map { versions -> versions.maxBy { it.updatedAtMillis } }
                cursor = page.nextCursor
                _state.value = if (loaded.isEmpty()) MyBookingsState.Empty else MyBookingsState.Content(loaded, cursor)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: UnsupportedOperationException) {
                _state.value = MyBookingsState.Error("", true)
            } catch (error: Exception) {
                Log.w(TAG, "Không tải được tab $tab", error)
                if (currentTab == tab && isActive) {
                    _state.value = MyBookingsState.Error("Không thể tải lịch đặt. Kiểm tra kết nối rồi thử lại.")
                }
            }
        }
    }

    private companion object {
        const val TAG = "MyBookings"
    }

}
