package com.example.booking_app.feature.booking.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.core.schedule.BookingWindow
import com.example.booking_app.core.di.DefaultDispatcher
import com.example.booking_app.core.navigation.HoldToPaymentArgs
import com.example.booking_app.core.network.AppError
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.feature.booking.data.time.ServerTimeOffsetProvider
import com.example.booking_app.feature.booking.domain.model.BusySlotsUpdate
import com.example.booking_app.feature.booking.domain.model.Court
import com.example.booking_app.feature.booking.domain.model.HoldResult
import com.example.booking_app.feature.booking.domain.model.PriceRule
import com.example.booking_app.feature.booking.domain.model.SlotChange
import com.example.booking_app.feature.booking.domain.model.SlotChangeType
import com.example.booking_app.feature.booking.domain.model.SlotSelectionState
import com.example.booking_app.feature.booking.domain.model.SlotStatus
import com.example.booking_app.feature.booking.domain.model.TimeSlot
import com.example.booking_app.feature.booking.domain.repository.BookingRepository
import com.example.booking_app.feature.booking.domain.usecase.CalculateTotalPriceUseCase
import com.example.booking_app.feature.booking.domain.usecase.GenerateDailySlotsUseCase
import com.example.booking_app.feature.booking.domain.usecase.HoldSlotsTransactionUseCase
import com.example.booking_app.feature.booking.domain.usecase.ReleaseHoldUseCase
import com.example.booking_app.feature.booking.domain.usecase.ValidateSlotSelectionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DecimalFormat
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class BookingSlotGridViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val sessionManager: SessionManager,
    private val bookingRepository: BookingRepository,
    private val validateSlotSelectionUseCase: ValidateSlotSelectionUseCase,
    private val calculateTotalPriceUseCase: CalculateTotalPriceUseCase,
    private val generateDailySlotsUseCase: GenerateDailySlotsUseCase,
    private val holdSlotsTransactionUseCase: HoldSlotsTransactionUseCase,
    private val releaseHoldUseCase: ReleaseHoldUseCase,
    // Giờ server (bù lệch đồng hồ máy): cùng nguồn với lệnh giữ chỗ, để khung "đã qua giờ" và hạn HELD
    // trên lưới khớp với điều server chấp nhận.
    private val serverTime: ServerTimeOffsetProvider,
    @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val zoneVietnam = ZoneId.of("Asia/Ho_Chi_Minh")
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.US)
    private val currencyFormatter = DecimalFormat("#,###", java.text.DecimalFormatSymbols(Locale.GERMANY))

    // Q12: Bỏ fallback "demo-venue-01" im lặng; venueId bắt buộc
    val venueId: String = savedStateHandle["venueId"] ?: ""

    private val openedAt = ZonedDateTime.now(BookingWindow.ZONE)
    private val requestedWindow = BookingSearchWindow.parse(
        savedStateHandle["date"], savedStateHandle["startTime"], savedStateHandle["endTime"],
    )?.takeIf { it.isBookableAt(openedAt) }

    private val _uiState = MutableStateFlow(
        BookingSlotUiState(
            venueId = venueId,
            dates = (0..BookingWindow.ADVANCE_DAYS).map { openedAt.toLocalDate().plusDays(it.toLong()) },
            selectedDate = savedStateHandle.get<String>("pending_selected_date")?.let(LocalDate::parse)
                ?.takeIf { BookingWindow.isDateAllowed(it, openedAt.toLocalDate()) }
                ?: requestedWindow?.date ?: openedAt.toLocalDate(),
        )
    )
    val uiState: StateFlow<BookingSlotUiState> = _uiState.asStateFlow()

    private val _uiEffect = Channel<BookingSlotUiEffect>(Channel.BUFFERED)
    val uiEffect = _uiEffect.receiveAsFlow()

    private var openTime: String = "0500"
    private var closeTime: String = "2400"
    private var priceRules: List<PriceRule> = emptyList()
    private var activeCourts: List<Court> = emptyList()
    private var realtimeSlotsJob: Job? = null
    private var periodicExpiryJob: Job? = null
    private var latestBusySlots: List<TimeSlot> = emptyList()
    private var ownHoldObserved = false
    private var latestBusySlotsUpdate: BusySlotsUpdate? = null
    private var currentRequestId: String = UUID.randomUUID().toString()

    // Giữ trạng thái lựa chọn hiện tại (hỗ trợ đa sân theo Q1)
    private var selectionState = SlotSelectionState()

    init {
        if (venueId.isEmpty()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Không tìm thấy mã cơ sở đặt sân (venueId không hợp lệ)",
                    isClosed = true
                )
            }
        } else {
            loadInitialData()
        }
    }

    fun loadInitialData() {
        loadVenueAndSlots()
    }

    fun requestedStartFor(date: LocalDate): String? = requestedWindow
        ?.takeIf { it.date == date && savedStateHandle.get<Boolean>("searchWindowShown") != true }
        ?.start?.toHhmm()

    private val actionId = savedStateHandle.get<String>("assistantActionId")?.takeIf { it.isNotBlank() }
    private val suggestedCourt = if (actionId != null) savedStateHandle.get<String>("courtId")
        else savedStateHandle.get<String>("assistantCourtId") // restored pre-Safe Args route
    private val assistantUser = suggestedCourt?.let { sessionManager.currentUid() }

    internal fun holdInProgress() = uiState.value.isHolding || ownHoldObserved ||
        (savedStateHandle.get<Long>("holdUntil") ?: 0L) > serverTime.now()

    internal fun dismissProposal() {
        savedStateHandle["consumedAssistantAction"] = actionId ?: "legacy"
    }

    internal fun currentProposal(): AssistantGridProposal? {
        val window = requestedWindow ?: return null
        val grid = uiState.value
        if (latestBusySlotsUpdate == null || holdInProgress() || grid.errorMessage != null ||
            assistantUser == null || assistantUser != sessionManager.currentUid() ||
            savedStateHandle.get<String>("consumedAssistantAction") == (actionId ?: "legacy") ||
            savedStateHandle.contains("pending_selected_slot_ids") ||
            grid.selectedSlotIds != selectionState.selectedSlots.map { it.slotId }.toSet() ||
            grid.matrixRows.any { row -> row.slots.any { it.status == SlotStatus.HELD && it.holdRequestId == currentRequestId } } ||
            !window.isBookableAt(Instant.ofEpochMilli(serverTime.now()).atZone(BookingWindow.ZONE))) return null
        val hourly = savedStateHandle.get<Long>("assistantHourly")?.takeIf { it >= 0 } ?: return null
        // Preview a replacement without clearing the user's actual selection.
        val preview = if (grid.selectedSlotIds.isEmpty()) grid else grid.copy(
            selectedSlots = emptyList(), selectedSlotIds = emptySet(),
            matrixRows = grid.matrixRows.map { row -> row.copy(slots = row.slots.map {
                if (it.status == SlotStatus.SELECTED && it.slotId in grid.selectedSlotIds)
                    it.copy(status = SlotStatus.AVAILABLE) else it
            }) }
        )
        val proposal = preview.assistantProposal(window, suggestedCourt, hourly) ?: return null
        if (latestBusySlots.any { busy -> proposal.slots.any { it.slotId == busy.slotId } }) return null
        val amount = when (savedStateHandle.get<String>("assistantPriceUnit")) {
            "TOTAL" -> proposal.total
            "HOUR" -> com.example.booking_app.core.pricing.SlotPricing.perHour(proposal.total, window.start, window.end)
            null -> null
            else -> return null
        }
        if (amount != null && (amount < (savedStateHandle.get<Long>("assistantMin") ?: 0L) ||
                savedStateHandle.get<Long>("assistantMax")?.let { it >= 0 && amount > it } == true)) return null
        return proposal.copy(replaces = grid.selectedSlotIds, actionId = actionId)
    }

    internal fun confirmProposal(proposal: AssistantGridProposal): Boolean {
        if (currentProposal() != proposal) return false
        val checked = proposal.slots.fold(SlotSelectionState()) { state, slot ->
            validateSlotSelectionUseCase(state, slot, proposal.slots)
        }
        if (!checked.isValid || checked.errorMessage != null ||
            checked.selectedSlots.map { it.slotId } != proposal.slots.map { it.slotId }) return false
        dismissProposal()
        applySelection(checked)
        return true
    }

    fun markRequestedWindowShown() {
        savedStateHandle["searchWindowShown"] = true
    }

    fun loadVenueAndSlots(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            // P1-3: Bẻ waterfall - khởi chạy listener slot song song từ t = 0
            observeRealtimeSlots(_uiState.value.selectedDate)

            val venueDeferred = async { bookingRepository.getVenueInfo(venueId, forceRefresh) }
            val priceRulesDeferred = async { bookingRepository.getPriceRules(venueId, forceRefresh) }
            val courtsDeferred = async { bookingRepository.getActiveCourts(venueId, forceRefresh) }

            val venueResult = venueDeferred.await()
            val priceRulesResult = priceRulesDeferred.await()
            val courtsResult = courtsDeferred.await()

            // 1. Tải thông tin chi tiết cơ sở (Q12: getVenueInfo tên + địa chỉ + quận)
            var hasVenueError = false
            var venueNameVal = ""
            var venueAddressVal = ""
            var districtNameVal = ""
            var photoUrlVal: String? = null
            var formattedHoursVal = ""

            venueResult.onSuccess { info ->
                if (info.status != null && info.status != "ACTIVE") {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Cơ sở hiện không hoạt động (trạng thái: ${info.status})",
                            isClosed = true
                        )
                    }
                    hasVenueError = true
                    return@onSuccess
                }
                openTime = info.openTime
                closeTime = info.closeTime
                formattedHoursVal = "${formatHourMinute(openTime)} - ${formatHourMinute(closeTime)}"
                venueNameVal = info.name
                venueAddressVal = info.address
                districtNameVal = info.districtName
                photoUrlVal = info.photoUrl
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Không thể tải thông tin cơ sở",
                        isClosed = true
                    )
                }
                hasVenueError = true
            }
            if (hasVenueError) return@launch

            // 2. Tải bảng giá của cơ sở (Q5: dynamic peak hour banner từ dữ liệu thật)
            var hasPriceRulesError = false
            var peakBannerVal: String? = null
            priceRulesResult.onSuccess { rules ->
                if (rules.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Cơ sở chưa có bảng giá hoạt động",
                            isClosed = true
                        )
                    }
                    hasPriceRulesError = true
                    return@onSuccess
                }
                priceRules = rules
                peakBannerVal = computePeakHourBanner(rules, _uiState.value.selectedDate)
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Không thể tải bảng giá",
                        isClosed = true
                    )
                }
                hasPriceRulesError = true
            }
            if (hasPriceRulesError) return@launch

            // 3. Tải danh sách sân con đang hoạt động (Q3: ma trận mọi sân)
            courtsResult.onSuccess { courts ->
                activeCourts = courts
                if (courts.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            venueName = venueNameVal,
                            venueAddress = venueAddressVal,
                            districtName = districtNameVal,
                            photoUrl = photoUrlVal,
                            operatingHours = formattedHoursVal,
                            peakHourBannerText = peakBannerVal,
                            courts = emptyList(),
                            matrixRows = emptyList(),
                            errorMessage = "Cơ sở chưa có sân thi đấu hoạt động"
                        )
                    }
                } else {
                    // P1-3: Xử lý race snapshot về trước & Render lạc quan - Cập nhật nguyên tử 1 lần duy nhất
                    val dateString = _uiState.value.selectedDate.format(dateFormatter)
                    val snapshotToUse = latestBusySlotsUpdate
                    val busyList = snapshotToUse?.allBusySlots ?: emptyList()
                    val selectedIds = selectionState.selectedSlots.map { it.slotId }.toSet()
                    val now = serverTime.now()

                    val initialRows = withContext(defaultDispatcher) {
                        buildMatrix(
                            courts = courts,
                            rules = priceRules,
                            openTime = openTime,
                            closeTime = closeTime,
                            dateString = dateString,
                            busySlots = busyList,
                            selectedSlotIds = selectedIds,
                            currentTimeMillis = now
                        )
                    }

                    val allSlotsFlat = initialRows.flatMap { it.slots }
                    val courtNameMap = courts.associate { it.id to it.name }
                    val incompleteHint = validateSlotSelectionUseCase.findIncompleteCourt(selectionState.selectedSlots, courtNameMap)
                    val summaryText = incompleteHint ?: formatSelectionSummary(selectionState.selectedSlots)
                    val isFullyBooked = allSlotsFlat.isNotEmpty() && allSlotsFlat.all {
                        it.status == SlotStatus.BOOKED || it.status == SlotStatus.HELD || it.status == SlotStatus.BLOCKED || it.status == SlotStatus.PAST
                    }

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            venueName = venueNameVal,
                            venueAddress = venueAddressVal,
                            districtName = districtNameVal,
                            photoUrl = photoUrlVal,
                            operatingHours = formattedHoursVal,
                            peakHourBannerText = peakBannerVal,
                            courts = courts,
                            matrixRows = initialRows,
                            slots = allSlotsFlat,
                            isFullyBooked = isFullyBooked,
                            selectionDetailSummary = summaryText
                        )
                    }
                    checkAndRestorePendingSelection()
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Không thể tải danh sách sân"
                    )
                }
            }
        }
    }

    private suspend fun renderOptimisticMatrix(dateString: String) {
        if (activeCourts.isEmpty() || priceRules.isEmpty()) return
        val selectedIds = selectionState.selectedSlots.map { it.slotId }.toSet()
        val now = serverTime.now()

        val optimisticRows = withContext(defaultDispatcher) {
            buildMatrix(
                courts = activeCourts,
                rules = priceRules,
                openTime = openTime,
                closeTime = closeTime,
                dateString = dateString,
                busySlots = emptyList(),
                selectedSlotIds = selectedIds,
                currentTimeMillis = now
            )
        }

        val allSlotsFlat = optimisticRows.flatMap { it.slots }
        val courtNameMap = activeCourts.associate { it.id to it.name }
        val incompleteHint = validateSlotSelectionUseCase.findIncompleteCourt(selectionState.selectedSlots, courtNameMap)
        val summaryText = incompleteHint ?: formatSelectionSummary(selectionState.selectedSlots)

        _uiState.update {
            it.copy(
                isLoading = false,
                matrixRows = optimisticRows,
                slots = allSlotsFlat,
                isFullyBooked = false,
                selectionDetailSummary = summaryText
            )
        }
    }

    fun selectDate(newDate: LocalDate) {
        if (uiState.value.isHolding || newDate !in uiState.value.dates || uiState.value.selectedDate == newDate) return

        // Xóa lựa chọn slot khi đổi ngày (US1-AS8)
        currentRequestId = UUID.randomUUID().toString()
        selectionState = SlotSelectionState()
        val dateString = newDate.format(dateFormatter)

        // P1-3: Render lạc quan ngay lập tức cho ngày mới (courts + priceRules đã có sẵn)
        val optimisticRows = if (activeCourts.isNotEmpty() && priceRules.isNotEmpty()) {
            buildMatrix(
                courts = activeCourts,
                rules = priceRules,
                openTime = openTime,
                closeTime = closeTime,
                dateString = dateString,
                busySlots = emptyList(),
                selectedSlotIds = emptySet(),
                currentTimeMillis = serverTime.now()
            )
        } else {
            emptyList()
        }

        val allSlotsFlat = optimisticRows.flatMap { it.slots }

        // Cập nhật nguyên tử 1 lần duy nhất: ngày mới + ma trận lạc quan mới + reset selection
        _uiState.update {
            it.copy(
                selectedDate = newDate,
                peakHourBannerText = computePeakHourBanner(priceRules, newDate),
                matrixRows = optimisticRows,
                slots = allSlotsFlat,
                selectedSlots = emptyList(),
                selectedSlotIds = emptySet(),
                totalPrice = 0L,
                depositAmount = 0L,
                canProceed = false,
                isFullyBooked = false,
                selectionDetailSummary = ""
            )
        }

        observeRealtimeSlots(newDate)
    }

    fun onSlotClicked(clickedSlot: TimeSlot, online: Boolean = true) {
        if (uiState.value.isHolding) return
        if (!online && clickedSlot.slotId !in uiState.value.selectedSlotIds) {
            _uiEffect.trySend(BookingSlotUiEffect.ShowErrorSnackbar("Không có kết nối mạng. Vui lòng kiểm tra lại đường truyền."))
            return
        }
        // Phản hồi khi người dùng bấm vào các slot không trống
        when (clickedSlot.status) {
            SlotStatus.BOOKED -> {
                viewModelScope.launch {
                    _uiEffect.send(BookingSlotUiEffect.ShowErrorSnackbar("Khung giờ này đã được đặt"))
                }
                return
            }
            SlotStatus.HELD -> {
                val now = serverTime.now()
                val expiresAt = clickedSlot.holdExpiresAtMillis
                if (expiresAt != null && expiresAt <= now) {
                    // Hết hạn HELD: cho phép chọn bình thường (P0-4)
                } else {
                    viewModelScope.launch {
                        _uiEffect.send(BookingSlotUiEffect.ShowErrorSnackbar("Khung giờ này đang được giữ"))
                    }
                    return
                }
            }
            SlotStatus.BLOCKED -> {
                viewModelScope.launch {
                    _uiEffect.send(BookingSlotUiEffect.ShowErrorSnackbar("Khung giờ này không khả dụng"))
                }
                return
            }
            SlotStatus.PAST -> {
                viewModelScope.launch {
                    _uiEffect.send(BookingSlotUiEffect.ShowErrorSnackbar("Khung giờ này đã qua giờ"))
                }
                return
            }
            SlotStatus.AVAILABLE, SlotStatus.SELECTED -> Unit
        }

        // Kiểm tra cap 8 khung tính theo TỪNG SÂN (FR-026)
        val targetCourtSlots = selectionState.selectedSlots.filter { it.courtId == clickedSlot.courtId }
        val isAlreadySelected = selectionState.selectedSlots.any { it.slotId == clickedSlot.slotId }
        val courtName = activeCourts.find { it.id == clickedSlot.courtId }?.name ?: "Sân"

        if (!isAlreadySelected && targetCourtSlots.size >= ValidateSlotSelectionUseCase.MAX_SLOTS_PER_COURT) {
            viewModelScope.launch {
                _uiEffect.send(BookingSlotUiEffect.ShowErrorSnackbar("$courtName đã đủ ${ValidateSlotSelectionUseCase.MAX_SLOTS_PER_COURT} khung (4 giờ)"))
            }
            return
        }

        val allCurrentSlots = _uiState.value.matrixRows.flatMap { it.slots }
        val newState = validateSlotSelectionUseCase(selectionState, clickedSlot, allCurrentSlots)

        if (newState.errorMessage != null) {
            viewModelScope.launch {
                _uiEffect.send(BookingSlotUiEffect.ShowErrorSnackbar(newState.errorMessage))
            }
        }

        applySelection(newState)
    }

    private fun applySelection(newState: SlotSelectionState) {
        val oldSelectedSlots = selectionState.selectedSlots
        selectionState = newState.copy(errorMessage = null)
        if (oldSelectedSlots != selectionState.selectedSlots) {
            currentRequestId = UUID.randomUUID().toString()
        }
        val selectedIds = selectionState.selectedSlots.map { it.slotId }.toSet()
        val oldSelectedIds = oldSelectedSlots.map { it.slotId }.toSet()

        // P1-2: Tối ưu DiffUtil: Chỉ tái tạo hàng chứa slot thay đổi, giữ nguyên reference các hàng khác
        val changedSlotIds = (selectedIds - oldSelectedIds) + (oldSelectedIds - selectedIds)
        val affectedStartTimes = changedSlotIds.map { it.substringAfterLast("_") }.toSet()

        val updatedMatrixRows = _uiState.value.matrixRows.map { row ->
            if (row.timeRaw !in affectedStartTimes) {
                row
            } else {
                val updatedSlots = row.slots.map { slot ->
                    when {
                        selectedIds.contains(slot.slotId) -> if (slot.status != SlotStatus.SELECTED) slot.copy(status = SlotStatus.SELECTED) else slot
                        slot.status == SlotStatus.SELECTED -> slot.copy(status = SlotStatus.AVAILABLE)
                        else -> slot
                    }
                }
                row.copy(slots = updatedSlots)
            }
        }

        val courtNameMap = activeCourts.associate { it.id to it.name }
        val incompleteHint = validateSlotSelectionUseCase.findIncompleteCourt(selectionState.selectedSlots, courtNameMap)
        val summaryText = incompleteHint ?: formatSelectionSummary(selectionState.selectedSlots)

        _uiState.update {
            it.copy(
                matrixRows = updatedMatrixRows,
                selectedSlots = selectionState.selectedSlots,
                selectedSlotIds = selectedIds,
                totalPrice = selectionState.totalPrice,
                depositAmount = selectionState.depositAmount,
                canProceed = selectionState.isValid,
                selectionDetailSummary = summaryText
            )
        }
    }

    fun onProceedClicked(online: Boolean = true) {
        if (uiState.value.isHolding) return
        if (!online) {
            _uiEffect.trySend(BookingSlotUiEffect.RetryHold(currentRequestId))
            return
        }
        // 1. Kiểm tra đăng nhập (Q10, US4)
        val userId = sessionManager.currentUid()
        if (userId == null) {
            // Lưu trạng thái lựa chọn vào SavedStateHandle để khôi phục sau khi đăng nhập
            savedStateHandle["pending_selected_slot_ids"] = selectionState.selectedSlots.map { it.slotId }
            savedStateHandle["pending_selected_date"] = _uiState.value.selectedDate.toString()
            viewModelScope.launch {
                _uiEffect.send(BookingSlotUiEffect.NavigateToLogin)
            }
            return
        }

        // 2. Kiểm tra khoảng trống lẻ 1 khung (bám sát luật §5)
        val allCurrentSlots = _uiState.value.matrixRows.flatMap { it.slots }
        val courtGroups = selectionState.selectedSlots.groupBy { it.courtId }
        val courtNameMap = activeCourts.associate { it.id to it.name }

        for ((courtId, courtSlots) in courtGroups) {
            val invalidGaps = validateSlotSelectionUseCase.findSingleSlotGaps(courtSlots)
            if (invalidGaps.isNotEmpty()) {
                val gap = invalidGaps.first()
                val courtName = courtNameMap[courtId] ?: "Sân"

                // Tìm ô trống lẻ trong ma trận
                val gapSlot = allCurrentSlots.find {
                    it.courtId == courtId && it.startTime == gap.gapStartTime && it.endTime == gap.gapEndTime
                }
                val canAdd = gapSlot != null &&
                    gapSlot.status == SlotStatus.AVAILABLE &&
                    courtSlots.size + 1 <= ValidateSlotSelectionUseCase.MAX_SLOTS_PER_COURT

                // Khối phía sau khoảng trống lẻ
                val trailingSlots = courtSlots.filter { it.startTime >= gap.gapEndTime }.sortedBy { it.startTime }
                val trailingRange = if (trailingSlots.isNotEmpty()) {
                    val start = formatHourMinute(trailingSlots.first().startTime)
                    val end = formatHourMinute(trailingSlots.last().endTime)
                    "$start–$end"
                } else {
                    ""
                }

                viewModelScope.launch {
                    _uiEffect.send(
                        BookingSlotUiEffect.ShowGapResolutionDialog(
                            courtName = courtName,
                            gapInfo = gap,
                            canAddSlot = canAdd,
                            gapSlotToAdd = gapSlot,
                            trailingBlockSlotsToRemove = trailingSlots,
                            trailingBlockRange = trailingRange
                        )
                    )
                }
                return
            }
        }

        // 3. Kiểm tra điều kiện tối thiểu 2 slots và tối đa 8 slots theo từng sân (FR-026)
        val validationResult = validateSlotSelectionUseCase.validateForProceed(selectionState, courtNameMap)
        if (validationResult.isFailure) {
            val msg = validationResult.exceptionOrNull()?.message
                ?: "Vui lòng chọn tối thiểu 2 khung giờ cho mỗi sân"
            viewModelScope.launch {
                _uiEffect.send(BookingSlotUiEffect.ShowErrorSnackbar(msg))
            }
            return
        }

        // 3. Thực thi giữ chỗ 5 phút nguyên tử đa sân trong 1 transaction (Q1, Q4, Q8)
        val dateString = _uiState.value.selectedDate.format(dateFormatter)
        val slotIds = selectionState.selectedSlots.map { it.slotId }
        val requestId = currentRequestId

        val requested = selectionState
        _uiState.update { it.copy(isHolding = true) }
        viewModelScope.launch {

            val result = holdSlotsTransactionUseCase(
                venueId = venueId,
                courtId = "", // FirestoreBookingRemoteDataSource tự parse itemCourtId từ slotId
                date = dateString,
                slotIds = slotIds,
                userId = userId,
                requestId = requestId
            )

            result.onSuccess { holdResult ->
                when (holdResult) {
                    is HoldResult.Success -> {
                        savedStateHandle["holdUntil"] = holdResult.holdExpiresAtMillis
                        val courtDetails = buildCourtDetailsForConfirm(requested.selectedSlots)
                        val args = HoldToPaymentArgs(
                            bookingId = holdResult.bookingId,
                            venueId = venueId,
                            venueName = _uiState.value.venueName.ifEmpty { "Cơ sở $venueId" },
                            venueAddress = _uiState.value.venueAddress,
                            districtName = _uiState.value.districtName,
                            photoUrl = _uiState.value.photoUrl.orEmpty(),
                            isRecurring = false,
                            totalSessions = 1,
                            subtotalAmount = requested.totalPrice,
                            slotIds = slotIds.toTypedArray(),
                            holdExpiresAtMillis = holdResult.holdExpiresAtMillis,
                            courtDetails = courtDetails.toTypedArray()
                        )
                        _uiState.update { it.copy(isHolding = false) }
                        _uiEffect.send(BookingSlotUiEffect.NavigateToBookingSummary(args))
                    }

                    is HoldResult.Conflict -> {
                        _uiState.update { it.copy(isHolding = false) }
                        // Q8: Chỉ loại bỏ slot mất, nêu tên slot mất, giữ nguyên slot còn trống
                        handleHoldConflict(holdResult.conflictedSlotIds)
                    }
                }
            }.onFailure { error ->
                _uiState.update { it.copy(isHolding = false) }
                when (error) {
                    AppError.Network, AppError.Timeout -> _uiEffect.send(BookingSlotUiEffect.RetryHold(requestId))
                    else -> _uiEffect.send(BookingSlotUiEffect.ShowErrorSnackbar(
                        error.message ?: "Có lỗi xảy ra khi giữ chỗ, vui lòng thử lại"
                    ))
                }
            }
        }
    }

    fun onHoldReleased() {
        savedStateHandle.remove<Long>("holdUntil")
        ownHoldObserved = false
        currentRequestId = UUID.randomUUID().toString()
    }

    fun retryHold(requestId: String, online: Boolean) {
        if (requestId == currentRequestId && uiState.value.canProceed) onProceedClicked(online)
    }

    private fun handleHoldConflict(conflictedSlotIds: List<String>) {
        currentRequestId = UUID.randomUUID().toString()
        val lostSlotNames = selectionState.selectedSlots
            .filter { conflictedSlotIds.contains(it.slotId) }
            .map { formatSlotShortName(it) }

        val remainingSlots = selectionState.selectedSlots.filter {
            !conflictedSlotIds.contains(it.slotId)
        }

        val (newTotal, newDeposit) = calculateTotalPriceUseCase(remainingSlots)
        val isValid = validateSlotSelectionUseCase.isSelectionValid(remainingSlots)
        selectionState = SlotSelectionState(
            selectedSlots = remainingSlots,
            totalPrice = newTotal,
            depositAmount = newDeposit,
            isValid = isValid
        )

        val selectedIds = remainingSlots.map { it.slotId }.toSet()
        val affectedStartTimes = conflictedSlotIds.map { it.substringAfterLast("_") }.toSet()

        val updatedMatrixRows = _uiState.value.matrixRows.map { row ->
            if (row.timeRaw !in affectedStartTimes) {
                row
            } else {
                val updatedSlots = row.slots.map { slot ->
                    when {
                        selectedIds.contains(slot.slotId) -> if (slot.status != SlotStatus.SELECTED) slot.copy(status = SlotStatus.SELECTED) else slot
                        slot.slotId in conflictedSlotIds && slot.status == SlotStatus.SELECTED -> slot.copy(status = SlotStatus.HELD)
                        else -> slot
                    }
                }
                row.copy(slots = updatedSlots)
            }
        }

        val courtNameMap = activeCourts.associate { it.id to it.name }
        val incompleteHint = validateSlotSelectionUseCase.findIncompleteCourt(remainingSlots, courtNameMap)
        val summaryText = incompleteHint ?: formatSelectionSummary(remainingSlots)

        _uiState.update {
            it.copy(
                matrixRows = updatedMatrixRows,
                selectedSlots = remainingSlots,
                selectedSlotIds = selectedIds,
                totalPrice = newTotal,
                depositAmount = newDeposit,
                canProceed = selectionState.isValid,
                selectionDetailSummary = summaryText
            )
        }

        val message = if (lostSlotNames.isNotEmpty()) {
            "Khung giờ ${lostSlotNames.joinToString(", ")} vừa có người đặt hoặc giữ chỗ. Đã giữ lại các khung giờ còn trống."
        } else {
            "Một số khung giờ bạn chọn vừa có người đặt hoặc giữ chỗ. Đã cập nhật lại."
        }

        viewModelScope.launch {
            _uiEffect.send(BookingSlotUiEffect.ShowConflictWarning(message))
        }
    }

    fun onAddGapSlot(slot: TimeSlot) {
        onSlotClicked(slot)
    }

    fun onRemoveTrailingBlock(slotsToRemove: List<TimeSlot>) {
        val remainingSlots = selectionState.selectedSlots.filterNot { selected ->
            slotsToRemove.any { it.slotId == selected.slotId }
        }
        applyUpdatedSlots(remainingSlots)
    }

    private fun applyUpdatedSlots(slots: List<TimeSlot>) {
        currentRequestId = UUID.randomUUID().toString()
        val oldSelectedIds = selectionState.selectedSlots.map { it.slotId }.toSet()
        val newSelectedIds = slots.map { it.slotId }.toSet()
        val changedSlotIds = (newSelectedIds - oldSelectedIds) + (oldSelectedIds - newSelectedIds)
        val affectedStartTimes = changedSlotIds.map { it.substringAfterLast("_") }.toSet()

        val (total, deposit) = calculateTotalPriceUseCase(slots)
        selectionState = selectionState.copy(
            selectedSlots = slots,
            totalPrice = total,
            depositAmount = deposit,
            isValid = validateSlotSelectionUseCase.isSelectionValid(slots)
        )

        val updatedMatrixRows = _uiState.value.matrixRows.map { row ->
            if (row.timeRaw !in affectedStartTimes) {
                row
            } else {
                val updatedSlots = row.slots.map { slot ->
                    when {
                        newSelectedIds.contains(slot.slotId) -> if (slot.status != SlotStatus.SELECTED) slot.copy(status = SlotStatus.SELECTED) else slot
                        slot.status == SlotStatus.SELECTED -> slot.copy(status = SlotStatus.AVAILABLE)
                        else -> slot
                    }
                }
                row.copy(slots = updatedSlots)
            }
        }

        val courtNameMap = activeCourts.associate { it.id to it.name }
        val incompleteHint = validateSlotSelectionUseCase.findIncompleteCourt(slots, courtNameMap)
        val summaryText = incompleteHint ?: formatSelectionSummary(slots)

        _uiState.update {
            it.copy(
                matrixRows = updatedMatrixRows,
                selectedSlots = slots,
                selectedSlotIds = newSelectedIds,
                totalPrice = total,
                depositAmount = deposit,
                canProceed = selectionState.isValid,
                selectionDetailSummary = summaryText
            )
        }
    }

    fun checkAndRestorePendingSelection() {
        val pendingSlotIds = savedStateHandle.get<List<String>>("pending_selected_slot_ids") ?: return
        val state = uiState.value
        if (state.isLoading || state.matrixRows.isEmpty() || latestBusySlotsUpdate == null) return
        savedStateHandle.remove<List<String>>("pending_selected_slot_ids")
        val pendingDate = savedStateHandle.remove<String>("pending_selected_date")
        if (pendingSlotIds.isEmpty() || pendingDate != state.selectedDate.toString()) return

        val available = state.matrixRows.flatMap { it.slots }.filter {
            it.slotId in pendingSlotIds && (it.status == SlotStatus.AVAILABLE || it.status == SlotStatus.SELECTED)
        }.map { it.copy(status = SlotStatus.SELECTED) }
        val lostSlotIds = pendingSlotIds - available.map { it.slotId }.toSet()
        applyUpdatedSlots(available)

        if (lostSlotIds.isNotEmpty()) {
            viewModelScope.launch {
                _uiEffect.send(
                    BookingSlotUiEffect.ShowConflictWarning(
                        "Một số khung giờ bạn chọn trước khi đăng nhập hiện đã không còn trống."
                    )
                )
            }
        }
    }

    fun hasSelectedSlots(): Boolean = _uiState.value.selectedSlotIds.isNotEmpty()

    fun clearSelection() {
        currentRequestId = UUID.randomUUID().toString()
        val oldSelectedIds = selectionState.selectedSlots.map { it.slotId }.toSet()
        selectionState = SlotSelectionState()
        val affectedStartTimes = oldSelectedIds.map { it.substringAfterLast("_") }.toSet()

        val updatedMatrixRows = _uiState.value.matrixRows.map { row ->
            if (row.timeRaw !in affectedStartTimes) {
                row
            } else {
                val updatedSlots = row.slots.map { slot ->
                    if (slot.status == SlotStatus.SELECTED) slot.copy(status = SlotStatus.AVAILABLE) else slot
                }
                row.copy(slots = updatedSlots)
            }
        }
        _uiState.update {
            it.copy(
                matrixRows = updatedMatrixRows,
                selectedSlots = emptyList(),
                selectedSlotIds = emptySet(),
                totalPrice = 0L,
                depositAmount = 0L,
                canProceed = false,
                selectionDetailSummary = ""
            )
        }
    }

    private fun observeRealtimeSlots(date: LocalDate) {
        realtimeSlotsJob?.cancel()
        val dateString = date.format(dateFormatter)
        _uiState.update { it.copy(availabilityReceived = false) }
        latestBusySlotsUpdate = null
        latestBusySlots = emptyList()

        realtimeSlotsJob = viewModelScope.launch {
            bookingRepository.getBusySlotsRealtime(venueId, dateString)
                .catch { error ->
                    _uiState.update { it.copy(errorMessage = error.message) }
                }
                .collect { update ->
                    // A listener can observe our own successful write before the transaction returns.
                    fun ours(slot: TimeSlot) = slot.status == SlotStatus.HELD && slot.holdRequestId == currentRequestId
                    if (_uiState.value.selectedDate.format(dateFormatter) != dateString) return@collect
                    ownHoldObserved = update.allBusySlots.any(::ours)
                    onBusySlotsUpdate(update.copy(
                        allBusySlots = update.allBusySlots.filterNot(::ours),
                        changes = update.changes.filterNot { ours(it.slot) && it.type != SlotChangeType.REMOVED }
                    ), dateString)
                    _uiState.update { it.copy(availabilityReceived = true) }
                    checkAndRestorePendingSelection()
                }
        }
    }

    private suspend fun onBusySlotsUpdate(update: BusySlotsUpdate, dateString: String) {
        latestBusySlots = update.allBusySlots
        latestBusySlotsUpdate = update

        if (activeCourts.isEmpty() || priceRules.isEmpty()) {
            return
        }

        // Bỏ qua nếu snapshot thuộc về ngày cũ (người dùng đã bấm sang ngày khác)
        if (_uiState.value.selectedDate.format(dateFormatter) != dateString) {
            return
        }

        // Tối ưu: Nếu là initial load của ngày mà Firestore trả về 0 busy slots (sân trống hoàn toàn)
        // và ma trận lạc quan đã hiển thị đầy đủ, không cần rebuild lại toàn bộ ma trận!
        if (update.isInitial && update.allBusySlots.isEmpty() && _uiState.value.matrixRows.isNotEmpty()) {
            return
        }

        if (update.isInitial || _uiState.value.matrixRows.isEmpty()) {
            processBusySlots(update.allBusySlots, dateString)
        } else {
            applyDeltaUpdate(update.changes, update.allBusySlots, dateString)
        }
    }

    fun startPeriodicExpiryCheck() {
        periodicExpiryJob?.cancel()
        periodicExpiryJob = viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                if (activeCourts.isNotEmpty() && !uiState.value.isHolding) {
                    val dateString = _uiState.value.selectedDate.format(dateFormatter)
                    processBusySlots(latestBusySlots, dateString)
                }
            }
        }
    }

    fun stopPeriodicExpiryCheck() {
        periodicExpiryJob?.cancel()
        periodicExpiryJob = null
    }

    private suspend fun processBusySlots(busySlots: List<TimeSlot>, dateString: String) {
        if (activeCourts.isEmpty() || priceRules.isEmpty()) return

        val snapshot = latestBusySlotsUpdate
        val now = serverTime.now()

        // P1-2: Sinh slot và ghép ma trận hoàn toàn trên background thread
        val builtMatrixRows = withContext(defaultDispatcher) {
            buildMatrix(
                courts = activeCourts,
                rules = priceRules,
                openTime = openTime,
                closeTime = closeTime,
                dateString = dateString,
                busySlots = busySlots,
                selectedSlotIds = emptySet(),
                currentTimeMillis = now
            )
        }

        // A date change or newer listener snapshot supersedes a slow periodic refresh.
        if (uiState.value.selectedDate.format(dateFormatter) != dateString || snapshot !== latestBusySlotsUpdate) return
        val selectedIds = selectionState.selectedSlots.map { it.slotId }.toSet()
        // Kiểm tra xung đột Realtime: nếu slot đang chọn bị người khác giữ/đặt mất
        val allSlotsFlat = builtMatrixRows.flatMap { it.slots }
        val conflictedSlots = allSlotsFlat.filter { slot ->
            selectedIds.contains(slot.slotId) &&
                    slot.status != SlotStatus.AVAILABLE
        }

        if (conflictedSlots.isNotEmpty()) {
            val remainingSlots = selectionState.selectedSlots.filter { selected ->
                conflictedSlots.none { it.slotId == selected.slotId }
            }
            currentRequestId = UUID.randomUUID().toString()
            val (newTotal, newDeposit) = calculateTotalPriceUseCase(remainingSlots)
            val isValid = validateSlotSelectionUseCase.isSelectionValid(remainingSlots)
            selectionState = SlotSelectionState(
                selectedSlots = remainingSlots,
                totalPrice = newTotal,
                depositAmount = newDeposit,
                isValid = isValid
            )
            _uiEffect.send(
                BookingSlotUiEffect.ShowConflictWarning(
                    "Khung giờ bạn chọn không còn khả dụng. Vui lòng chọn lại."
                )
            )
        }

        val currentSelectedIds = selectionState.selectedSlots.map { it.slotId }.toSet()
        val displayMatrixRows = builtMatrixRows.map { row ->
            val updatedSlots = row.slots.map { slot ->
                if (currentSelectedIds.contains(slot.slotId)) {
                    slot.copy(status = SlotStatus.SELECTED)
                } else {
                    slot
                }
            }
            row.copy(slots = updatedSlots)
        }

        val isFullyBooked = allSlotsFlat.isNotEmpty() && allSlotsFlat.all {
            it.status == SlotStatus.BOOKED || it.status == SlotStatus.HELD || it.status == SlotStatus.BLOCKED || it.status == SlotStatus.PAST
        }

        val courtNameMap = activeCourts.associate { it.id to it.name }
        val incompleteHint = validateSlotSelectionUseCase.findIncompleteCourt(selectionState.selectedSlots, courtNameMap)
        val summaryText = incompleteHint ?: formatSelectionSummary(selectionState.selectedSlots)

        _uiState.update {
            it.copy(
                isLoading = false,
                matrixRows = displayMatrixRows,
                slots = displayMatrixRows.flatMap { it.slots },
                selectedSlots = selectionState.selectedSlots,
                selectedSlotIds = currentSelectedIds,
                totalPrice = selectionState.totalPrice,
                depositAmount = selectionState.depositAmount,
                canProceed = selectionState.isValid,
                isFullyBooked = isFullyBooked,
                selectionDetailSummary = summaryText
            )
        }
    }

    private suspend fun applyDeltaUpdate(
        changes: List<SlotChange>,
        allBusySlots: List<TimeSlot>,
        dateString: String
    ) {
        if (changes.isEmpty() || activeCourts.isEmpty() || priceRules.isEmpty()) return

        val currentRows = _uiState.value.matrixRows
        if (currentRows.isEmpty()) {
            processBusySlots(allBusySlots, dateString)
            return
        }

        val selectedIds = selectionState.selectedSlots.map { it.slotId }.toSet()
        val now = serverTime.now()

        val result = withContext(defaultDispatcher) {
            val isoDayOfWeek = generateDailySlotsUseCase.parseIsoDayOfWeek(dateString)
            val indexedRules = generateDailySlotsUseCase.indexPriceRules(priceRules, isoDayOfWeek)

            val conflictedSlotIds = mutableListOf<String>()
            val changesByStartTime = changes.groupBy { it.slot.startTime }

            val updatedRows = currentRows.map { row ->
                val rowChanges = changesByStartTime[row.timeRaw]
                if (rowChanges == null) {
                    row // Giữ nguyên object reference (DiffUtil skip O(1))
                } else {
                    val changeMap = rowChanges.associateBy { it.slot.slotId }
                    val updatedSlots = row.slots.map { slot ->
                        val change = changeMap[slot.slotId]
                        if (change == null) {
                            slot
                        } else {
                            when (change.type) {
                                SlotChangeType.REMOVED -> {
                                    val startMin = toMinutes(slot.startTime)
                                    val matchedRule = indexedRules.getRule(startMin)
                                    val isOutOfRule = matchedRule == null
                                    val price = matchedRule?.pricePerSlot ?: 0L
                                    var status = if (isOutOfRule) SlotStatus.BLOCKED else SlotStatus.AVAILABLE
                                    val blockReason = if (isOutOfRule) "NO_PRICE_RULE" else null
                                    val startMillis = calculateSlotStartMillis(dateString, slot.startTime)
                                    if (status == SlotStatus.AVAILABLE && startMillis > 0L && startMillis <= now) {
                                        status = SlotStatus.PAST
                                    }
                                    if (status == SlotStatus.AVAILABLE && selectedIds.contains(slot.slotId)) {
                                        status = SlotStatus.SELECTED
                                    }
                                    slot.copy(
                                        price = price,
                                        status = status,
                                        blockReason = blockReason,
                                        holdExpiresAtMillis = null
                                    )
                                }
                                SlotChangeType.ADDED, SlotChangeType.MODIFIED -> {
                                    val cSlot = change.slot
                                    val startMin = toMinutes(cSlot.startTime)
                                    val matchedRule = indexedRules.getRule(startMin)
                                    val isOutOfRule = matchedRule == null
                                    val price = matchedRule?.pricePerSlot ?: cSlot.price

                                    var status = cSlot.status
                                    var holdExpiresAt = cSlot.holdExpiresAtMillis
                                    var blockReason = cSlot.blockReason

                                    // P0-4: HELD hết hạn -> AVAILABLE
                                    if (status == SlotStatus.HELD && holdExpiresAt != null && holdExpiresAt <= now) {
                                        status = if (isOutOfRule) SlotStatus.BLOCKED else SlotStatus.AVAILABLE
                                        blockReason = if (isOutOfRule) "NO_PRICE_RULE" else null
                                        holdExpiresAt = null
                                    }

                                    if (selectedIds.contains(cSlot.slotId) &&
                                        (status == SlotStatus.HELD || status == SlotStatus.BOOKED || status == SlotStatus.BLOCKED)
                                    ) {
                                        conflictedSlotIds.add(cSlot.slotId)
                                    }

                                    slot.copy(
                                        price = price,
                                        status = status,
                                        blockReason = blockReason,
                                        holdExpiresAtMillis = holdExpiresAt
                                    )
                                }
                            }
                        }
                    }
                    row.copy(slots = updatedSlots)
                }
            }
            Triple(updatedRows, conflictedSlotIds, updatedRows.flatMap { it.slots })
        }

        if (uiState.value.selectedDate.format(dateFormatter) != dateString) return
        if (uiState.value.matrixRows !== currentRows) {
            processBusySlots(allBusySlots, dateString)
            return
        }
        val (updatedRows, conflictedSlotIds, allSlotsFlat) = result

        if (conflictedSlotIds.isNotEmpty()) {
            val remainingSlots = selectionState.selectedSlots.filterNot { it.slotId in conflictedSlotIds }
            currentRequestId = UUID.randomUUID().toString()
            val (newTotal, newDeposit) = calculateTotalPriceUseCase(remainingSlots)
            val isValid = validateSlotSelectionUseCase.isSelectionValid(remainingSlots)
            selectionState = SlotSelectionState(
                selectedSlots = remainingSlots,
                totalPrice = newTotal,
                depositAmount = newDeposit,
                isValid = isValid
            )
            _uiEffect.send(
                BookingSlotUiEffect.ShowConflictWarning(
                    "Khung giờ bạn chọn vừa có người đặt hoặc giữ chỗ. Vui lòng chọn lại."
                )
            )
        }

        val isFullyBooked = allSlotsFlat.isNotEmpty() && allSlotsFlat.all {
            it.status == SlotStatus.BOOKED || it.status == SlotStatus.HELD || it.status == SlotStatus.BLOCKED || it.status == SlotStatus.PAST
        }

        val courtNameMap = activeCourts.associate { it.id to it.name }
        val incompleteHint = validateSlotSelectionUseCase.findIncompleteCourt(selectionState.selectedSlots, courtNameMap)
        val summaryText = incompleteHint ?: formatSelectionSummary(selectionState.selectedSlots)

        _uiState.update {
            it.copy(
                matrixRows = updatedRows,
                slots = allSlotsFlat,
                selectedSlots = selectionState.selectedSlots,
                selectedSlotIds = selectionState.selectedSlots.map { s -> s.slotId }.toSet(),
                totalPrice = selectionState.totalPrice,
                depositAmount = selectionState.depositAmount,
                canProceed = selectionState.isValid,
                isFullyBooked = isFullyBooked,
                selectionDetailSummary = summaryText
            )
        }
    }

    private fun buildMatrix(
        courts: List<Court>,
        rules: List<PriceRule>,
        openTime: String,
        closeTime: String,
        dateString: String,
        busySlots: List<TimeSlot>,
        selectedSlotIds: Set<String>,
        currentTimeMillis: Long
    ): List<SlotMatrixRow> {
        if (courts.isEmpty()) return emptyList()

        val isoDayOfWeek = generateDailySlotsUseCase.parseIsoDayOfWeek(dateString)
        val indexedRules = generateDailySlotsUseCase.indexPriceRules(rules, isoDayOfWeek)

        val courtSlotsMap = courts.associate { court ->
            court.id to generateDailySlotsUseCase(
                courtId = court.id,
                date = dateString,
                openTime = openTime,
                closeTime = closeTime,
                priceRules = rules,
                busySlots = busySlots,
                selectedSlotIds = selectedSlotIds,
                currentTimeMillis = currentTimeMillis,
                precomputedRules = indexedRules
            )
        }

        val sampleCourtSlots = courtSlotsMap[courts.first().id] ?: emptyList()
        return sampleCourtSlots.indices.map { slotIdx ->
            val sampleSlot = sampleCourtSlots[slotIdx]
            val rowSlots = courts.mapNotNull { court ->
                courtSlotsMap[court.id]?.getOrNull(slotIdx)
            }
            SlotMatrixRow(
                timeFormatted = formatHourMinute(sampleSlot.startTime),
                timeRaw = sampleSlot.startTime,
                slots = rowSlots
            )
        }
    }

    private fun toMinutes(hhmm: String): Int {
        val h = hhmm.substring(0, 2).toIntOrNull() ?: 0
        val m = hhmm.substring(2, 4).toIntOrNull() ?: 0
        return h * 60 + m
    }

    private fun calculateSlotStartMillis(date: String, startTime: String): Long {
        return try {
            val year = date.substring(0, 4).toInt()
            val month = date.substring(4, 6).toInt()
            val day = date.substring(6, 8).toInt()
            val hour = startTime.substring(0, 2).toInt()
            val minute = startTime.substring(2, 4).toInt()
            java.time.ZonedDateTime.of(
                year, month, day, hour, minute, 0, 0,
                zoneVietnam
            ).toInstant().toEpochMilli()
        } catch (e: Exception) {
            0L
        }
    }

    private fun computePeakHourBanner(rules: List<PriceRule>, date: LocalDate): String? {
        val day = com.example.booking_app.core.pricing.DayConvention.fromDayOfWeek(date.dayOfWeek)
        val dayRules = rules.filter { day in it.daysOfWeek }
        if (dayRules.map { it.pricePerHour }.distinct().size < 2) return null
        val peakRule = dayRules.maxByOrNull { it.pricePerHour } ?: return null
        val startFormatted = formatHourMinute(peakRule.startTime)
        val endFormatted = formatHourMinute(peakRule.endTime)
        val priceFormatted = currencyFormatter.format(peakRule.pricePerHour)
        return "Giờ cao điểm $startFormatted–$endFormatted · <b>$priceFormatted đ/giờ</b>"
    }

    private fun formatSelectionSummary(slots: List<TimeSlot>): String {
        if (slots.isEmpty()) return ""
        val courtGroups = slots.groupBy { it.courtId }
        val parts = mutableListOf<String>()

        for ((courtId, courtSlots) in courtGroups) {
            val courtName = activeCourts.find { it.id == courtId }?.name ?: "Sân"
            val hours = courtSlots.size * 0.5
            val hoursText = if (hours % 1.0 == 0.0) "${hours.toInt()} giờ" else "$hours giờ"
            val dateText = formatDateForSummary(courtSlots.first().date)
            parts.add("$courtName · $dateText · ${formatRanges(courtSlots)} · $hoursText")
        }
        return parts.joinToString("\n")
    }

    private fun buildCourtDetailsForConfirm(slots: List<TimeSlot>): List<String> {
        val courtGroups = slots.groupBy { it.courtId }
        val result = mutableListOf<String>()
        var courtIndex = 1

        for ((courtId, courtSlots) in courtGroups) {
            val court = activeCourts.find { it.id == courtId }
            val courtBadge = "S$courtIndex"
            val courtName = court?.name ?: "Sân $courtIndex"
            val surfaceType = court?.surfaceType.orEmpty()
            val dateText = formatDateForSummary(courtSlots.first().date)
            val timeRangeText = formatRanges(courtSlots)
            val subtotal = courtSlots.sumOf { it.price }

            result.add("$courtBadge|$courtName|$surfaceType|$dateText|$timeRangeText|$subtotal")
            courtIndex++
        }
        return result
    }

    private fun formatDateForSummary(dateStr: String): String {
        return try {
            val date = if (dateStr.length == 8 && dateStr.all { it.isDigit() }) {
                val y = dateStr.substring(0, 4).toInt()
                val m = dateStr.substring(4, 6).toInt()
                val d = dateStr.substring(6, 8).toInt()
                LocalDate.of(y, m, d)
            } else {
                LocalDate.parse(dateStr)
            }
            val dow = when (date.dayOfWeek) {
                java.time.DayOfWeek.MONDAY -> "T2"
                java.time.DayOfWeek.TUESDAY -> "T3"
                java.time.DayOfWeek.WEDNESDAY -> "T4"
                java.time.DayOfWeek.THURSDAY -> "T5"
                java.time.DayOfWeek.FRIDAY -> "T6"
                java.time.DayOfWeek.SATURDAY -> "T7"
                java.time.DayOfWeek.SUNDAY -> "CN"
                else -> ""
            }
            val dayMonth = String.format(Locale.US, "%02d/%02d", date.dayOfMonth, date.monthValue)
            "$dow, $dayMonth"
        } catch (e: Exception) {
            dateStr
        }
    }

    private fun formatSlotShortName(slot: TimeSlot): String {
        val courtName = activeCourts.find { it.id == slot.courtId }?.name ?: "Sân"
        val time = formatHourMinute(slot.startTime)
        return "$time ($courtName)"
    }

    private fun formatHourMinute(hhmm: String): String {
        if (hhmm.length < 4) return hhmm
        return "${hhmm.substring(0, 2)}:${hhmm.substring(2, 4)}"
    }

    // Không tính khoảng nghỉ giữa hai cụm giờ vào phần mô tả của sân.
    private fun formatRanges(courtSlots: List<TimeSlot>): String {
        val sorted = courtSlots.sortedBy { it.startTime }
        val ranges = mutableListOf<String>()
        var start = sorted.first().startTime
        sorted.forEachIndexed { index, slot ->
            val next = sorted.getOrNull(index + 1)
            if (slot.endTime != next?.startTime) {
                ranges.add("${formatHourMinute(start)} – ${formatHourMinute(slot.endTime)}")
                if (next != null) start = next.startTime
            }
        }
        return ranges.joinToString(", ")
    }
}
