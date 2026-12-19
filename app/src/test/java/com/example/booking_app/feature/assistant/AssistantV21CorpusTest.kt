package com.example.booking_app.feature.assistant

import com.example.booking_app.core.testing.MainDispatcherRule
import com.example.booking_app.feature.assistant.data.JsonAssistantGuideCatalog
import com.example.booking_app.feature.assistant.domain.*
import java.io.File
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantV21CorpusTest {
    @get:Rule val main = MainDispatcherRule()

    @Test fun exerciseAdditionalPlayerTurns() = runTest {
        val rows = Json.parseToJsonElement(File("../scripts/testdata/assistant/v21-questions.json").readText()).jsonArray
        val catalog = JsonAssistantGuideCatalog(File("src/main/assets/assistant/guides.vi.json").readText())
        val guides = GuideAssistantUseCase(catalog)
        val reader = AssistantViewModelGuideTest.Reader()
        val prior = AssistantPatch(districtId = "q12", date = "2026-12-22", startTime = "1800", endTime = "2000",
            priceUnit = AssistantPriceUnit.HOUR, priceMax = 99999L, amenityIds = listOf("parking"), sort = "PRICE_ASC")
        val (offline, api) = AssistantViewModelGuideTest().setup(aiEnabled = false, catalog = catalog)
        val (guest, guestApi, history) = AssistantViewModelGuideTest().setup(guest = true)
        runCurrent()
        assertEquals(150, rows.size)
        assertEquals(150, rows.distinctBy { it.jsonObject["text"] }.size)
        val failures = mutableListOf<String>()
        for (row in rows) {
            fun value(key: String) = row.jsonObject.getValue(key).jsonPrimitive.content
            val q = value("text")
            val expected = value("expected")
            val ok = when (value("group")) {
                "follow", "edit" -> {
                    val unit = expected in listOf("HOUR", "TOTAL")
                    val base = if (unit) prior.copy(priceUnit = AssistantPriceUnit.UNKNOWN) else prior.copy(sort = "RATING")
                    val ctx = AssistantContext.of(AssistantIntent.SEARCH, if (unit) "priceUnit" else null, base)
                    val target = when (expected) {
                        "price" -> base.copy(priceMax = null, priceUnit = null)
                        "time" -> base.copy(date = null, startTime = null, endTime = null)
                        "area" -> base.copy(districtId = null)
                        "amenity" -> base.copy(amenityIds = null)
                        "rating" -> prior.copy(sort = "RATING")
                        "HOUR", "TOTAL" -> base.copy(priceUnit = AssistantPriceUnit.valueOf(expected))
                        "PRICE_ASC" -> base.copy(sort = expected)
                        else -> base.copy(districtId = expected)
                    }
                    AssistantFollowUp.filters(q, ctx, base, reader)?.patch == target
                }
                "ordinal" -> AssistantSearchHints.ordinalCardIndex(q, 3) == expected.toInt()
                "time" -> {
                    val p = AssistantWindowQuery.continuation(q, AssistantPatch())
                    p != null && if (expected == "ask") p.startTime == null && p.endTime == null
                        else "${p.startTime}-${p.endTime}" == expected
                }
                "history" -> AssistantFollowUp.bookingPeriod(q) == expected
                "budget" -> {
                    val p = AssistantFollowUp.filters(q, AssistantContext(), AssistantPatch(), reader)?.patch
                    "${p?.priceUnit} ${p?.priceMax}" == expected
                }
                "guide" -> guides.forText(q)?.sourceVersion == guides.topic(expected)?.sourceVersion && guides.topic(expected) != null
                "other" -> AssistantSearchHints.isOtherSuggestion(q) &&
                    AssistantSearchHints.options(q, setOf("a", "b")).excludeVenueIds == setOf("a", "b")
                "outage" -> {
                    offline.send(q)
                    runCurrent()
                    val reply = offline.uiState.value.messages.last()
                    api.calls.isEmpty() && !reply.fromUser && reply.actions.isNotEmpty() && reply.cards.isEmpty()
                }
                "guest" -> {
                    guest.send(q)
                    runCurrent()
                    guestApi.calls.isEmpty() && guest.uiState.value.messages.isEmpty() && history.saved.isEmpty()
                }
                else -> error("Unknown group")
            }
            if (!ok) failures += q
        }
        assertTrue(failures.toString(), failures.isEmpty())
    }
}
