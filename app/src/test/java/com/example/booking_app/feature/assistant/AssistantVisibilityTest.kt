package com.example.booking_app.feature.assistant

import com.example.booking_app.R
import com.example.booking_app.core.assistant.AssistantVisibilityPolicy
import com.example.booking_app.core.session.AppMode
import org.junit.Assert.*
import org.junit.Test

class AssistantVisibilityTest {
    @Test fun `only allowed player destinations expose assistant`() {
        assertTrue(AssistantVisibilityPolicy.visible(true, AppMode.PLAYER, R.id.homeFragment))
        assertTrue(AssistantVisibilityPolicy.visible(true, AppMode.PLAYER, R.id.courtSearchFragment))
        assertFalse(AssistantVisibilityPolicy.visible(false, AppMode.PLAYER, R.id.homeFragment))
        assertFalse(AssistantVisibilityPolicy.visible(true, AppMode.OWNER, R.id.homeFragment))
        for (id in listOf(R.id.loginFragment, R.id.bookingConfirmFragment, R.id.cancelBookingFragment, R.id.adminHomeFragment))
            assertFalse(AssistantVisibilityPolicy.visible(true, AppMode.PLAYER, id))
    }
}
