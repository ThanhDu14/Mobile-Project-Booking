package com.example.booking_app.feature.booking.data

import com.example.booking_app.feature.booking.data.datasource.FirestoreBookingRemoteDataSource
import com.example.booking_app.feature.booking.data.time.ServerTimeOffsetProvider
import com.example.booking_app.feature.booking.domain.model.HoldResult
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Timestamp
import com.google.firebase.firestore.*
import io.mockk.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.Date

class SingleHoldTransactionTest {
    private val firestore = mockk<FirebaseFirestore>()
    private val tx = mockk<Transaction>(relaxed = true)
    private val time = mockk<ServerTimeOffsetProvider>(relaxed = true)
    private val data = FirestoreBookingRemoteDataSource(firestore, time)
    private val now = 1_700_000_000_000L
    private val ids = listOf("court_A_20301201_1700", "court_A_20301201_1730")
    private val refs = ids.associateWith { mockk<DocumentReference>() }
    private val docs = ids.associateWith { mockk<DocumentSnapshot>(relaxed = true) }

    @Before fun setup() {
        every { time.now() } returns now
        every { firestore.runTransaction<Any>(any()) } answers {
            Tasks.forResult(firstArg<Transaction.Function<Any>>().apply(tx))
        }
        val slots = mockk<CollectionReference>()
        every { firestore.collection("slots") } returns slots
        for ((id, ref) in refs) {
            every { slots.document(id) } returns ref
            every { tx.get(ref) } returns docs.getValue(id)
        }
    }

    private fun held(id: String, request: String, until: Long = now + 71000, user: String = "u") {
        val doc = docs.getValue(id)
        every { doc.exists() } returns true
        every { doc.getString("status") } returns "HELD"
        every { doc.getString("holdBy") } returns user
        every { doc.getString("venueId") } returns "v"
        every { doc.getString("bookingId") } returns request
        every { doc.getTimestamp("holdExpiresAt") } returns Timestamp(Date(until))
    }

    private suspend fun hold() = data.holdSlotsAtomic("v", "", "20301201", ids, "u", "req")

    @Test fun retryReusesRemainingDeadlineAndNeverRewrites() = runTest {
        ids.forEach { held(it, "req") }
        assertEquals(HoldResult.Success("req", now + 71000), hold())
        verify(exactly = 0) { tx.set(any(), any()) }
    }

    @Test fun partialReplayAndOtherPlayerConflictWriteNothing() = runTest {
        held(ids.first(), "req")
        assertTrue(hold() is HoldResult.Conflict)
        held(ids.first(), "other", user = "another")
        assertEquals(HoldResult.Conflict(listOf(ids.first())), hold())
        verify(exactly = 0) { tx.set(any(), any()) }
    }

    @Test fun expiredHoldCanBeReclaimedAndUsesServerClock() = runTest {
        ids.forEach { held(it, "old", now - 1, "other") }
        assertEquals(HoldResult.Success("req", now + 300000), hold())
        val writes = mutableListOf<Any>()
        verify(exactly = 2) { tx.set(any(), capture(writes)) }
        assertEquals(listOf("court_A", "court_A"), writes.map { (it as Map<*, *>)["courtId"] })
    }

    @Test fun delayedReleaseCannotDropNewerRequestFromSameUser() = runTest {
        held(ids.first(), "req")
        held(ids.last(), "newer")
        data.releaseHoldSlots("v", ids, "u", "req")
        verify(exactly = 1) { tx.update(refs.getValue(ids.first()), any<Map<String, Any?>>()) }
        verify(exactly = 0) { tx.update(refs.getValue(ids.last()), any<Map<String, Any?>>()) }
    }
}
