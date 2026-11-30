package com.example.booking_app.core.session

import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionReadCacheTest {
    @Test
    fun concurrentLoadsAndReopeningUseOneRead_thenWriteAndRefreshReadAgain() = runTest {
        val session = mockk<SessionManager>()
        every { session.sessionState } returns MutableStateFlow(SessionState.SignedIn("owner", AppRole.OWNER, true))
        val cache = SessionReadCache<String, String>(session, backgroundScope, AppRole.OWNER) { testScheduler.currentTime }
        val firstRead = CompletableDeferred<Unit>()
        var count = 0
        var cloudName = "First"
        val fetch: suspend (String) -> String = {
            count++
            firstRead.await()
            cloudName
        }
        val initial = async { cache.get("venues", fetch = fetch) }
        val concurrent = async { cache.get("venues", fetch = fetch) }
        runCurrent()
        assertEquals(1, count)
        firstRead.complete(Unit)
        assertEquals("First", initial.await())
        assertEquals("First", concurrent.await())
        assertEquals("First", cache.get("venues", fetch = fetch))
        assertEquals(1, count)

        cloudName = "Saved change"
        cache.invalidate("venues")
        assertEquals("Saved change", cache.get("venues", fetch = fetch))
        assertEquals(2, count)
        assertEquals("Saved change", cache.get("venues", refresh = true, fetch = fetch))
        assertEquals(3, count)
    }

    @Test
    fun keysAndAccountsAreSeparateAndSigningOutClearsPriorValues() = runTest {
        val session = mockk<SessionManager>()
        val states = MutableStateFlow<SessionState>(SessionState.SignedIn("admin-a", AppRole.ADMIN, true))
        every { session.sessionState } returns states
        val cache = SessionReadCache<String, String>(session, backgroundScope, AppRole.ADMIN) { testScheduler.currentTime }
        val reads = mutableListOf<String>()
        suspend fun load(filter: String): String = cache.get(filter) { uid -> "$uid/$filter".also(reads::add) }
        assertEquals("admin-a/active", load("active"))
        assertEquals("admin-a/disabled", load("disabled"))
        assertEquals("admin-a/active", load("active"))
        states.value = SessionState.SignedOut(null)
        runCurrent()
        assertTrue(runCatching { load("active") }.isFailure)
        states.value = SessionState.SignedIn("admin-a", AppRole.ADMIN, true)
        assertEquals("admin-a/active", load("active"))
        states.value = SessionState.SignedIn("admin-b", AppRole.ADMIN, true)
        assertEquals("admin-b/active", load("active"))
        assertEquals(listOf("admin-a/active", "admin-a/disabled", "admin-a/active", "admin-b/active"), reads)
    }
}
