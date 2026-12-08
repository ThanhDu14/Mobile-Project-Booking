package com.example.booking_app.feature.assistant

import java.io.File
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AssistantSharedFixturesTest {
    @Test fun `Kotlin and Deno share bounded 44 case contract without transcript or enabled model`() {
        val root = Json.parseToJsonElement(File("../scripts/testdata/assistant/cases.json").readText()).jsonObject
        val cases = root.getValue("cases").jsonArray.map { it.jsonObject }
        assertEquals(44, cases.size)
        assertEquals(44, cases.map { it.getValue("id").jsonPrimitive.content }.distinct().size)
        cases.forEach { case ->
            assertNotNull(case["expectedIntents"] as? JsonArray)
            assertNotNull(case["expectedScopes"] as? JsonArray)
            val count = case.getValue("countMax").jsonPrimitive.int
            val generation = case.getValue("generationMax").jsonPrimitive.int
            assertTrue(count in 0..1 && generation in 0..count)
        }
        assertEquals(JsonArray(emptyList()), cases.single { it.getValue("id").jsonPrimitive.content == "39" }["recentTaskMessages"])
        assertFalse(root.getValue("runtimeConfig").jsonObject.getValue("enabled").jsonPrimitive.boolean)
        assertEquals(2, root.getValue("users").jsonArray.size)
        assertTrue(root.getValue("bookings").jsonArray.any { it.jsonObject.getValue("kind").jsonPrimitive.content == "RECURRING" })
    }
}
