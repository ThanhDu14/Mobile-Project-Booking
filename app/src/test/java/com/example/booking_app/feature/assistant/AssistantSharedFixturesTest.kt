package com.example.booking_app.feature.assistant

import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.feature.assistant.domain.*
import java.io.File
import kotlinx.coroutines.test.runTest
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

    @Test fun `all 33 DIRECT and local CLARIFY v2 questions match expected criteria`() = runTest {
        val cases = Json.parseToJsonElement(File("../scripts/testdata/assistant/v2-questions.json").readText()).jsonArray.map { it.jsonObject }
        val reader = object : AssistantReader {
            override suspend fun activeDistrictId(number: String) = "q$number"
            override suspend fun namedDistrictId(name: String) = when {
                name.contains("10") -> "q10"
                name.contains("12") -> "q12"
                name.contains("tan binh") -> "tb"
                else -> null
            }
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions) =
                AssistantPresentation.create("ok", sourceVersion = "020")
            override suspend fun myBookings(period: String?) = AssistantPresentation.create("ok", sourceVersion = "060")
            override suspend fun validateAction(action: AssistantAction) = true
        }
        val directs = cases.filter { it.getValue("route").jsonPrimitive.content == "DIRECT" }
        assertEquals(33, directs.size)
        for (item in directs) {
            val id = item.getValue("id").jsonPrimitive.content
            val q = item.getValue("text").jsonPrimitive.content
            val expected = item.getValue("expected").jsonPrimitive.content
            val prevObj = item["previous"]?.jsonObject
            val previous = if (prevObj != null) {
                AssistantPatch(
                    districtId = prevObj["districtId"]?.jsonPrimitive?.content,
                    priceMax = prevObj["priceMax"]?.jsonPrimitive?.long,
                    priceUnit = AssistantPriceUnit.HOUR,
                )
            } else AssistantPatch()
            val ctx = if (prevObj != null) AssistantContext(intent = AssistantIntent.SEARCH, districtId = previous.districtId, priceMax = previous.priceMax, priceUnit = AssistantPriceUnit.HOUR) else AssistantContext()
            when {
                expected == "nearest" -> assertTrue(id, AssistantSearchHints.nearest(q))
                expected == "random" -> assertTrue(id, AssistantSearchHints.randomPick(q))
                expected == "one" -> assertTrue(id, AssistantSearchHints.isGenericSuggestion(q) && AssistantSearchHints.options(q).limit == 1)
                expected == "all" -> assertEquals(id, AssistantActionKind.OPEN_MY_BOOKINGS, AssistantLocalCommands.action(q))
                expected in setOf("week", "tomorrow", "upcoming") -> {
                    val period = AssistantFollowUp.bookingPeriod(q)
                    assertEquals(id, when (expected) {
                        "week" -> "THIS_WEEK"
                        "tomorrow" -> "TOMORROW"
                        else -> "UPCOMING"
                    }, period)
                }
                id.startsWith("availability") -> {
                    val win = requireNotNull(AssistantWindowQuery.parse(q)) { id }
                    assertEquals(id, "2026-12-20", win.date)
                    assertEquals(id, "0600", win.startTime)
                    assertEquals(id, "0700", win.endTime)
                }
                else -> {
                    val filter = AssistantFollowUp.filters(q, ctx, previous, reader)
                    if (expected == "empty") {
                        assertTrue(id, filter?.invalidPrice == true || AssistantLocalSearch.parse(q)?.emptyRange == true)
                    } else if (filter != null) {
                        val tokens = expected.split(" ")
                        for (t in tokens) {
                            when {
                                t in setOf("q10", "q12", "tb") -> assertEquals(id, t, filter.patch.districtId)
                                t.startsWith("max") -> assertEquals(id, t.removePrefix("max").toLong(), filter.patch.priceMax)
                                t.startsWith("min") -> assertEquals(id, t.removePrefix("min").toLong(), filter.patch.priceMin)
                            }
                        }
                    } else {
                        val area = AssistantSearchHints.districtCandidate(q)?.let { reader.namedDistrictId(it) }
                        assertEquals(id, expected, area)
                    }
                }
            }
        }
        val clarifies = cases.filter { it.getValue("route").jsonPrimitive.content == "CLARIFY" }
        assertEquals(9, clarifies.size)
        for (item in clarifies.filter { it.getValue("expected").jsonPrimitive.content == "unit" }) {
            assertTrue(item.getValue("id").jsonPrimitive.content, AssistantLocalSearch.parse(item.getValue("text").jsonPrimitive.content)?.askUnit == true)
        }
        for (id in listOf("availability8", "availability9", "availability11")) {
            val q = clarifies.single { it.getValue("id").jsonPrimitive.content == id }.getValue("text").jsonPrimitive.content
            assertNotNull(id, AssistantWindowQuery.clarification(q))
        }
    }
}
