package com.example.booking_app.feature.assistant

import com.example.booking_app.feature.assistant.domain.AssistantHistoryOperationCoordinator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class AssistantHistoryOperationCoordinatorTest {
    @Test fun `clear waits for running write and queued old writer cannot restore history`() = runTest {
        val gate = AssistantHistoryOperationCoordinator()
        gate.activate("a")
        val old = gate.newRequest("a")
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var file: String? = null
        val writer = async { gate.ifCurrent(old) { entered.complete(Unit); release.await(); file = "old"; true } }
        entered.await()
        val clear = async { gate.clear("a") { file = null } }
        testScheduler.runCurrent()
        val queued = async { gate.ifCurrent(old) { file = "resurrected"; true } }
        release.complete(Unit)
        writer.await(); clear.await(); queued.await()
        assertNull(file)
        assertFalse(gate.isCurrent(old))
        val fresh = gate.newRequest("a")
        assertTrue(gate.ifCurrent(fresh) { file = "new"; true } == true)
        assertEquals("new", file)
    }
    @Test fun `failed clear blocks writes until explicit successful retry`() = runTest {
        val gate = AssistantHistoryOperationCoordinator(); gate.activate("a")
        val old = gate.newRequest("a")
        runCatching { gate.clear("a") { error("disk failed") } }
        assertNull(gate.ifCurrent(old) { true })
        assertTrue(runCatching { gate.newRequest("a") }.isFailure)
        gate.clear("a") { }
        assertTrue(gate.isCurrent(gate.newRequest("a")))
    }
    @Test fun `revision and account changes reject late effects`() = runTest {
        val gate = AssistantHistoryOperationCoordinator(); gate.activate("a")
        val a = gate.newRequest("a"); val b = gate.newRequest("a")
        assertFalse(gate.isCurrent(a)); assertTrue(gate.isCurrent(b))
        gate.activate("b")
        assertNull(gate.ifCurrent(b) { error("must not run") })
        gate.activate(null)
        assertTrue(runCatching { gate.newRequest("b") }.isFailure)
    }
}
