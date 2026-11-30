package com.example.booking_app.feature.admin.ui

import com.example.booking_app.core.session.AppRole
import com.example.booking_app.core.session.FakeSessionManager
import com.example.booking_app.core.session.SessionState
import com.example.booking_app.core.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminSessionViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    @Test
    fun `đăng xuất gọi SessionManager một lần dù bấm lặp`() = runTest(mainRule.dispatcher) {
        val session = FakeSessionManager(SessionState.SignedIn(uid = "admin1", appRole = AppRole.ADMIN, emailVerified = true))
        val vm = AdminSessionViewModel(session)

        vm.signOut()
        vm.signOut()
        assertTrue(vm.isSigningOut.value)
        advanceUntilIdle()

        assertEquals(1, session.signOutCalls)
        assertTrue(session.sessionState.value is SessionState.SignedOut)
        assertFalse(vm.isSigningOut.value)
    }
}
