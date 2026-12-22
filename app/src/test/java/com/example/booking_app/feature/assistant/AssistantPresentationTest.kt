package com.example.booking_app.feature.assistant

import com.example.booking_app.feature.assistant.domain.*
import org.junit.Assert.*
import org.junit.Test

class AssistantPresentationTest {
    @Test fun `output bounds unicode and never silently reports partial data as complete`() {
        val result = AssistantPresentation.create("😀".repeat(601), (1..8).map { AssistantCard("Sân $it", "Dữ liệu") }, complete = false, checkedAtMillis = 1, sourceVersion = "020")
        assertEquals(600, result.text.codePointCount(0, result.text.length))
        assertEquals(5, result.cards.size)
        assertFalse(result.complete)
        assertTrue(result.actions.size <= 3)
    }
    @Test fun `money uses long vnd and vietnam dates`() {
        assertTrue(AssistantDisplay.money(3_000_000_000L).contains("3.000.000.000"))
        assertEquals("06/12/2026 00:00", AssistantDisplay.time(1796490000000L))
    }
    @Test fun `internal RAG source label never stays in visible assistant prose`() {
        val presentation = AssistantPresentation.create(
            "Vào Lịch đặt để mở mã check-in.",
            sourceVersion = "DuBai RAG · feature 060",
        )
        assertFalse(presentation.text.contains("DuBai RAG"))
        assertFalse(presentation.text.contains("Nguồn:"))
    }
}
