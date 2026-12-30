package com.example.booking_app.feature.assistant

import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.feature.assistant.data.AssistantHistoryDisk
import com.example.booking_app.feature.assistant.data.EncryptedAssistantHistoryRepository
import com.example.booking_app.feature.assistant.domain.*
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class AssistantHistoryTest {
    private class Disk : AssistantHistoryDisk {
        val values = mutableMapOf<String, String>()
        var failDelete = false
        var failCommit = false
        var entered: CompletableDeferred<Unit>? = null
        var release: CompletableDeferred<Unit>? = null
        override suspend fun read(uid: String) = values[uid]
        override suspend fun write(uid: String, text: String) {
            entered?.complete(Unit)
            release?.await()
            if (failCommit) throw java.io.IOException("fixture commit failed")
            values[uid] = text
        }
        override suspend fun delete(uid: String) { if (failDelete) error("disk failure"); values.remove(uid) }
    }
    @Test fun `history bounded across conversations redacted and inaccessible across accounts`() = runTest {
        var uid: String? = "a"
        val session = mockk<SessionManager>(); every { session.currentUid() } answers { uid }
        val gate = AssistantHistoryOperationCoordinator(); gate.activate("a")
        val disk = Disk(); val repo = EncryptedAssistantHistoryRepository(disk, gate, session)
        repeat(55) {
            if (it % 10 == 0) gate.newConversation("a")
            val current = gate.newRequest("a")
            repo.append(current, AssistantMessage(conversationId = current.conversationId, fromUser = true, text = "email fixture@example.test otp 123456"))
        }
        val saved = repo.load("a"); assertEquals(50, saved.size)
        assertFalse(saved.any { it.text.contains("fixture@example.test") || it.text.contains("123456") })
        uid = "b"; gate.activate("b"); assertTrue(repo.load("a").isEmpty())
        uid = "a"; gate.activate("a"); assertEquals(50, repo.load("a").size)
    }
    @Test fun `clear removes running append and rejects queued old revision`() = runTest {
        val session = mockk<SessionManager>(); every { session.currentUid() } returns "a"
        val gate = AssistantHistoryOperationCoordinator(); gate.activate("a")
        val disk = Disk(); disk.entered = CompletableDeferred(); disk.release = CompletableDeferred()
        val repo1 = EncryptedAssistantHistoryRepository(disk, gate, session)
        val repo2 = EncryptedAssistantHistoryRepository(disk, gate, session)
        val old = gate.newRequest("a")
        val writer = async { repo1.append(old, AssistantMessage(conversationId = old.conversationId, fromUser = false, text = "old")) }
        disk.entered!!.await()
        val clear = async { repo2.clear("a") }; testScheduler.runCurrent()
        val queued = async { repo2.append(old, AssistantMessage(conversationId = old.conversationId, fromUser = false, text = "queued")) }
        disk.release!!.complete(Unit); writer.await(); clear.await(); assertFalse(queued.await())
        assertNull(disk.values["a"]); assertTrue(repo1.load("a").isEmpty())
    }
    @Test fun `corrupt history is not treated as empty and failed clear requires retry`() = runTest {
        val session = mockk<SessionManager>(); every { session.currentUid() } returns "a"
        val gate = AssistantHistoryOperationCoordinator(); gate.activate("a")
        val disk = Disk(); val repo = EncryptedAssistantHistoryRepository(disk, gate, session)
        disk.values["a"] = "corrupt"
        assertTrue(runCatching { repo.load("a") }.isFailure)
        disk.failDelete = true; assertTrue(runCatching { repo.clear("a") }.isFailure)
        assertTrue(runCatching { gate.newRequest("a") }.isFailure)
        disk.failDelete = false; repo.clear("a"); assertTrue(repo.load("a").isEmpty())
    }
    @Test fun failedAppendPreservesCommittedHistoryAndRejectsFutureSchemas() = runTest {
        val session = mockk<SessionManager>()
        every { session.currentUid() } returns "a"
        val gate = AssistantHistoryOperationCoordinator()
        gate.activate("a")
        val disk = Disk()
        val repo = EncryptedAssistantHistoryRepository(disk, gate, session)
        suspend fun add(text: String): Boolean {
            val turn = gate.newRequest("a")
            return repo.append(turn, AssistantMessage(conversationId = turn.conversationId, fromUser = true, text = text))
        }
        assertTrue(add("saved"))
        val committed = disk.values.getValue("a")
        disk.failCommit = true
        assertTrue(runCatching { add("incomplete") }.exceptionOrNull() is java.io.IOException)
        assertEquals(committed, disk.values["a"])
        assertEquals(listOf("saved"), repo.load("a").map { it.text })
        disk.failCommit = false
        assertTrue(add("retry"))
        assertEquals(listOf("saved", "retry"), repo.load("a").map { it.text })
        disk.values["a"] = committed.replace("\"schemaVersion\":1", "\"schemaVersion\":99")
        assertTrue(runCatching { repo.load("a") }.exceptionOrNull() is java.io.IOException)
        repo.clear("a")
        assertTrue(repo.load("a").isEmpty())
    }

    @Test fun `nested and cross-account gate entry fails promptly instead of deadlocking`() = runTest {
        val gate = AssistantHistoryOperationCoordinator(); gate.activate("a"); val current = gate.newRequest("a")
        assertTrue(gate.ifCurrent(current) { runCatching { gate.newRequest("a") }.isFailure } == true)
        assertTrue(gate.ifCurrent(current) { runCatching { gate.activate("b") }.isFailure } == true)
        assertTrue(gate.isCurrent(current))
    }
}
