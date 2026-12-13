package com.example.booking_app.feature.assistant

import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.session.*
import com.example.booking_app.feature.assistant.data.JsonAssistantGuideCatalog
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.assistant.ui.AssistantViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Real Android main dispatcher and guide assets, no production API or user history. */
@RunWith(AndroidJUnit4::class)
class AssistantV2Test {
    @Test fun directQuestionsSurviveAnOutage() = runBlocking {
        val context = isolatedFixtureContext()
        check(context.packageName == "com.example.booking_app.adminlocal")
        val catalog = JsonAssistantGuideCatalog(context.assets.open("assistant/guides.vi.json").bufferedReader().use { it.readText() })
        val session = AssistantFixtureSession("player-a")
        session.sessionState.value = SessionState.SignedIn("player-a", AppRole.PLAYER, true)
        val mode = object : AppModeController {
            override val mode = MutableStateFlow(AppMode.PLAYER)
            override fun modeFor(state: SessionState) = AppMode.PLAYER
            override suspend fun switchTo(target: AppMode) = error("No mode changes")
        }
        var calls = 0
        val api = object : AssistantApi {
            override suspend fun parse(request: AssistantRequest): AssistantReply {
                calls++
                error("Unexpected model call")
            }
            override suspend fun usage(requestId: String?) = AssistantUsage(serviceAvailable = false)
        }
        val history = object : AssistantHistory {
            override suspend fun load(uid: String) = emptyList<AssistantMessage>()
            override suspend fun append(correlation: AssistantCorrelation, message: AssistantMessage) = true
            override suspend fun clear(uid: String) = Unit
        }
        val reader = object : AssistantReader {
            override suspend fun activeDistrictId(number: String) = if (number == "12") "q12" else null
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions) =
                AssistantPresentation.create("${patch.districtId ?: "all"}-${options.limit}", sourceVersion = "020", complete = true)
            override suspend fun myBookings(period: String?) = error("Unexpected read")
            override suspend fun validateAction(action: AssistantAction) = false
        }
        val vm = AssistantViewModel(api, history, reader, AssistantGuideProvider { catalog }, session, mode, AssistantHistoryOperationCoordinator())
        try {
            withTimeout(10_000) {
                vm.uiState.first { it.guidesReady && it.usageKnown && !it.guest }
                for ((text, expected) in listOf(
                    "Đề xuất 1 sân cho tôi đánh" to "all-1",
                    "Đề xuất 1 sân cho tôi đánh đi" to "all-1",
                    "Tìm sân ở Quận 12" to "q12-3",
                )) {
                    val size = vm.uiState.value.messages.size
                    withContext(Dispatchers.Main) { vm.send(text) }
                    val answer = vm.uiState.first { it.messages.size >= size + 2 }.messages.last()
                    assertEquals(expected, answer.text)
                }
                assertEquals(0, calls)
            }
        } finally {
            vm.viewModelScope.cancel()
        }
    }
}
