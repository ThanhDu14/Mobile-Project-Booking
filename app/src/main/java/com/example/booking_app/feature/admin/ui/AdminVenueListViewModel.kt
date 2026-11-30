package com.example.booking_app.feature.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.booking_app.feature.admin.domain.model.AdminVenueFilter
import com.example.booking_app.feature.admin.domain.model.AdminVenueItem
import com.example.booking_app.feature.admin.domain.repository.AdminUserVenueRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Normalizer
import javax.inject.Inject

data class AdminVenueListUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val venues: List<AdminVenueItem> = emptyList(),
    val filter: AdminVenueFilter = AdminVenueFilter.ALL,
    val query: String = "",
    val busyVenueId: String? = null,
    /** Thông báo một lần (toast) sau khi khóa/mở khóa. */
    val message: String? = null,
) {
    /** Số cơ sở theo từng bộ lọc (đếm trên toàn bộ, không phụ thuộc ô tìm). */
    val counts: Map<AdminVenueFilter, Int>
        get() = AdminVenueFilter.entries.associateWith { f -> venues.count { f.status == null || it.status == f.status } }

    val visible: List<AdminVenueItem>
        get() {
            val needle = normalize(query)
            return venues.filter { v ->
                (filter.status == null || v.status == filter.status) &&
                    (needle.isEmpty() || listOf(v.name, v.address, v.ownerName, v.ownerEmail).any { normalize(it).contains(needle) })
            }
        }

    companion object {
        /** Bỏ dấu tiếng Việt và viết thường để "san cau" khớp "Sân Cầu". */
        fun normalize(text: String): String = Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "").replace('đ', 'd')
    }
}

@HiltViewModel
class AdminVenueListViewModel @Inject constructor(
    private val repository: AdminUserVenueRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AdminVenueListUiState())
    val uiState: StateFlow<AdminVenueListUiState> = _uiState.asStateFlow()

    init { load() }

    fun load() = viewModelScope.launch {
        _uiState.update { it.copy(loading = true, error = null) }
        repository.listVenues()
            .onSuccess { list -> _uiState.update { it.copy(loading = false, venues = list) } }
            .onFailure { e -> _uiState.update { it.copy(loading = false, error = e.localizedMessage ?: "Không tải được danh sách cơ sở") } }
    }

    fun setFilter(filter: AdminVenueFilter) = _uiState.update { it.copy(filter = filter) }

    fun setQuery(query: String) = _uiState.update { it.copy(query = query) }

    /** [status]: LOCKED để khóa; ACTIVE hoặc HIDDEN khi mở khóa. */
    fun setStatus(venue: AdminVenueItem, status: String) {
        if (_uiState.value.busyVenueId != null) return
        _uiState.update { it.copy(busyVenueId = venue.venueId) }
        viewModelScope.launch {
            repository.setVenueStatus(venue.venueId, status)
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            busyVenueId = null,
                            venues = state.venues.map { if (it.venueId == venue.venueId) it.copy(status = status) else it },
                            message = if (status == "LOCKED") "Đã khóa ${venue.name}" else "Đã mở khóa ${venue.name}",
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(busyVenueId = null, message = e.localizedMessage ?: "Không đổi được trạng thái cơ sở") }
                }
        }
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }
}
