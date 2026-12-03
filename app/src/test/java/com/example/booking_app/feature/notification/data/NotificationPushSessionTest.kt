package com.example.booking_app.feature.notification.data

import com.example.booking_app.core.session.AppRole
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.session.SessionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationPushSessionTest {
    private class Session : SessionManager {
        override val sessionState = MutableStateFlow<SessionState>(SessionState.Loading)
        override val isGuest = MutableStateFlow(false)
        override suspend fun refresh(forceTokenRefresh: Boolean) = Unit
        override suspend fun signOut() { sessionState.value = SessionState.SignedOut(null) }
        override fun currentUid() = (sessionState.value as? SessionState.SignedIn)?.uid
        override fun currentAppRole() = (sessionState.value as? SessionState.SignedIn)?.appRole
    }

    @Test fun waitsForSessionRestoredOnColdStart() = runTest {
        val session = Session()
        val receiver = async { session.awaitPushUid() }
        runCurrent()
        assertFalse(receiver.isCompleted)
        session.sessionState.value = SessionState.SignedIn("recipient", AppRole.PLAYER, true)
        assertEquals("recipient", receiver.await())
    }

    @Test fun signedOutAndUnresolvedSessionsCannotPost() = runTest {
        val session = Session()
        assertNull(session.awaitPushUid())
        assertEquals(3_000L, currentTime)
        session.signOut()
        assertNull(session.awaitPushUid())
        assertEquals(3_000L, currentTime)
    }
}
