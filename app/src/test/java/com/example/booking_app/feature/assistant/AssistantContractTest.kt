package com.example.booking_app.feature.assistant

import com.example.booking_app.feature.assistant.domain.AssistantCorrelation
import com.example.booking_app.feature.assistant.domain.AssistantInput
import org.junit.Assert.*
import org.junit.Test

class AssistantContractTest {
    @Test fun `new request revision cannot accept old result`() {
        val old = AssistantCorrelation("a", "conversation", 1, 1, "request-a")
        assertFalse(old.matches(old.copy(contextRevision = 2, requestId = "request-b")))
        assertFalse(old.matches(old.copy(uid = "b")))
        assertFalse(old.matches(old.copy(epoch = 2)))
        assertTrue(old.matches(old.copy()))
    }
    @Test fun `patch changes one condition and preserves the rest`() {
        val before = com.example.booking_app.feature.assistant.domain.AssistantPatch(districtId = "q10", date = "2026-12-10", priceMax = 149000)
        val after = before.merge(com.example.booking_app.feature.assistant.domain.AssistantPatch(districtId = "q3"))
        assertEquals("q3", after.districtId)
        assertEquals("2026-12-10", after.date)
        assertEquals(149000L, after.priceMax)
    }
    @Test fun `input limit counts unicode code points and rejects blank`() {
        assertFalse(AssistantInput.valid("   "))
        assertTrue(AssistantInput.valid("🏸".repeat(1000)))
        assertFalse(AssistantInput.valid("🏸".repeat(1001)))
    }
}
