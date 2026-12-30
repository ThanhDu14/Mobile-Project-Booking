package com.example.booking_app.feature.booking.domain

import com.example.booking_app.feature.booking.domain.model.RecurringHoldResult
import com.example.booking_app.feature.booking.domain.model.RecurringSession
import com.example.booking_app.feature.booking.domain.model.RecurringSessionStatus
import com.example.booking_app.feature.booking.domain.repository.RecurringBookingRepository
import com.example.booking_app.feature.booking.domain.usecase.CreateRecurringHoldTransactionUseCase
import com.example.booking_app.feature.booking.fixture.RecurringBookingFixtures
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class CreateRecurringHoldTransactionUseCaseTest {

    private val repository = mockk<RecurringBookingRepository>()
    private lateinit var useCase: CreateRecurringHoldTransactionUseCase

    private val config = RecurringBookingFixtures.sampleConfig()
    private val venueId = "venue-01"
    private val userId = "user-01"
    private val requestId = "req-uuid-1234"

    @Before
    fun setUp() {
        useCase = CreateRecurringHoldTransactionUseCase(repository)
    }

    private fun sampleValidSessions(): List<RecurringSession> = (1..4).map { i ->
        RecurringSession(
            date = LocalDate.of(2026, 11, i),
            startTime = "1800",
            endTime = "2000",
            courtId = "court-01",
            courtName = "Sân 1",
            slotIds = listOf("c1_${i}_1800", "c1_${i}_1830"),
            price = 200_000L,
            status = RecurringSessionStatus.AVAILABLE
        )
    }

    @Test
    fun allSlotsAvailable_holdTransactionSucceedsWithGroupId() = runTest {
        val sessions = sampleValidSessions()
        val expectedExpiresAt = System.currentTimeMillis() + 300_000L
        coEvery {
            repository.holdRecurringBookingTransaction(
                venueId = venueId,
                config = config,
                sessions = sessions,
                userId = userId,
                requestId = requestId
            )
        } returns Result.success(RecurringHoldResult.Success("rec-group-123", expectedExpiresAt))

        val result = useCase(
            venueId = venueId,
            config = config,
            sessions = sessions,
            userId = userId,
            requestId = requestId
        )

        assertTrue(result.isSuccess)
        val holdResult = result.getOrThrow()
        assertTrue(holdResult is RecurringHoldResult.Success)
        val success = holdResult as RecurringHoldResult.Success
        assertEquals("rec-group-123", success.recurringGroupId)
        assertEquals(expectedExpiresAt, success.holdExpiresAtMillis)

        coVerify(exactly = 1) {
            repository.holdRecurringBookingTransaction(venueId, config, sessions, userId, requestId)
        }
    }

    @Test
    fun oneSlotOccupied_allOrNothingRollback_returnsConflictedDates() = runTest {
        val sessions = sampleValidSessions()
        val conflictedDate = LocalDate.of(2026, 11, 2)
        coEvery {
            repository.holdRecurringBookingTransaction(
                venueId = venueId,
                config = config,
                sessions = sessions,
                userId = userId,
                requestId = requestId
            )
        } returns Result.success(RecurringHoldResult.Conflict(listOf(conflictedDate)))

        val result = useCase(
            venueId = venueId,
            config = config,
            sessions = sessions,
            userId = userId,
            requestId = requestId
        )

        assertTrue(result.isSuccess)
        val holdResult = result.getOrThrow()
        assertTrue(holdResult is RecurringHoldResult.Conflict)
        val conflict = holdResult as RecurringHoldResult.Conflict
        assertEquals(listOf(conflictedDate), conflict.conflictedSessionDates)
    }

    @Test
    fun transactionBudgetIncludesReadsAndRejectsDuplicateSlots() = runTest {
        // 3 + 56 buổi + 2 × 220 slot = 499 thao tác.
        val sessions = List(56) { i ->
            sampleValidSessions().first().copy(
                date = LocalDate.of(2026, 11, 1).plusDays(i.toLong()),
                slotIds = List(if (i < 4) 3 else 4) { "c1_${i}_$it" }
            )
        }
        coEvery {
            repository.holdRecurringBookingTransaction(any(), any(), any(), any(), any())
        } returns Result.success(RecurringHoldResult.Success("group-499", 123L))

        suspend fun hold(rows: List<RecurringSession>) = useCase(venueId, config, rows, userId, requestId)
        assertTrue(hold(sessions).isSuccess)
        val split = sessions.last().slotIds.chunked(2).map { sessions.last().copy(slotIds = it) }
        assertTrue(hold(sessions.dropLast(1) + split).isFailure) // 500
        assertTrue(hold(sessions + sampleValidSessions()).isFailure)
        assertTrue(hold(sampleValidSessions() + sampleValidSessions().first()).isFailure)
        coVerify(exactly = 1) { repository.holdRecurringBookingTransaction(any(), any(), any(), any(), any()) }
    }
}
