package com.example.booking_app.feature.assistant

import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.booking_app.R
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.network.AppError
import com.example.booking_app.core.session.*
import com.example.booking_app.feature.assistant.data.AssistantTransport
import com.example.booking_app.feature.assistant.data.JsonAssistantGuideCatalog
import com.example.booking_app.feature.assistant.data.SupabaseAssistantApi
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.assistant.ui.AssistantViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Exercise the Android transport decoder and the main-thread state machine without a real account. */
@RunWith(AndroidJUnit4::class)
class AssistantV22DeviceTest {
    private val question = "Tìm sân Q12 có chỗ giữ xe, dưới 100k"
    private val calls = mutableListOf<JsonObject>()
    private val searches = mutableListOf<AssistantPatch>()

    private fun scenario(expired: Boolean, prompt: String = question, test: suspend (AssistantViewModel) -> Unit) = runBlocking {
        val context = isolatedFixtureContext()
        assumeTrue(context.packageName == "com.example.booking_app.adminlocal")
        val catalog = context.assets.open("assistant/guides.vi.json").bufferedReader().use {
            JsonAssistantGuideCatalog(it.readText())
        }
        val session = AssistantFixtureSession("player-a")
        session.sessionState.value = SessionState.SignedIn("player-a", AppRole.PLAYER, true)
        val mode = object : AppModeController {
            override val mode = MutableStateFlow(AppMode.PLAYER)
            override fun modeFor(state: SessionState) = AppMode.PLAYER
            override suspend fun switchTo(target: AppMode) = error("Unexpected mode change")
        }
        val history = object : AssistantHistory {
            override suspend fun load(uid: String) = emptyList<AssistantMessage>()
            override suspend fun append(correlation: AssistantCorrelation, message: AssistantMessage) = true
            override suspend fun clear(uid: String) = Unit
        }
        val reader = object : AssistantReader {
            override suspend fun activeDistrictId(number: String) = if (number == "12") "q12" else null
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                searches += patch
                return AssistantPresentation.create("Kết quả thử", sourceVersion = "020", complete = true)
            }
            override suspend fun myBookings(period: String?) = error("Unexpected booking read")
            override suspend fun validateAction(action: AssistantAction) = false
        }
        val api = SupabaseAssistantApi(AssistantTransport { body ->
            if ("requestId" !in body) return@AssistantTransport """{"usage":{"serviceAvailable":true}}"""
            calls += body
            if (expired) throw AppError.NotSignedIn
            if (calls.size == 1) {
                """{"error":{"code":"MODEL_TIMEOUT","reason":"TIMEOUT","source":"FAILED"}}"""
            } else {
                val first = calls.first()
                buildJsonObject {
                    for (key in listOf("requestId", "conversationId", "contextRevision")) put(key, first.getValue(key))
                    put("status", "PARSED")
                    put("source", "REPLAY")
                    put("intent", "SEARCH")
                    putJsonObject("patch") {
                        put("districtId", "q12")
                        putJsonArray("amenityIds") { add("parking") }
                        put("priceMax", 100000)
                    }
                    putJsonObject("usage") { put("turnsUsed", 1); put("serviceAvailable", true) }
                }.toString()
            }
        })
        val vm = AssistantViewModel(api, history, reader, AssistantGuideProvider { catalog },
            session, mode, AssistantHistoryOperationCoordinator())
        try {
            withContext(Dispatchers.Main) {
                withTimeout(15_000L) {
                    vm.uiState.first { it.guidesReady && it.usageKnown && !it.guest }
                    assertTrue(vm.send(prompt))
                    vm.uiState.first { it.phase == AssistantPhase.FAILED || it.messages.size == 2 }
                    test(vm)
                }
            }
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test fun timeoutReplaysOneRequestAndKeepsBudgetUntilClarified() = scenario(expired = false) { vm ->
        assertTrue(vm.uiState.value.canCheckPending)
        assertNull(vm.uiState.value.retryText)
        assertEquals("ASSISTANT_PARSE", calls.single().getValue("action").jsonPrimitive.content)
        assertTrue(vm.send(question))
        val pendingUnit = vm.uiState.first { it.phase == AssistantPhase.READY && it.messages.size == 2 }
        assertEquals(listOf("Mỗi giờ", "Cả buổi"), pendingUnit.suggestions)
        assertFalse(pendingUnit.canCheckPending)
        assertEquals(1, pendingUnit.usage.turnsUsed)
        assertTrue(searches.isEmpty())
        assertTrue(vm.send("Theo giờ"))
        vm.uiState.first { it.messages.size == 4 }
        assertEquals(2, calls.size)
        assertEquals(buildJsonObject {
            put("action", "ASSISTANT_USAGE")
            put("requestId", calls.first().getValue("requestId"))
        }, calls.last())
        assertEquals(AssistantPatch(districtId = "q12", amenityIds = listOf("parking"),
            priceUnit = AssistantPriceUnit.HOUR, priceMax = 99999L), searches.single())
    }

    @Test fun expiredSessionOnlyOffersLogin() = scenario(expired = true) { vm ->
        val state = vm.uiState.value
        assertEquals(R.string.assistant_auth_v2, state.notice)
        assertNull(state.retryText)
        assertFalse(state.retryEnabled)
        assertFalse(state.canCheckPending)
        assertEquals(1, calls.size)
        assertTrue(searches.isEmpty())
    }

    @Test fun timeoutRanksOnlyTheRequestedDistrictWithoutRegeneration() =
        scenario(false, "Muốn đánh cầu ở Quận 12, chỗ nào được đánh giá tốt nhỉ?") { vm ->
            assertEquals(AssistantPatch(districtId = "q12", sort = "RATING"), searches.single())
            val state = vm.uiState.value
            assertTrue(state.messages.last().text.contains("Kết quả thử"))
            assertTrue(state.canCheckPending)
            assertNull(state.retryText)
            assertEquals(1, calls.size)
        }
}
