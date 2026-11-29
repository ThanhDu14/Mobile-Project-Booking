package com.example.booking_app.feature.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.booking_app.feature.admin.data.AdminPendingCommands
import com.example.booking_app.feature.admin.data.adminRunCatching
import com.example.booking_app.feature.admin.domain.model.AdminUserLookup
import com.example.booking_app.feature.admin.domain.model.AdminVenueItem
import com.example.booking_app.feature.admin.domain.model.OwnerRevocationDecision
import com.example.booking_app.feature.admin.domain.model.OwnerRevocationOutcome
import com.example.booking_app.feature.admin.domain.model.UserAccountStatus
import com.example.booking_app.feature.admin.domain.repository.AdminUserVenueRepository
import com.example.booking_app.feature.admin.domain.repository.AdminVenueDailyStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import java.util.Locale
import java.time.LocalDate
import javax.inject.Inject

sealed interface UserLookupUiState {
    data object Idle : UserLookupUiState
    data object Loading : UserLookupUiState
    data class Success(val user: AdminUserLookup) : UserLookupUiState
    data object NotFound : UserLookupUiState
    data class Error(val message: String) : UserLookupUiState
}

sealed interface VenueLookupUiState {
    data object Idle : VenueLookupUiState
    data object Loading : VenueLookupUiState
    data class Success(val venue: AdminVenueItem) : VenueLookupUiState
    data object NotFound : VenueLookupUiState
    data class Error(val message: String) : VenueLookupUiState
}

sealed interface AdminActionUiState {
    data object Idle : AdminActionUiState
    data object Loading : AdminActionUiState
    data class Success(val message: String) : AdminActionUiState
    data class Error(val message: String) : AdminActionUiState
}

data class AdminUserListState(
    val users: List<AdminUserLookup> = emptyList(), val isLoading: Boolean = false,
    val nextPageToken: String = "", val error: String? = null,
)

data class VenueStatsUiState(
    val day: LocalDate,
    val loading: Boolean = true,
    val snapshot: AdminVenueDailyStats? = null,
    val failed: Boolean = false,
)

@HiltViewModel
class AdminUserVenueViewModel @Inject constructor(
    private val repository: AdminUserVenueRepository,
    private val pendingCommands: AdminPendingCommands,
) : ViewModel() {

    private val _userLookupState = MutableStateFlow<UserLookupUiState>(UserLookupUiState.Idle)
    val userLookupState: StateFlow<UserLookupUiState> = _userLookupState.asStateFlow()

    private val _venueLookupState = MutableStateFlow<VenueLookupUiState>(VenueLookupUiState.Idle)
    val venueLookupState: StateFlow<VenueLookupUiState> = _venueLookupState.asStateFlow()

    private val _actionState = MutableStateFlow<AdminActionUiState>(AdminActionUiState.Idle)
    val actionState: StateFlow<AdminActionUiState> = _actionState.asStateFlow()

    private var lastUserQuery: String = ""
    private var lastVenueQuery: String = ""
    private var venueJob: Job? = null
    private var venueStatsJob: Job? = null
    private val _venueStatsState = MutableStateFlow<VenueStatsUiState?>(null)
    val venueStatsState = _venueStatsState.asStateFlow()
    private val _usersState = MutableStateFlow(AdminUserListState())
    val usersState = _usersState.asStateFlow()
    private var usersJob: Job? = null
    private var listQuery = ""
    private var listFilter = "ALL"

    fun loadUsers(query: String = listQuery, filter: String = listFilter, more: Boolean = false) {
        if (more && (_usersState.value.isLoading || _usersState.value.nextPageToken.isEmpty())) return
        usersJob?.cancel()
        listQuery = query; listFilter = filter
        val old = if (more) _usersState.value.users else emptyList()
        val token = if (more) _usersState.value.nextPageToken else ""
        _usersState.value = AdminUserListState(old, true, token)
        usersJob = viewModelScope.launch {
            repository.listUsers(query, filter, token)
                .onSuccess { page -> _usersState.value = AdminUserListState((old + page.users).distinctBy { it.uid }, false, page.nextPageToken) }
                .onFailure { _usersState.value = AdminUserListState(old, false, token, it.localizedMessage ?: "Không thể tải người dùng") }
        }
    }

    fun searchUser(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _userLookupState.value = UserLookupUiState.Error("Vui lòng nhập số điện thoại hoặc mã người dùng")
            return
        }
        lastUserQuery = trimmed
        _userLookupState.value = UserLookupUiState.Loading
        viewModelScope.launch {
            repository.lookupUser(trimmed)
                .onSuccess { user ->
                    _userLookupState.value = if (user != null) {
                        UserLookupUiState.Success(user)
                    } else {
                        UserLookupUiState.NotFound
                    }
                }
                .onFailure { error ->
                    _userLookupState.value = UserLookupUiState.Error(
                        error.localizedMessage ?: "Lỗi khi tra cứu người dùng"
                    )
                }
        }
    }

    fun toggleAccountLock(user: AdminUserLookup) {
        if (_actionState.value == AdminActionUiState.Loading) return
        val targetStatus = if (user.isLocked) UserAccountStatus.ACTIVE else UserAccountStatus.LOCKED
        _actionState.value = AdminActionUiState.Loading
        viewModelScope.launch {
            repository.setAccountStatus(user.uid, targetStatus)
                .onSuccess {
                    val msg = if (targetStatus == UserAccountStatus.LOCKED) {
                        "Đã khóa tài khoản thành công"
                    } else {
                        "Đã mở khóa tài khoản thành công"
                    }
                    _actionState.value = AdminActionUiState.Success(msg)
                    if (lastUserQuery.isNotEmpty()) {
                        searchUser(lastUserQuery)
                    }
                }
                .onFailure { error ->
                    _actionState.value = AdminActionUiState.Error(
                        error.localizedMessage ?: "Không thể thay đổi trạng thái tài khoản"
                    )
                }
        }
    }

    suspend fun pendingRevokeReason(uid: String): String? =
        adminRunCatching { pendingCommands.read("revoke_owner", uid)?.getOrNull(1) }.getOrNull()

    fun revokeOwner(uid: String, reason: String) {
        if (_actionState.value == AdminActionUiState.Loading) return
        val decision = OwnerRevocationDecision(uid = uid, reason = reason.trim())
        val validationErr = decision.validate()
        if (validationErr != null) {
            _actionState.value = AdminActionUiState.Error(validationErr)
            return
        }

        _actionState.value = AdminActionUiState.Loading
        viewModelScope.launch {
            pendingCommands.send("revoke_owner", uid, decision.requestId, listOf(decision.reason)) { id ->
                repository.revokeOwner(decision.copy(requestId = id))
            }
                .onSuccess { outcome ->
                    val message = when (outcome) {
                        OwnerRevocationOutcome.REVOKED -> "Đã thu hồi quyền chủ sân thành công"
                        OwnerRevocationOutcome.ALREADY_PROCESSED -> "Đã xác nhận yêu cầu trước. Hãy xem vai trò hiện tại của tài khoản."
                    }
                    _actionState.value = AdminActionUiState.Success(message)
                    if (lastUserQuery.isNotEmpty()) {
                        searchUser(lastUserQuery)
                    }
                }
                .onFailure { error ->
                    _actionState.value = AdminActionUiState.Error(
                        error.localizedMessage ?: "Không thể thu hồi quyền chủ sân"
                    )
                }
        }
    }

    fun searchVenue(venueId: String) {
        val trimmed = venueId.trim()
        venueJob?.cancel()
        if (trimmed != lastVenueQuery) {
            venueStatsJob?.cancel()
            _venueStatsState.value = null
        }
        if (trimmed.isEmpty()) {
            _venueLookupState.value = VenueLookupUiState.Error("Vui lòng nhập mã cơ sở")
            return
        }
        lastVenueQuery = trimmed
        _venueLookupState.value = VenueLookupUiState.Loading
        venueJob = viewModelScope.launch {
            repository.getVenue(trimmed)
                .onSuccess { venue ->
                    _venueLookupState.value = if (venue != null) {
                        VenueLookupUiState.Success(venue)
                    } else {
                        VenueLookupUiState.NotFound
                    }
                }
                .onFailure { error ->
                    _venueLookupState.value = VenueLookupUiState.Error(
                        error.localizedMessage ?: "Lỗi khi tra cứu cơ sở"
                    )
                }
        }
    }

    fun loadVenueStats(venueId: String, day: LocalDate) {
        venueStatsJob?.cancel()
        _venueStatsState.value = VenueStatsUiState(day)
        venueStatsJob = viewModelScope.launch {
            repository.getVenueDailyStats(venueId, day)
                .onSuccess { _venueStatsState.value = VenueStatsUiState(day, loading = false, snapshot = it) }
                .onFailure { _venueStatsState.value = VenueStatsUiState(day, loading = false, failed = true) }
        }
    }

    fun setVenueStatus(venueId: String, status: String) {
        if (_actionState.value == AdminActionUiState.Loading) return
        _actionState.value = AdminActionUiState.Loading
        viewModelScope.launch {
            repository.setVenueStatus(venueId, status)
                .onSuccess {
                    val msg = when (status.uppercase(Locale.ROOT)) {
                        "LOCKED" -> "Đã khóa cơ sở thành công"
                        "ACTIVE" -> "Đã mở khóa cơ sở (ACTIVE) thành công"
                        "HIDDEN" -> "Đã mở khóa cơ sở (HIDDEN) thành công"
                        else -> "Đã cập nhật trạng thái cơ sở thành công"
                    }
                    _actionState.value = AdminActionUiState.Success(msg)
                    if (lastVenueQuery.isNotEmpty()) {
                        searchVenue(lastVenueQuery)
                    }
                }
                .onFailure { error ->
                    _actionState.value = AdminActionUiState.Error(
                        error.localizedMessage ?: "Không thể cập nhật trạng thái cơ sở"
                    )
                }
        }
    }

    fun clearActionState() {
        _actionState.value = AdminActionUiState.Idle
    }
}
