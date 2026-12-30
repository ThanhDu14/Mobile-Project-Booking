package com.example.booking_app.feature.booking.ui

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.example.booking_app.core.session.FakeSessionManager
import com.example.booking_app.core.session.SessionState
import com.example.booking_app.core.testing.MainDispatcherRule
import com.example.booking_app.feature.booking.domain.model.BusySlotsUpdate
import com.example.booking_app.feature.booking.domain.model.Court
import com.example.booking_app.feature.booking.domain.model.HoldResult
import com.example.booking_app.feature.booking.domain.model.PriceRule
import com.example.booking_app.feature.booking.domain.model.SlotChange
import com.example.booking_app.feature.booking.domain.model.SlotChangeType
import com.example.booking_app.feature.booking.domain.model.SlotStatus
import com.example.booking_app.feature.booking.domain.model.TimeSlot
import com.example.booking_app.feature.booking.domain.model.VenueInfo
import com.example.booking_app.feature.booking.domain.repository.BookingRepository
import com.example.booking_app.feature.booking.domain.usecase.CalculateTotalPriceUseCase
import com.example.booking_app.feature.booking.domain.usecase.GenerateDailySlotsUseCase
import com.example.booking_app.feature.booking.domain.usecase.HoldSlotsTransactionUseCase
import com.example.booking_app.feature.booking.domain.usecase.ReleaseHoldUseCase
import com.example.booking_app.feature.booking.domain.usecase.ValidateSlotSelectionUseCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class BookingSlotGridViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val repository: BookingRepository = mockk(relaxed = true)
    // Giờ server giả: mặc định bằng giờ máy; test lệch giờ đặt serverOffset.
    private var serverOffset = 0L
    private val serverTime: com.example.booking_app.feature.booking.data.time.ServerTimeOffsetProvider = mockk {
        every { now() } answers { System.currentTimeMillis() + serverOffset }
    }
    private val sessionManager = FakeSessionManager()
    private val validateSlotSelectionUseCase = ValidateSlotSelectionUseCase()
    private val calculateTotalPriceUseCase = CalculateTotalPriceUseCase()
    private val generateDailySlotsUseCase = GenerateDailySlotsUseCase()
    private lateinit var holdSlotsTransactionUseCase: HoldSlotsTransactionUseCase
    private lateinit var releaseHoldUseCase: ReleaseHoldUseCase

    private val venueId = "demo-truong-chinh-909"

    @Test fun suggestionWaitsForAvailabilityAndRejectsLostSlotOrStaleTakeover() = runTest {
        sessionManager.sessionState.value = SessionState.SignedIn("u1", com.example.booking_app.core.session.AppRole.PLAYER, true)
        val date = LocalDate.now(com.example.booking_app.core.schedule.BookingWindow.ZONE).plusDays(1)
            .format(DateTimeFormatter.BASIC_ISO_DATE)
        val args = mapOf("venueId" to venueId, "date" to date, "startTime" to "1900", "endTime" to "2000",
            "courtId" to "c1", "assistantActionId" to "suggestion-1", "assistantHourly" to 130000L)
        val updates = MutableSharedFlow<BusySlotsUpdate>()
        every { repository.getBusySlotsRealtime(venueId, date) } returns updates
        val handle = SavedStateHandle(args)
        val vm = createViewModel(handle)
        testScheduler.advanceUntilIdle()
        assertEquals(null, vm.currentProposal())
        updates.emit(BusySlotsUpdate(emptyList(), true))
        testScheduler.advanceUntilIdle()
        val first = requireNotNull(vm.currentProposal())
        val other = vm.uiState.value.matrixRows.first { it.timeRaw == "1900" }.slots.single { it.courtId == "c2" }
        vm.onSlotClicked(other)
        assertFalse(vm.confirmProposal(first))
        val replacement = requireNotNull(vm.currentProposal())
        assertEquals(setOf(other.slotId), replacement.replaces)
        updates.emit(BusySlotsUpdate(listOf(first.slots.last().copy(status = SlotStatus.BOOKED)), true))
        testScheduler.advanceUntilIdle()
        assertFalse(vm.confirmProposal(replacement))
        assertEquals(setOf(other.slotId), vm.uiState.value.selectedSlotIds)
        vm.dismissProposal()
        assertEquals("suggestion-1", handle.get<String>("consumedAssistantAction"))
        io.mockk.coVerify(exactly = 0) { repository.holdSlotsAtomic(any(), any(), any(), any(), any(), any()) }
    }

    @Test fun budgetIsCheckedAgainAndConsentReplacesTheWholeSelectionOnce() = runTest {
        sessionManager.sessionState.value = SessionState.SignedIn("u1", com.example.booking_app.core.session.AppRole.PLAYER, true)
        val handle = SavedStateHandle(mapOf("venueId" to venueId,
            "date" to LocalDate.now(com.example.booking_app.core.schedule.BookingWindow.ZONE).plusDays(1)
                .format(DateTimeFormatter.BASIC_ISO_DATE),
            "startTime" to "1900", "endTime" to "2000", "courtId" to "c1",
            "assistantActionId" to "suggestion-2", "assistantHourly" to 90000L,
            "assistantPriceUnit" to "TOTAL", "assistantMax" to 129999L))
        val vm = createViewModel(handle)
        testScheduler.advanceUntilIdle()
        assertEquals(null, vm.currentProposal())
        handle["assistantMax"] = 130000L
        vm.onSlotClicked(vm.uiState.value.matrixRows.first { it.timeRaw == "1900" }.slots.last())
        val proposal = requireNotNull(vm.currentProposal())
        assertTrue(proposal.replaces.isNotEmpty())
        assertTrue(vm.confirmProposal(proposal))
        assertEquals(proposal.slots.map { it.slotId }.toSet(), vm.uiState.value.selectedSlotIds)
        assertEquals(130000L, vm.uiState.value.totalPrice)
        assertEquals(null, vm.currentProposal())
        assertFalse(vm.confirmProposal(proposal))
        io.mockk.coVerify(exactly = 0) { repository.holdSlotsAtomic(any(), any(), any(), any(), any(), any()) }
    }

    @Test fun assistantProposalRequiresExplicitSelectionAndNeverHolds() = runTest {
        sessionManager.sessionState.value = SessionState.SignedIn("u1", com.example.booking_app.core.session.AppRole.PLAYER, true)
        val date = LocalDate.now(com.example.booking_app.core.schedule.BookingWindow.ZONE).plusDays(1)
        val vm = createViewModel(SavedStateHandle(mapOf(
            "venueId" to venueId, "date" to date.format(DateTimeFormatter.BASIC_ISO_DATE),
            "startTime" to "1900", "endTime" to "2000", "assistantCourtId" to "c1", "assistantHourly" to 90000L
        )))
        testScheduler.advanceUntilIdle()
        val suggestion = requireNotNull(vm.currentProposal())
        assertTrue(suggestion.priceChanged)
        assertEquals(130000L, suggestion.total)
        assertTrue(vm.uiState.value.selectedSlots.isEmpty())
        assertFalse(vm.confirmProposal(suggestion.copy(total = 90000L)))
        assertTrue(vm.confirmProposal(suggestion))
        assertEquals(2, vm.uiState.value.selectedSlots.size)
        assertFalse(vm.confirmProposal(suggestion))
        assertEquals(2, vm.uiState.value.selectedSlots.size)
        io.mockk.coVerify(exactly = 0) { repository.holdSlotsAtomic(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun searchWindowSelectsDayAndOffersScrollWithoutSelectingSlots() = runTest {
        val date = LocalDate.now(com.example.booking_app.core.schedule.BookingWindow.ZONE).plusDays(30)
        val handle = SavedStateHandle(mapOf(
            "venueId" to venueId, "date" to date.format(DateTimeFormatter.BASIC_ISO_DATE),
            "startTime" to "1900", "endTime" to "2100",
        ))
        val vm = createViewModel(handle)
        assertEquals(date, vm.uiState.value.selectedDate)
        assertTrue(date in vm.uiState.value.dates)
        assertEquals("1900", vm.requestedStartFor(date))
        assertTrue(vm.uiState.value.selectedSlots.isEmpty())
        vm.markRequestedWindowShown()
        assertEquals(null, vm.requestedStartFor(date))
    }
    private val venueInfo = VenueInfo(
        id = venueId,
        name = "CLB Cầu Lông Trường Chinh 909",
        address = "909/6 Trường Chinh, Tây Thạnh, Tân Phú",
        districtName = "Tân Phú",
        openTime = "0500",
        closeTime = "2400"
    )

    private val courts = listOf(
        Court(id = "c1", name = "Sân 1", surfaceType = "Thảm", isActive = true, sortOrder = 1),
        Court(id = "c2", name = "Sân 2", surfaceType = "PU", isActive = true, sortOrder = 2)
    )

    private val priceRules = listOf(
        PriceRule(
            id = "r1",
            daysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7),
            startTime = "0500",
            endTime = "1800",
            pricePerHour = 80_000L,
            label = "NORMAL"
        ),
        PriceRule(
            id = "r2",
            daysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7),
            startTime = "1800",
            endTime = "2400",
            pricePerHour = 130_000L,
            label = "PEAK"
        )
    )

    @Test
    fun peakBannerFollowsSelectedDate() = runTest {
        val today = LocalDate.now(com.example.booking_app.core.schedule.BookingWindow.ZONE)
        val tomorrow = today.plusDays(1)
        val day = com.example.booking_app.core.pricing.DayConvention::fromDayOfWeek
        val rules = listOf(
            PriceRule("today-normal", listOf(day(today.dayOfWeek)), "0500", "1800", 80_000L, "NORMAL"),
            PriceRule("today", listOf(day(today.dayOfWeek)), "1800", "2400", 130_000L, "PEAK"),
            PriceRule("tomorrow-normal", listOf(day(tomorrow.dayOfWeek)), "0500", "1800", 80_000L, "NORMAL"),
            PriceRule("tomorrow", listOf(day(tomorrow.dayOfWeek)), "1800", "2400", 100_000L, "PEAK"),
            PriceRule("flat-day", listOf(day(tomorrow.plusDays(1).dayOfWeek)), "0500", "2400", 100_000L, "NORMAL"),
        )
        coEvery { repository.getPriceRules(venueId) } returns Result.success(rules)
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()
        assertTrue(vm.uiState.value.peakHourBannerText!!.contains("130.000"))
        vm.selectDate(tomorrow)
        assertTrue(vm.uiState.value.peakHourBannerText!!.contains("100.000"))
        vm.selectDate(tomorrow.plusDays(1))
        assertEquals(null, vm.uiState.value.peakHourBannerText)
    }

    @Before
    fun setUp() {
        holdSlotsTransactionUseCase = HoldSlotsTransactionUseCase(repository)
        releaseHoldUseCase = ReleaseHoldUseCase(repository)

        coEvery { repository.getVenueInfo(venueId) } returns Result.success(venueInfo)
        coEvery { repository.getPriceRules(venueId) } returns Result.success(priceRules)
        coEvery { repository.getActiveCourts(venueId) } returns Result.success(courts)
        coEvery { repository.getBusySlotsRealtime(venueId, any()) } returns flowOf(
            BusySlotsUpdate(allBusySlots = emptyList(), isInitial = true)
        )
    }

    private fun createViewModel(
        handle: SavedStateHandle = SavedStateHandle(mapOf("venueId" to venueId))
    ): BookingSlotGridViewModel {
        return BookingSlotGridViewModel(
            savedStateHandle = handle,
            sessionManager = sessionManager,
            bookingRepository = repository,
            validateSlotSelectionUseCase = validateSlotSelectionUseCase,
            calculateTotalPriceUseCase = calculateTotalPriceUseCase,
            generateDailySlotsUseCase = generateDailySlotsUseCase,
            holdSlotsTransactionUseCase = holdSlotsTransactionUseCase,
            releaseHoldUseCase = releaseHoldUseCase,
            serverTime = serverTime,
            defaultDispatcher = mainRule.dispatcher
        )
    }

    @Test
    fun loadInitialData_loadsVenueInfoAndConstructsMatrixRows() = runTest {
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("CLB Cầu Lông Trường Chinh 909", state.venueName)
        assertEquals("Tân Phú", state.districtName)
        assertFalse(state.isClosed)
        assertEquals(2, state.courts.size)
        assertTrue(state.matrixRows.isNotEmpty())
        // Each row should have 2 slots (for Court 1 and Court 2)
        assertEquals(2, state.matrixRows.first().slots.size)
        // Dynamic peak hour banner computed from price rules (Q5)
        assertNotNull(state.peakHourBannerText)
        assertTrue(state.peakHourBannerText!!.contains("130.000"))
    }

    @Test
    fun emptyVenueId_producesErrorAndClosedState() = runTest {
        val vm = createViewModel(handle = SavedStateHandle())
        val state = vm.uiState.value

        assertTrue(state.isClosed)
        assertTrue(state.errorMessage!!.contains("venueId không hợp lệ"))
    }

    @Test
    fun onSlotClicked_forUnavailableSlots_emitsAppropriateFeedbackWithoutChangingSelection() = runTest {
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()

        val bookedSlot = TimeSlot("s1", "c1", "20261027", "0600", "0630", 40000L, SlotStatus.BOOKED)
        val heldSlot = TimeSlot("s2", "c1", "20261027", "0630", "0700", 40000L, SlotStatus.HELD)
        val blockedSlot = TimeSlot("s3", "c1", "20261027", "0700", "0730", 40000L, SlotStatus.BLOCKED)
        val pastSlot = TimeSlot("s4", "c1", "20261027", "0730", "0800", 40000L, SlotStatus.PAST)

        vm.uiEffect.test {
            vm.onSlotClicked(bookedSlot)
            val effect1 = awaitItem()
            assertTrue(effect1 is BookingSlotUiEffect.ShowErrorSnackbar)
            assertEquals("Khung giờ này đã được đặt", (effect1 as BookingSlotUiEffect.ShowErrorSnackbar).message)

            vm.onSlotClicked(heldSlot)
            val effect2 = awaitItem()
            assertEquals("Khung giờ này đang được giữ", (effect2 as BookingSlotUiEffect.ShowErrorSnackbar).message)

            vm.onSlotClicked(blockedSlot)
            val effect3 = awaitItem()
            assertEquals("Khung giờ này không khả dụng", (effect3 as BookingSlotUiEffect.ShowErrorSnackbar).message)

            vm.onSlotClicked(pastSlot)
            val effect4 = awaitItem()
            assertEquals("Khung giờ này đã qua giờ", (effect4 as BookingSlotUiEffect.ShowErrorSnackbar).message)

            // Selection remains 0
            assertEquals(0, vm.uiState.value.selectedSlotsCount)
        }
    }

    @Test
    fun onProceedClicked_unauthenticated_savesPendingSelectionAndEmitsNavigateToLogin() = runTest {
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()

        // Chọn ngày mai để đảm bảo tất cả slot đều AVAILABLE (không bị PAST theo giờ hiện tại)
        vm.selectDate(vm.uiState.value.dates[1])
        testScheduler.advanceUntilIdle()

        // Select 2 continuous slots
        val row1Slot = vm.uiState.value.matrixRows[0].slots[0]
        val row2Slot = vm.uiState.value.matrixRows[1].slots[0]
        vm.onSlotClicked(row1Slot)
        vm.onSlotClicked(row2Slot)
        assertEquals(2, vm.uiState.value.selectedSlotsCount)

        vm.uiEffect.test {
            vm.onProceedClicked()
            val effect = awaitItem()
            assertTrue(effect is BookingSlotUiEffect.NavigateToLogin)
        }
    }

    @Test
    fun onProceedClicked_insufficientSlots_emitsErrorMessage() = runTest {
        // Sign in
        sessionManager.sessionState.value = SessionState.SignedIn(
            uid = "u1",
            appRole = com.example.booking_app.core.session.AppRole.PLAYER,
            emailVerified = true
        )
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()

        // Chọn ngày mai để đảm bảo tất cả slot đều AVAILABLE
        vm.selectDate(vm.uiState.value.dates[1])
        testScheduler.advanceUntilIdle()

        // Select only 1 slot
        val row1Slot = vm.uiState.value.matrixRows[0].slots[0]
        vm.onSlotClicked(row1Slot)
        assertEquals(1, vm.uiState.value.selectedSlotsCount)

        vm.uiEffect.test {
            vm.onProceedClicked()
            val effect = awaitItem()
            assertTrue(effect is BookingSlotUiEffect.ShowErrorSnackbar)
            assertTrue((effect as BookingSlotUiEffect.ShowErrorSnackbar).message.contains("tối thiểu 2 khung giờ"))
        }
        assertEquals("Sân 1 cần thêm 1 khung giờ liên tiếp mới đặt được (mỗi sân tối thiểu 2 khung, tức 1 giờ).", vm.uiState.value.selectionDetailSummary)
    }

    @Test
    fun onSlotClicked_whenCourtHas8Slots_blocks9thSlotWithCourtSnackbar() = runTest {
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()

        // Chọn ngày mai để đảm bảo tất cả slot đều AVAILABLE
        vm.selectDate(vm.uiState.value.dates[1])
        testScheduler.advanceUntilIdle()

        // Select 8 slots on Court 1 (slots[0] of each row)
        for (i in 0 until 8) {
            val slot = vm.uiState.value.matrixRows[i].slots[0]
            vm.onSlotClicked(slot)
        }
        assertEquals(8, vm.uiState.value.selectedSlotsCount)

        // Attempt 9th slot on Court 1
        val slot9Court1 = vm.uiState.value.matrixRows[8].slots[0]
        vm.uiEffect.test {
            vm.onSlotClicked(slot9Court1)
            val effect = awaitItem()
            assertTrue(effect is BookingSlotUiEffect.ShowErrorSnackbar)
            assertEquals("Sân 1 đã đủ 8 khung (4 giờ)", (effect as BookingSlotUiEffect.ShowErrorSnackbar).message)
        }
        assertEquals(8, vm.uiState.value.selectedSlotsCount)

        // Attempt 1st slot on Court 2 (slots[1]) -> allowed!
        val slot1Court2 = vm.uiState.value.matrixRows[0].slots[1]
        vm.onSlotClicked(slot1Court2)
        assertEquals(9, vm.uiState.value.selectedSlotsCount)
    }

    @Test
    fun onProceedClicked_holdConflict_removesOnlyConflictedSlots() = runTest {
        sessionManager.sessionState.value = SessionState.SignedIn(
            uid = "u1",
            appRole = com.example.booking_app.core.session.AppRole.PLAYER,
            emailVerified = true
        )
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()

        // Chọn ngày mai để đảm bảo tất cả slot đều AVAILABLE
        vm.selectDate(vm.uiState.value.dates[1])
        testScheduler.advanceUntilIdle()

        val row1Slot = vm.uiState.value.matrixRows[0].slots[0]
        val row2Slot = vm.uiState.value.matrixRows[1].slots[0]
        val row3Slot = vm.uiState.value.matrixRows[2].slots[0]
        vm.onSlotClicked(row1Slot)
        vm.onSlotClicked(row2Slot)
        vm.onSlotClicked(row3Slot)
        assertEquals(3, vm.uiState.value.selectedSlotsCount)

        // Conflict only on row1Slot
        coEvery {
            repository.holdSlotsAtomic(any(), any(), any(), any(), any(), any())
        } returns Result.success(HoldResult.Conflict(conflictedSlotIds = listOf(row1Slot.slotId)))

        vm.uiEffect.test {
            vm.onProceedClicked()
            testScheduler.advanceUntilIdle()
            val effect = awaitItem()
            assertTrue(effect is BookingSlotUiEffect.ShowConflictWarning)
            // Q8: Row 2 and Row 3 remain selected!
            assertEquals(2, vm.uiState.value.selectedSlotsCount)
            assertFalse(vm.uiState.value.selectedSlotIds.contains(row1Slot.slotId))
            assertTrue(vm.uiState.value.selectedSlotIds.contains(row2Slot.slotId))
            assertTrue(vm.uiState.value.selectedSlotIds.contains(row3Slot.slotId))
        }
    }

    @Test
    fun onProceedClicked_singleSlotGap_emitsShowGapResolutionDialog() = runTest {
        sessionManager.sessionState.value = SessionState.SignedIn(
            uid = "u1",
            appRole = com.example.booking_app.core.session.AppRole.PLAYER,
            emailVerified = true
        )
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()

        vm.selectDate(vm.uiState.value.dates[1])
        testScheduler.advanceUntilIdle()

        val slot0 = vm.uiState.value.matrixRows[0].slots[0]
        val slot1 = vm.uiState.value.matrixRows[1].slots[0]
        val slot3 = vm.uiState.value.matrixRows[3].slots[0]
        val slot4 = vm.uiState.value.matrixRows[4].slots[0]

        vm.onSlotClicked(slot0)
        vm.onSlotClicked(slot1)
        vm.onSlotClicked(slot3)
        vm.onSlotClicked(slot4)
        assertEquals(4, vm.uiState.value.selectedSlotsCount)

        vm.uiEffect.test {
            vm.onProceedClicked()
            val effect = awaitItem()
            assertTrue(effect is BookingSlotUiEffect.ShowGapResolutionDialog)
            val dialogEffect = effect as BookingSlotUiEffect.ShowGapResolutionDialog
            assertEquals("Sân 1", dialogEffect.courtName)
            assertTrue(dialogEffect.canAddSlot)
            assertNotNull(dialogEffect.gapSlotToAdd)
            assertEquals(2, dialogEffect.trailingBlockSlotsToRemove.size)
        }
    }

    @Test
    fun p1_2_matrixBuiltOnDefaultDispatcher_hasExpectedRowsAndSlots() = runTest {
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(38, state.matrixRows.size) // 05:00 to 24:00 = 19 hours * 2 = 38 slots
        assertEquals(2, state.matrixRows[0].slots.size)
        assertEquals("0500", state.matrixRows[0].timeRaw)
        assertEquals("2330", state.matrixRows.last().timeRaw)
    }

    @Test
    fun p1_3_raceCondition_snapshotArrivesBeforeMetadata_matrixBuiltSuccessfully() = runTest {
        val busyFlow = MutableSharedFlow<BusySlotsUpdate>(replay = 1)
        // Cùng múi giờ với ViewModel (giờ Việt Nam); LocalDate.now() theo máy chạy lệch một ngày từ 17:00 UTC.
        val selectedDateStr = java.time.LocalDate.now(com.example.booking_app.core.schedule.BookingWindow.ZONE)
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"))
        val bookedSlot = TimeSlot("c1_${selectedDateStr}_0600", "c1", selectedDateStr, "0600", "0630", 40000L, SlotStatus.BOOKED)

        // Snapshot arrives BEFORE metadata completes
        busyFlow.emit(BusySlotsUpdate(allBusySlots = listOf(bookedSlot), isInitial = true))
        coEvery { repository.getBusySlotsRealtime(venueId, any()) } returns busyFlow

        val vm = createViewModel()
        testScheduler.advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.matrixRows.isNotEmpty())
        val slot = state.matrixRows.flatMap { it.slots }.find { it.slotId == "c1_${selectedDateStr}_0600" }
        assertNotNull(slot)
        assertEquals(SlotStatus.BOOKED, slot!!.status)
    }

    @Test
    fun p1_3_optimisticRender_showsAvailableSlotsBeforeSnapshotArrives() = runTest {
        val busyFlow = MutableSharedFlow<BusySlotsUpdate>()
        coEvery { repository.getBusySlotsRealtime(venueId, any()) } returns busyFlow

        val vm = createViewModel()
        testScheduler.advanceUntilIdle()

        // Optimistic render: metadata completed, busyFlow hasn't emitted yet -> all slots AVAILABLE
        val optimisticState = vm.uiState.value
        assertFalse(optimisticState.isLoading)
        assertTrue(optimisticState.matrixRows.isNotEmpty())
        val selectedDateStr = optimisticState.selectedDate.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"))
        val slot = optimisticState.matrixRows.flatMap { it.slots }.find { it.slotId == "c1_${selectedDateStr}_0600" }
        assertNotNull(slot)
        // With optimistic rendering, slot is available with correct price
        assertEquals(40000L, slot!!.price)

        // Snapshot arrives later with busy slot
        val bookedSlot = TimeSlot("c1_${selectedDateStr}_0600", "c1", selectedDateStr, "0600", "0630", 40000L, SlotStatus.BOOKED)
        busyFlow.emit(BusySlotsUpdate(allBusySlots = listOf(bookedSlot), isInitial = true))
        testScheduler.advanceUntilIdle()

        val updatedState = vm.uiState.value
        val updatedSlot = updatedState.matrixRows.flatMap { it.slots }.find { it.slotId == "c1_${selectedDateStr}_0600" }
        assertEquals(SlotStatus.BOOKED, updatedSlot!!.status)
    }

    @Test
    fun p1_3_selectDate_rendersOptimisticMatrixImmediately() = runTest {
        val busyFlow = MutableSharedFlow<BusySlotsUpdate>()
        coEvery { repository.getBusySlotsRealtime(venueId, any()) } returns busyFlow

        val vm = createViewModel()
        testScheduler.advanceUntilIdle()

        val targetDate = vm.uiState.value.dates[3]
        val targetDateStr = targetDate.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"))

        // Select new date
        vm.selectDate(targetDate)
        testScheduler.advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(targetDate, state.selectedDate)
        assertTrue(state.matrixRows.isNotEmpty())
        // All slots for targetDate rendered optimistically
        assertTrue(state.matrixRows.first().slots.all { it.date == targetDateStr })
    }

    @Test
    fun p1_1_applyDelta_addedModifiedRemoved() = runTest {
        val busyFlow = MutableSharedFlow<BusySlotsUpdate>(replay = 1)
        coEvery { repository.getBusySlotsRealtime(venueId, any()) } returns busyFlow

        val vm = createViewModel()
        // Initialize with empty busy slots
        busyFlow.emit(BusySlotsUpdate(allBusySlots = emptyList(), isInitial = true))
        testScheduler.advanceUntilIdle()

        // Chọn ngày mai để tránh PAST
        val tomorrow = vm.uiState.value.dates[1]
        vm.selectDate(tomorrow)
        testScheduler.advanceUntilIdle()

        // 1. ADDED / MODIFIED: Slot becomes HELD
        val dateStr = tomorrow.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"))
        val heldSlot = TimeSlot("c1_${dateStr}_0700", "c1", dateStr, "0700", "0730", 40000L, SlotStatus.HELD, holdExpiresAtMillis = System.currentTimeMillis() + 300_000L)
        busyFlow.emit(
            BusySlotsUpdate(
                allBusySlots = listOf(heldSlot),
                isInitial = false,
                changes = listOf(SlotChange(type = SlotChangeType.ADDED, slot = heldSlot))
            )
        )
        testScheduler.advanceUntilIdle()

        var slot = vm.uiState.value.matrixRows.flatMap { it.slots }.find { it.slotId == heldSlot.slotId }
        assertEquals(SlotStatus.HELD, slot?.status)

        // 2. REMOVED: Hold released -> slot reverts to AVAILABLE
        busyFlow.emit(
            BusySlotsUpdate(
                allBusySlots = emptyList(),
                isInitial = false,
                changes = listOf(SlotChange(type = SlotChangeType.REMOVED, slot = heldSlot))
            )
        )
        testScheduler.advanceUntilIdle()

        slot = vm.uiState.value.matrixRows.flatMap { it.slots }.find { it.slotId == heldSlot.slotId }
        assertEquals(SlotStatus.AVAILABLE, slot?.status)
    }

    @Test
    fun pastSlotsFollowServerTimeNotTheDeviceClock() = runTest {
        // Đồng hồ máy chậm 3 ngày so với server: theo giờ server, mọi khung "ngày mai" của máy đều đã qua.
        // Trước đây lưới dùng giờ máy nên vẫn cho chọn, rồi server từ chối lúc giữ chỗ.
        serverOffset = 3L * 24 * 60 * 60 * 1000
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()
        vm.selectDate(vm.uiState.value.dates[1])
        testScheduler.advanceUntilIdle()

        val statuses = vm.uiState.value.matrixRows.flatMap { row -> row.slots.map { it.status } }.toSet()
        assertEquals(setOf(SlotStatus.PAST), statuses)
    }

    @Test
    fun p1_1_applyDelta_realtimeConflict_removesSelectedSlotAndWarns() = runTest {
        val busyFlow = MutableSharedFlow<BusySlotsUpdate>(replay = 1)
        coEvery { repository.getBusySlotsRealtime(venueId, any()) } returns busyFlow

        val vm = createViewModel()
        busyFlow.emit(BusySlotsUpdate(allBusySlots = emptyList(), isInitial = true))
        testScheduler.advanceUntilIdle()

        // Chọn ngày mai để tránh PAST
        val tomorrow = vm.uiState.value.dates[1]
        vm.selectDate(tomorrow)
        testScheduler.advanceUntilIdle()

        val row1Slot = vm.uiState.value.matrixRows[0].slots[0]
        val row2Slot = vm.uiState.value.matrixRows[1].slots[0]
        vm.onSlotClicked(row1Slot)
        vm.onSlotClicked(row2Slot)
        assertEquals(2, vm.uiState.value.selectedSlotsCount)

        // Delta arrives: row1Slot is booked by someone else
        val bookedConflictSlot = row1Slot.copy(status = SlotStatus.BOOKED)
        vm.uiEffect.test {
            busyFlow.emit(
                BusySlotsUpdate(
                    allBusySlots = listOf(bookedConflictSlot),
                    isInitial = false,
                    changes = listOf(SlotChange(type = SlotChangeType.MODIFIED, slot = bookedConflictSlot))
                )
            )
            testScheduler.advanceUntilIdle()

            val effect = awaitItem()
            assertTrue(effect is BookingSlotUiEffect.ShowConflictWarning)
            // row1Slot was removed from selection, row2Slot remains
            assertEquals(1, vm.uiState.value.selectedSlotsCount)
            assertFalse(vm.uiState.value.selectedSlotIds.contains(row1Slot.slotId))
            assertTrue(vm.uiState.value.selectedSlotIds.contains(row2Slot.slotId))
        }
    }

    @Test fun loginOrBackPreservesSelectedCellsWithoutFalseConflict() = runTest {
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()
        vm.selectDate(vm.uiState.value.dates[1])
        testScheduler.advanceUntilIdle()
        vm.uiState.value.matrixRows.take(2).forEach { vm.onSlotClicked(it.slots.first()) }
        val ids = vm.uiState.value.selectedSlotIds
        vm.uiEffect.test {
            repeat(2) { attempt ->
                vm.onProceedClicked()
                assertEquals(BookingSlotUiEffect.NavigateToLogin, awaitItem())
                if (attempt == 1) sessionManager.sessionState.value =
                    SessionState.SignedIn("u1", com.example.booking_app.core.session.AppRole.PLAYER, true)
                vm.checkAndRestorePendingSelection()
                testScheduler.advanceUntilIdle()
                expectNoEvents()
                assertEquals(ids, vm.uiState.value.selectedSlotIds)
                assertEquals(80000L, vm.uiState.value.totalPrice)
            }
        }
        io.mockk.coVerify(exactly = 0) { repository.holdSlotsAtomic(any(), any(), any(), any(), any(), any()) }
    }

    @Test fun restoredGuestWaitsForAvailabilityAndKeepsOnlyFreeCells() = runTest {
        val day = LocalDate.now(com.example.booking_app.core.schedule.BookingWindow.ZONE).plusDays(2)
        val date = day.format(DateTimeFormatter.BASIC_ISO_DATE)
        val ids = listOf("c1_${date}_0500", "c1_${date}_0530")
        val handle = SavedStateHandle(mapOf("venueId" to venueId,
            "pending_selected_date" to day.toString(), "pending_selected_slot_ids" to ids))
        val flow = MutableSharedFlow<BusySlotsUpdate>(replay = 1)
        coEvery { repository.getBusySlotsRealtime(venueId, date) } returns flow
        val vm = createViewModel(handle)
        vm.checkAndRestorePendingSelection()
        testScheduler.advanceUntilIdle()
        assertTrue(handle.contains("pending_selected_slot_ids"))
        vm.uiEffect.test {
            flow.emit(BusySlotsUpdate(listOf(TimeSlot(ids.first(), "c1", date, "0500", "0530", 40000L, SlotStatus.BOOKED)), true))
            testScheduler.advanceUntilIdle()
            assertTrue(awaitItem() is BookingSlotUiEffect.ShowConflictWarning)
            assertEquals(setOf(ids.last()), vm.uiState.value.selectedSlotIds)
            assertFalse(vm.uiState.value.canProceed)
            assertFalse(handle.contains("pending_selected_slot_ids"))
        }
    }

    @Test fun offlineAndDoubleTapCannotSendASecondRequestOrChangeTheQuote() = runTest {
        sessionManager.sessionState.value = SessionState.SignedIn("u1", com.example.booking_app.core.session.AppRole.PLAYER, true)
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()
        vm.selectDate(vm.uiState.value.dates[1])
        testScheduler.advanceUntilIdle()
        val slots = vm.uiState.value.matrixRows.take(3).map { it.slots.first() }
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        coEvery { repository.holdSlotsAtomic(any(), any(), any(), any(), any(), any()) } coAnswers {
            gate.await()
            Result.success(HoldResult.Success(arg<String>(5), System.currentTimeMillis() + 300000L))
        }
        vm.uiEffect.test {
            vm.onSlotClicked(slots.first(), online = false)
            assertTrue(awaitItem() is BookingSlotUiEffect.ShowErrorSnackbar)
            assertFalse(vm.hasSelectedSlots())
            slots.take(2).forEach { vm.onSlotClicked(it) }
            vm.onProceedClicked(online = false)
            val retry = awaitItem() as BookingSlotUiEffect.RetryHold
            io.mockk.coVerify(exactly = 0) { repository.holdSlotsAtomic(any(), any(), any(), any(), any(), any()) }
            vm.retryHold(retry.requestId, true)
            vm.onProceedClicked()
            vm.onSlotClicked(slots.last())
            vm.selectDate(vm.uiState.value.dates[2])
            assertTrue(vm.uiState.value.isHolding)
            assertEquals(2, vm.uiState.value.selectedSlotsCount)
            gate.complete(Unit)
            testScheduler.advanceUntilIdle()
            val result = (awaitItem() as BookingSlotUiEffect.NavigateToBookingSummary).args
            assertEquals(80000L, result.subtotalAmount)
            assertEquals(retry.requestId, result.bookingId)
            assertTrue(vm.holdInProgress())
            vm.onHoldReleased()
            assertFalse(vm.holdInProgress())
            vm.retryHold(retry.requestId, true)
            testScheduler.advanceUntilIdle()
            io.mockk.coVerify(exactly = 1) { repository.holdSlotsAtomic(any(), any(), any(), any(), any(), any()) }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun periodicCheckDropsSelectedSlotsThatHavePassedWithoutASnapshot() = runTest {
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()
        vm.selectDate(vm.uiState.value.dates[1])
        testScheduler.advanceUntilIdle()
        vm.uiState.value.matrixRows.take(2).forEach { vm.onSlotClicked(it.slots.first()) }
        assertTrue(vm.uiState.value.canProceed)
        serverOffset = 3L * 24 * 60 * 60 * 1000
        vm.startPeriodicExpiryCheck()
        try {
            testScheduler.advanceTimeBy(30001L)
            assertFalse(vm.hasSelectedSlots())
            assertFalse(vm.uiState.value.canProceed)
            assertEquals(0L, vm.uiState.value.totalPrice)
            assertTrue(vm.uiState.value.slots.all { it.status == SlotStatus.PAST })
        } finally {
            vm.stopPeriodicExpiryCheck()
        }
    }

    @Test fun separatedBlocksExcludeTheBreakFromSummaryAndConfirmation() = runTest {
        sessionManager.sessionState.value = SessionState.SignedIn("u1", com.example.booking_app.core.session.AppRole.PLAYER, true)
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()
        vm.selectDate(vm.uiState.value.dates[1])
        testScheduler.advanceUntilIdle()
        val rows = vm.uiState.value.matrixRows
        listOf(0, 1, 4, 5).forEach { vm.onSlotClicked(rows[it].slots.first()) }
        val ranges = "05:00 – 06:00, 07:00 – 08:00"
        assertTrue(vm.uiState.value.selectionDetailSummary.contains(ranges))
        coEvery { repository.holdSlotsAtomic(any(), any(), any(), any(), any(), any()) } coAnswers {
            Result.success(HoldResult.Success(arg<String>(5), System.currentTimeMillis() + 300000L))
        }
        vm.uiEffect.test {
            vm.onProceedClicked()
            testScheduler.advanceUntilIdle()
            val args = (awaitItem() as BookingSlotUiEffect.NavigateToBookingSummary).args
            assertTrue(args.courtDetails.single().contains(ranges))
            assertEquals(160000L, args.subtotalAmount)
        }
    }

    @Test fun switchingDayClearsSelectionAndCannotGoBeyondThirtyDays() = runTest {
        val vm = createViewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(LocalDate.now(com.example.booking_app.core.schedule.BookingWindow.ZONE), vm.uiState.value.selectedDate)
        vm.selectDate(vm.uiState.value.dates[1])
        testScheduler.advanceUntilIdle()
        val cells = vm.uiState.value.matrixRows.take(2).map { it.slots.first() }
        cells.forEach { vm.onSlotClicked(it) }
        vm.onSlotClicked(cells.last())
        assertEquals(40000L, vm.uiState.value.totalPrice)
        assertFalse(vm.uiState.value.canProceed)
        val last = vm.uiState.value.dates[30]
        vm.selectDate(last)
        vm.selectDate(last.plusDays(1))
        testScheduler.advanceUntilIdle()
        assertEquals(last, vm.uiState.value.selectedDate)
        assertFalse(vm.hasSelectedSlots())
        assertEquals(0L, vm.uiState.value.totalPrice)
    }
}
