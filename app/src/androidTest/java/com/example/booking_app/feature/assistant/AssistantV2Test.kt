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
        org.junit.Assume.assumeTrue(isolatedFixtureContext().packageName == "com.example.booking_app.adminlocal")
        exercise(null)
    }

    @Test fun localProvider() = runBlocking {
        org.junit.Assume.assumeTrue(androidx.test.platform.app.InstrumentationRegistry.getArguments().containsKey("dubaiSession"))
        val ids = mutableSetOf<String>()
        for (index in 0..3) {
            // pollGate accepts only one usage check per player per second.
            if (index > 0) delay(1100)
            val api = AssistantLocalModule()
            exercise(api, index)
            check(ids.add(requireNotNull(api.last?.supportId)))
        }
    }

    private suspend fun exercise(remote: AssistantLocalModule?, index: Int = 0) {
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
        var offline = false
        val reader = object : AssistantReader {
            override suspend fun activeDistrictId(number: String) = if (number == "12") "q12" else null
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                if (offline) throw com.example.booking_app.core.network.AppError.Network
                return AssistantPresentation.create("${patch.districtId ?: "all"}-${options.limit}", sourceVersion = "020", complete = true)
            }
            override suspend fun myBookings(period: String?) = error("Unexpected read")
            override suspend fun validateAction(action: AssistantAction) = false
        }
        val vm = AssistantViewModel(remote ?: api, history, reader, AssistantGuideProvider { catalog }, session, mode, AssistantHistoryOperationCoordinator())
        try {
            withTimeout(10_000) {
                vm.uiState.first { it.guidesReady && it.usageKnown && !it.guest }
                if (remote != null) {
                    val text = listOf(
                        "Đến sân rồi thì đưa gì để họ biết mình đã đặt?",
                        "Nay đánh đâu cho vui, ưu tiên chỗ được khen nhiều?",
                        "Muốn xem vị trí các sân trên bản đồ thì làm thế nào?",
                        "Muốn đánh cầu ở Quận 12, chỗ nào được đánh giá tốt nhỉ?",
                    )[index]
                    withContext(Dispatchers.Main) { vm.send(text) }
                    val final = vm.uiState.first { it.messages.size >= 2 || it.retryText != null }
                    val reply = checkNotNull(remote.last) { "No provider reply for probe $index" }
                    assertEquals("GENERATED", reply.source)
                    assertNull(reply.missingField)
                    val answer = final.messages.last()
                    assertFalse(answer.fromUser)
                    if (index % 2 == 0) {
                        assertEquals(if (index == 0) "QR" else "MAP", reply.guideTopic)
                        assertTrue(!reply.answerText.isNullOrBlank() && answer.text == reply.answerText)
                    } else {
                        assertEquals("RATING", reply.patch.sort)
                        assertEquals(if (index == 1) "all-3" else "q12-3", answer.text)
                    }
                    println("probe=$index support=${reply.supportId} source=${reply.source}")
                    return@withTimeout
                }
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
                val generation = vm.uiState.value.sessionGeneration
                val query = "Tìm sân ở Quận 12"
                offline = true
                withContext(Dispatchers.Main) { vm.send(query) }
                val failed = vm.uiState.first { it.retryText == query }
                assertEquals(com.example.booking_app.R.string.assistant_network_v2, failed.notice)
                assertTrue(failed.retryEnabled)
                offline = false
                withContext(Dispatchers.Main) { vm.send(query) }
                val recovered = vm.uiState.first { it.phase == AssistantPhase.READY && it.messages.size >= failed.messages.size + 2 }
                assertEquals(generation, recovered.sessionGeneration)
                assertNull(recovered.notice)
                assertNull(recovered.retryText)
                assertEquals("q12-3", recovered.messages.last().text)
                assertEquals(0, calls)
            }
        } finally {
            vm.viewModelScope.cancel()
        }
    }
}
