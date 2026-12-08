package com.example.booking_app.feature.assistant

import com.example.booking_app.feature.assistant.domain.*
import java.io.File
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AssistantSearchHintsTest {
    @Test fun `common recommendations return the requested count without swallowing constraints or unrelated requests`() {
        val cases = Json.parseToJsonElement(File("../scripts/testdata/assistant/common-questions.json").readText()).jsonObject.getValue("cases").jsonArray
        cases.forEach { element ->
            val c = element.jsonObject; val text = c.getValue("text").jsonPrimitive.content
            assertEquals(text, c.getValue("localSuggestion").jsonPrimitive.boolean, AssistantSearchHints.isGenericSuggestion(text))
            assertEquals(text, c.getValue("limit").jsonPrimitive.int, AssistantSearchHints.options(text).limit)
        }
    }
    @Test fun `another venue excludes only the supplied previous ids and single court label is not a result count`() {
        val next = AssistantSearchHints.options("Có sân khác không?", setOf("v1", "v2"))
        assertEquals(setOf("v1", "v2"), next.excludeVenueIds)
        assertTrue(AssistantSearchHints.options("Tìm sân ở Quận 12", setOf("v1")).excludeVenueIds.isEmpty())
        assertEquals(3, AssistantSearchHints.options("Đặt sân 1 ở Cơ sở A").limit)
    }
}
