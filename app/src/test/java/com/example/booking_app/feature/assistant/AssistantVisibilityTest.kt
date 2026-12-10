package com.example.booking_app.feature.assistant

import com.example.booking_app.R
import com.example.booking_app.core.assistant.AssistantMode
import com.example.booking_app.core.assistant.AssistantVisibilityPolicy
import com.example.booking_app.core.session.AppMode
import com.example.booking_app.core.session.AppRole
import com.example.booking_app.core.session.SessionState
import org.junit.Assert.*
import org.junit.Test

class AssistantVisibilityTest {
    @Test fun `only allowed player destinations expose assistant`() {
        assertTrue(AssistantVisibilityPolicy.visible(AssistantMode.PLAYER, R.id.homeFragment))
        assertTrue(AssistantVisibilityPolicy.visible(AssistantMode.PLAYER, R.id.courtSearchFragment))
        assertFalse(AssistantVisibilityPolicy.visible(null, R.id.homeFragment))
        assertFalse(AssistantVisibilityPolicy.visible(AssistantMode.OWNER, R.id.homeFragment))
        for (id in listOf(R.id.loginFragment, R.id.bookingConfirmFragment, R.id.cancelBookingFragment, R.id.adminHomeFragment))
            assertFalse(AssistantVisibilityPolicy.visible(AssistantMode.PLAYER, id))
    }

    @Test fun `management requires matching graph and current authority`() {
        val pending = SessionState.SignedIn("owner", AppRole.OWNER, true)
        val owner = pending.copy(managementAuthorized = true)
        val admin = SessionState.SignedIn("admin", AppRole.ADMIN, true, managementAuthorized = true)
        assertNull(AssistantVisibilityPolicy.scope(pending, AppMode.OWNER, AssistantMode.OWNER))
        assertNull(AssistantVisibilityPolicy.scope(owner, AppMode.OWNER, AssistantMode.ADMIN))
        assertNull(AssistantVisibilityPolicy.scope(admin, AppMode.PLAYER, AssistantMode.PLAYER))
        assertEquals(AssistantMode.ADMIN, AssistantVisibilityPolicy.scope(admin, AppMode.PLAYER, AssistantMode.ADMIN)?.mode)
        assertEquals(AssistantMode.OWNER, AssistantVisibilityPolicy.scope(owner, AppMode.OWNER, AssistantMode.OWNER)?.mode)
        assertEquals(AssistantMode.PLAYER, AssistantVisibilityPolicy.scope(owner, AppMode.PLAYER, AssistantMode.PLAYER)?.mode)
        assertTrue(AssistantVisibilityPolicy.visible(AssistantMode.OWNER, R.id.ownerChatListFragment))
        assertTrue(AssistantVisibilityPolicy.visible(AssistantMode.ADMIN, R.id.adminReportQueueFragment))
        assertFalse(AssistantVisibilityPolicy.visible(AssistantMode.OWNER, R.id.ownerBookingCheckInFragment))
        assertFalse(AssistantVisibilityPolicy.visible(AssistantMode.ADMIN, R.id.adminApplicationDetailFragment))
    }
}
