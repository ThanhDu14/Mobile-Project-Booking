package com.example.booking_app.feature.assistant

import com.example.booking_app.core.testing.MainDispatcherRule
import com.example.booking_app.core.session.*
import com.example.booking_app.feature.assistant.domain.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantLifecycleTest {
    @get:Rule val main = MainDispatcherRule()

    @Test fun lateParserCannotCrossLogoutOrOwnerSwitch() = runTest {
        for (logout in listOf(true, false)) {
            val states = MutableStateFlow<SessionState>(SessionState.SignedIn("a", AppRole.PLAYER, true))
            val modes = MutableStateFlow(AppMode.PLAYER)
            val (vm, api, history) = AssistantViewModelGuideTest().setup(states = states, modes = modes)
            runCurrent()
            assertTrue(vm.send("Câu hỏi cần AI chưa có mẫu"))
            runCurrent()
            assertEquals(1, api.calls.size)
            if (logout) states.value = SessionState.SignedOut(null) else modes.value = AppMode.OWNER
            runCurrent()
            api.finish(0, "q99")
            runCurrent()
            assertTrue(vm.uiState.value.messages.none { it.text.contains("q99") })
            assertTrue(history.saved.none { it.text.contains("q99") })
        }
    }

    @Test fun sameConversationRejectsStaleParserFailureFlowAndWrite() = runTest {
        for (case in listOf("parser", "failure", "flow")) {
            val gate = AssistantHistoryOperationCoordinator()
            val stream = MutableStateFlow<AssistantPresentation?>(null)
            var reading = false
            val reader = object : AssistantReader by AssistantViewModelGuideTest.Reader() {
                override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                    reading = true
                    return requireNotNull(stream.first { it != null })
                }
            }
            val (vm, api, history) = AssistantViewModelGuideTest().setup(gate = gate, reader = reader)
            runCurrent()
            assertTrue(vm.send("Câu hỏi cần AI chưa có mẫu"))
            runCurrent()
            val old = requireNotNull(gate.current("a"))
            if (case == "flow") {
                api.finish(0, "q12")
                runCurrent()
                assertTrue(reading)
            }
            val before = vm.uiState.value
            val saved = history.saved.toList()
            val next = gate.newRequest("a")
            assertEquals(old.conversationId, next.conversationId)
            assertNotEquals(old.requestId, next.requestId)
            assertTrue(next.contextRevision > old.contextRevision)
            when (case) {
                "parser" -> api.finish(0, "q12")
                "failure" -> api.calls.single().second.completeExceptionally(AssistantFailure("DAILY_TURN_LIMIT"))
                else -> stream.value = AssistantPresentation.create("stale", sourceVersion = "020")
            }
            runCurrent()
            assertEquals(before, vm.uiState.value)
            assertEquals(saved, history.saved)
            assertNull(gate.ifCurrent(old) { error("stale write") })
        }
    }

    @Test fun restartRestoresOnlyMessagesWithoutDispatch() = runTest {
        val fixture = AssistantViewModelGuideTest()
        val (vm, _, history) = fixture.setup()
        runCurrent()
        assertTrue(vm.send("Câu hỏi cần AI chưa có mẫu"))
        runCurrent()
        assertTrue(history.saved.isNotEmpty())
        val (restored, api, _) = fixture.setup(history = history)
        runCurrent()
        assertEquals(history.saved, restored.uiState.value.messages)
        assertEquals(AssistantPhase.IDLE, restored.uiState.value.phase)
        assertTrue(api.calls.isEmpty())
        assertTrue(api.polls.isEmpty())
        vm.newConversation()
        runCurrent()
    }

    @Test fun stalledUsageLeavesFixedGuidesAvailable() = runTest {
        val (vm, api, _) = AssistantViewModelGuideTest().setup(usagePending = CompletableDeferred())
        runCurrent()
        advanceTimeBy(9001)
        runCurrent()
        assertTrue(vm.uiState.value.usageUnavailable)
        vm.guide("HELP")
        runCurrent()
        assertTrue(vm.uiState.value.messages.isNotEmpty())
        assertTrue(api.calls.isEmpty())
    }
}
