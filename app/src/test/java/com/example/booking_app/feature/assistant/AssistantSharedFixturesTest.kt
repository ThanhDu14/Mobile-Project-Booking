package com.example.booking_app.feature.assistant

import com.example.booking_app.feature.assistant.domain.*
import java.io.File
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AssistantSharedFixturesTest {
    @Test fun pairedQuestionsUseEquivalentLocalCriteria() {
        val cases = Json.parseToJsonElement(File("../scripts/testdata/assistant/v2-questions.json").readText()).jsonArray.map { it.jsonObject }
        assertEquals(150, cases.size)
        val groups = cases.filter { it["pair"] != null }.groupBy { it.getValue("pair").jsonPrimitive.int }
        assertEquals(10, groups.size)
        for ((id, group) in groups) {
            val answers = group.map { item ->
                val q = item.getValue("text").jsonPrimitive.content
                when {
                    AssistantSearchHints.nearest(q) -> "nearest"
                    AssistantSearchHints.randomPick(q) -> "random"
                    AssistantSearchHints.isGenericSuggestion(q) -> "count=" + AssistantSearchHints.options(q).limit
                    AssistantLocalCommands.action(q) != null -> AssistantLocalCommands.action(q).toString()
                    AssistantLocalSearch.parse(q) != null -> AssistantLocalSearch.parse(q).toString()
                    else -> requireNotNull(AssistantSearchHints.districtCandidate(q))
                }
            }
            assertEquals(2, answers.size)
            assertEquals("pair $id", answers.first(), answers.last())
        }
    }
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

    @Test fun `off-topic and abuse fixtures never match local search or guides`() {
        val cases = Json.parseToJsonElement(File("../scripts/testdata/assistant/v2-questions.json").readText()).jsonArray.map { it.jsonObject }
        val refused = cases.filter { it.getValue("route").jsonPrimitive.content == "REFUSE" }
        assertEquals(30, refused.size)
        for (item in refused) {
            val q = item.getValue("text").jsonPrimitive.content
            assertNull(q, AssistantLocalSearch.parse(q))
            assertNull(q, AssistantLocalCommands.action(q))
            assertFalse(q, AssistantSearchHints.isGenericSuggestion(q))
            assertFalse(q, AssistantSearchHints.nearest(q))
            assertFalse(q, AssistantSearchHints.randomPick(q))
        }
        val split = cases.filter { it.getValue("route").jsonPrimitive.content == "SPLIT" }
        assertEquals(10, split.size)
    }
}
