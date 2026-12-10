package com.example.booking_app.feature.assistant

import com.example.booking_app.core.testing.MainDispatcherRule
import com.example.booking_app.core.session.*
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.core.assistant.AssistantMode
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.assistant.ui.AssistantOperationsPresentation
import com.example.booking_app.feature.assistant.ui.AssistantViewModel
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AssistantViewModelGuideTest {
    @get:Rule val main = MainDispatcherRule()
    private class Api(private val enabled: Boolean = true, private val usagePending: CompletableDeferred<AssistantUsage>? = null) : AssistantApi {
        val calls = mutableListOf<Pair<AssistantRequest, CompletableDeferred<AssistantReply>>>()
        val lookups = mutableListOf<Pair<AssistantOperationsRequest, CompletableDeferred<AssistantOperationsReply>>>()
        val authorizations = mutableListOf<AssistantAction>()
        var authorizationResponse: CompletableDeferred<Boolean>? = null
        var authorizationError: AssistantFailure? = null
        var usageCalls = 0
        override suspend fun parse(request: AssistantRequest): AssistantReply = CompletableDeferred<AssistantReply>().also { calls += request to it }.await()
        override suspend fun usage(requestId: String?): AssistantUsage { usageCalls++; return usagePending?.await() ?: AssistantUsage(serviceAvailable = enabled) }
        override suspend fun lookup(request: AssistantOperationsRequest): AssistantOperationsReply = withContext(NonCancellable) {
            CompletableDeferred<AssistantOperationsReply>().also { lookups += request to it }.await()
        }
        override suspend fun authorize(action: AssistantAction): Boolean {
            authorizations += action
            authorizationError?.let { throw it }
            return authorizationResponse?.await() ?: true
        }
        fun finish(index: Int, district: String) {
            val (r, d) = calls[index]
            d.complete(AssistantReply(requestId = r.requestId, conversationId = r.conversationId, contextRevision = r.contextRevision, status = "PARSED", intent = AssistantIntent.SEARCH, patch = AssistantPatch(districtId = district)))
        }
    }
    private class History : AssistantHistory {
        val saved = mutableListOf<AssistantMessage>(); var failClear = false; var clearCalls = 0
        override suspend fun load(uid: String, mode: AssistantMode) = saved.toList()
        override suspend fun append(correlation: AssistantCorrelation, message: AssistantMessage): Boolean { saved += message; return true }
        override suspend fun clear(uid: String, mode: AssistantMode) { clearCalls++; if (failClear) error("IO"); saved.clear() }
    }
    private class Reader : AssistantReader {
        override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions) = AssistantPresentation.create(patch.districtId ?: "search",
            cards = if (patch.sort == "RATING") listOf(AssistantCard("Cơ sở mẫu", "Quận 12", AssistantAction(com.example.booking_app.core.assistant.AssistantActionKind.OPEN_VENUE,
                venueId = if ("v1" in options.excludeVenueIds) "v2" else "v1"))) else emptyList(), sourceVersion = "020", complete = true)
        override suspend fun myBookings(period: String?) = AssistantPresentation.create("own bookings", sourceVersion = "060", complete = true)
        override suspend fun validateAction(action: AssistantAction) = true
    }
    private fun setup(guest: Boolean = false,
        states: MutableStateFlow<SessionState> = MutableStateFlow(if (guest) SessionState.SignedOut(null) else SessionState.SignedIn("a", AppRole.PLAYER, true)),
        gate: AssistantHistoryOperationCoordinator = AssistantHistoryOperationCoordinator(),
        aiEnabled: Boolean = true,
        usagePending: CompletableDeferred<AssistantUsage>? = null,
        modes: MutableStateFlow<AppMode> = MutableStateFlow(AppMode.PLAYER),
        graph: AssistantMode = AssistantMode.PLAYER,
    ): Triple<AssistantViewModel, Api, History> {
        val session = mockk<SessionManager>(); every { session.sessionState } returns states
        every { session.currentUid() } answers { (states.value as? SessionState.SignedIn)?.uid }
        val mode = mockk<AppModeController>(); every { mode.mode } returns modes
        val guides = object : AssistantGuideCatalog {
            override val version = "test"
            override fun get(topic: String) = if (topic == "HELP") AssistantGuide(topic, "Hướng dẫn", listOf("xin chào"), emptyList(), listOf("023")) else null
            override fun match(text: String) = if (text == "xin chào") get("HELP") else null
        }
        val provider = AssistantGuideProvider { guides }
        val api = Api(aiEnabled, usagePending); val history = History()
        val presentation = mockk<AssistantOperationsPresentation>()
        coEvery { presentation.answer(any(), any()) } returns AssistantPresentation.create("Management result", sourceVersion = "test")
        every { presentation.guide(any(), any(), any()) } returns AssistantPresentation.create("Fixed management guide", sourceVersion = "test")
        every { presentation.error(any(), any()) } answers { secondArg<String?>() ?: "error" }
        val vm = AssistantViewModel(api, history, Reader(), provider, session, mode, gate, presentation)
        vm.setGraph(graph)
        return Triple(vm, api, history)
    }
    @Test fun `DuBai fixed guide and local navigation work without model calls when service is off`() = runTest {
        val (vm, api, _) = setup(aiEnabled = false); runCurrent()
        vm.send("xin chào"); runCurrent()
        assertEquals("Hướng dẫn", vm.uiState.value.messages.last().text)
        vm.send("tìm sân"); runCurrent()
        assertEquals("search", vm.uiState.value.messages.last().text)
        vm.send("câu hỏi chưa được nhận diện"); runCurrent()
        assertEquals(AssistantPhase.READY, vm.uiState.value.phase)
        assertTrue(api.calls.isEmpty())
    }
    @Test fun `common recommendation works with AI off and never falls back to generic help`() = runTest {
        val (vm, api, _) = setup(aiEnabled = false); runCurrent()
        vm.send("Đề xuất 1 sân cho tôi đánh"); runCurrent()
        assertEquals("search", vm.uiState.value.messages.last().text)
        assertTrue(api.calls.isEmpty())
    }
    @Test fun `recommendation retains a search context for the next district question`() = runTest {
        val (vm, api, _) = setup(); runCurrent()
        vm.send("Gợi ý giúp mình một sân cầu lông"); runCurrent()
        assertTrue(api.calls.isEmpty())
        vm.send("Ở Quận 12 nhé"); runCurrent()
        assertEquals(AssistantIntent.SEARCH, api.calls.single().first.context.intent)
        assertEquals("RATING", api.calls.single().first.context.sort)
        api.finish(0, "q12"); runCurrent()
    }
    @Test fun `usage arriving after a local suggestion still updates quota without duplicate usage requests`() = runTest {
        val usage = CompletableDeferred<AssistantUsage>()
        val (vm, api, _) = setup(usagePending = usage); runCurrent()
        vm.refreshUsage(); runCurrent()
        vm.send("Đề xuất 1 sân cho tôi đánh"); runCurrent()
        usage.complete(AssistantUsage(serviceAvailable = true, turnsUsed = 5)); runCurrent()
        assertEquals(1, api.usageCalls)
        assertTrue(vm.uiState.value.usageKnown)
        assertEquals(15, vm.uiState.value.usage.remaining)
    }
    @Test fun `another suggestion excludes earlier venue cards in the same conversation without model calls`() = runTest {
        val (vm, api, _) = setup(); runCurrent()
        vm.send("Đề xuất 1 sân cho tôi đánh"); runCurrent()
        assertEquals("v1", vm.uiState.value.messages.last().cards.single().action?.venueId)
        vm.send("Có chỗ khác không?"); runCurrent()
        assertEquals("v2", vm.uiState.value.messages.last().cards.single().action?.venueId)
        assertTrue(api.calls.isEmpty())
    }
    @Test fun `unknown usage during startup cannot silently replace a question with offline FAQ`() = runTest {
        val usage = CompletableDeferred<AssistantUsage>()
        val (vm, api, _) = setup(usagePending = usage); runCurrent()
        vm.send("Không biết lấy mã check-in ở đâu"); runCurrent()
        assertEquals(1, api.calls.size)
        usage.complete(AssistantUsage(serviceAvailable = true)); runCurrent()
        api.finish(0, "q1"); runCurrent()
    }
    @Test fun `natural app question displays grounded answer without internal source labels`() = runTest {
        val (vm, api, _) = setup(); runCurrent()
        vm.send("Không biết lấy mã check-in khi tới sân ở đâu"); runCurrent()
        val (request, deferred) = api.calls.single()
        deferred.complete(AssistantReply(requestId = request.requestId, conversationId = request.conversationId,
            contextRevision = request.contextRevision, status = "GROUNDED", intent = AssistantIntent.GUIDE,
            guideTopic = "HELP", answerText = "Mở Lịch đặt để xem mã check-in.", evidenceIds = listOf("guide:HELP")))
        runCurrent()
        val message = vm.uiState.value.messages.last()
        assertTrue(message.text.startsWith("Mở Lịch đặt để xem mã check-in."))
        assertFalse(message.text.contains("Nguồn:"))
        assertFalse(message.text.contains("feature"))
        assertFalse(message.text.contains("RAG"))
        assertEquals(AssistantPhase.READY, vm.uiState.value.phase)
    }
    @Test fun `a clear confirmation from previous account cannot delete current account history`() = runTest {
        val states = MutableStateFlow<SessionState>(SessionState.SignedIn("a", AppRole.PLAYER, true))
        val (vm, _, history) = setup(states = states); runCurrent()
        val previous = vm.uiState.value.sessionGeneration
        states.value = SessionState.SignedIn("b", AppRole.PLAYER, true); runCurrent()
        vm.clearHistory(previous); runCurrent()
        assertEquals(0, history.clearCalls)
        vm.clearHistory(vm.uiState.value.sessionGeneration); runCurrent()
        assertEquals(1, history.clearCalls)
    }
    @Test fun `guest can choose guide but cannot send free text`() = runTest {
        val (vm, api, _) = setup(guest = true); runCurrent()
        vm.send("tìm sân"); runCurrent(); assertTrue(api.calls.isEmpty())
        vm.guide("HELP"); runCurrent(); assertEquals("Hướng dẫn", vm.uiState.value.messages.last().text)
    }
    @Test fun `new revision accepts latest result and discards older response before reading or persisting`() = runTest {
        val (vm, api, history) = setup(); runCurrent()
        vm.send("tìm sân q10"); runCurrent()
        vm.send("tìm sân q3"); runCurrent()
        assertEquals(2, api.calls.size)
        api.finish(1, "q3"); runCurrent()
        api.finish(0, "q10"); runCurrent()
        assertEquals("q3", vm.uiState.value.messages.last().text)
        assertFalse(history.saved.any { !it.fromUser && it.text == "q10" })
        assertEquals(AssistantPhase.READY, vm.uiState.value.phase)
    }
    @Test fun `timeout ends waiting without automatically resending the question`() = runTest {
        val (vm, api, _) = setup(); runCurrent()
        vm.send("tìm sân q10"); runCurrent()
        advanceTimeBy(15_001); runCurrent()
        assertEquals(AssistantPhase.FAILED, vm.uiState.value.phase)
        assertEquals(1, api.calls.size)
    }
    @Test fun `unrelated session refresh cannot cancel an account transition queued behind a writer`() = runTest {
        val states = MutableStateFlow<SessionState>(SessionState.SignedIn("a", AppRole.PLAYER, true))
        val gate = AssistantHistoryOperationCoordinator()
        val (vm, api, _) = setup(states = states, gate = gate); runCurrent()
        val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        backgroundScope.launch { gate.ifCurrent(gate.current("a")!!) { entered.complete(Unit); release.await() } }
        runCurrent(); entered.await()
        states.value = SessionState.SignedIn("b", AppRole.PLAYER, false); runCurrent()
        states.value = SessionState.SignedIn("b", AppRole.PLAYER, true); runCurrent()
        release.complete(Unit); runCurrent()
        vm.send("tìm sân q3"); runCurrent()
        assertEquals(1, api.calls.size)
        api.finish(0, "q3"); runCurrent()
    }
    @Test fun `failed clear blocks submit until an explicit successful retry`() = runTest {
        val (vm, api, history) = setup(); runCurrent()
        history.failClear = true; vm.clearHistory(); runCurrent()
        vm.send("tìm sân q3"); runCurrent(); assertTrue(api.calls.isEmpty())
        assertTrue(vm.uiState.value.clearFailed)
        history.failClear = false; vm.clearHistory(); runCurrent()
        assertFalse(vm.uiState.value.clearFailed)
        vm.send("tìm sân q3"); runCurrent(); assertEquals(1, api.calls.size)
        api.finish(0, "q3"); runCurrent()
    }

    @Test fun `late Owner result after same account switches to Player is never shown or saved`() = runTest {
        val states = MutableStateFlow<SessionState>(SessionState.SignedIn("a", AppRole.OWNER, true, managementAuthorized = true))
        val modes = MutableStateFlow(AppMode.OWNER)
        val (vm, api, history) = setup(states = states, modes = modes, graph = AssistantMode.OWNER)
        runCurrent()
        vm.send("Đơn chờ check-in"); runCurrent()
        val (request, result) = api.lookups.single()
        modes.value = AppMode.PLAYER
        vm.setGraph(AssistantMode.PLAYER)
        runCurrent()
        result.complete(AssistantOperationsReply(request.requestId, request.conversationId, request.contextRevision,
            AssistantOperationsResult(AssistantOperationsStatus.SUMMARY)))
        runCurrent()
        assertEquals(AssistantMode.PLAYER, vm.uiState.value.mode)
        assertTrue(vm.uiState.value.messages.isEmpty())
        assertTrue(history.saved.isEmpty())
        assertTrue(api.authorizations.isEmpty())
    }

    @Test fun `revoked Admin scope drops a pending response and Player cannot open Admin actions`() = runTest {
        val admin = SessionState.SignedIn("a", AppRole.ADMIN, true, managementAuthorized = true)
        val states = MutableStateFlow<SessionState>(admin)
        val (vm, api, history) = setup(states = states, graph = AssistantMode.ADMIN)
        runCurrent()
        vm.send("Báo cáo đang mở"); runCurrent()
        val (request, result) = api.lookups.single()
        states.value = admin.copy(managementAuthorized = false)
        runCurrent()
        result.complete(AssistantOperationsReply(request.requestId, request.conversationId, request.contextRevision,
            AssistantOperationsResult(AssistantOperationsStatus.SUMMARY)))
        runCurrent()
        assertFalse(vm.canShow())
        assertTrue(history.saved.isEmpty())
        states.value = SessionState.SignedIn("b", AppRole.PLAYER, true)
        vm.setGraph(AssistantMode.PLAYER); runCurrent()
        vm.open(AssistantAction(AssistantActionKind.OPEN_ADMIN_REPORTS)); runCurrent()
        assertTrue(api.authorizations.isEmpty())
    }

    @Test fun `fixed management guide and reauthorized shortcut remain available on model error`() = runTest {
        val states = MutableStateFlow<SessionState>(SessionState.SignedIn("a", AppRole.ADMIN, true, managementAuthorized = true))
        val (vm, api, history) = setup(states = states, graph = AssistantMode.ADMIN)
        runCurrent()
        vm.send("Báo cáo đang mở"); runCurrent()
        assertEquals("Báo cáo đang mở", api.lookups.single().first.text)
        assertEquals("Báo cáo đang mở", vm.uiState.value.messages.single { it.fromUser }.text)
        assertTrue(history.saved.isEmpty())
        api.lookups.single().second.completeExceptionally(AssistantFailure("MODEL_UNAVAILABLE")); runCurrent()
        assertEquals("MODEL_UNAVAILABLE", vm.uiState.value.error)
        vm.managementGuide(AssistantActionKind.OPEN_ADMIN_REPORTS); runCurrent()
        assertEquals("Fixed management guide", vm.uiState.value.messages.last().text)
        val shortcut = AssistantAction(AssistantActionKind.OPEN_ADMIN_REPORTS)
        val approval = CompletableDeferred<Boolean>()
        api.authorizationResponse = approval
        vm.open(shortcut); runCurrent()
        assertEquals(shortcut, api.authorizations.single())
        assertEquals(AssistantPhase.READING, vm.uiState.value.phase)
        approval.complete(true); runCurrent()
        assertTrue(vm.accepts(vm.effects.first()))
    }

    @Test fun `backend navigation denial clears management messages and leaves an error in chat`() = runTest {
        val states = MutableStateFlow<SessionState>(SessionState.SignedIn("a", AppRole.ADMIN, true, managementAuthorized = true))
        val (vm, api, _) = setup(states = states, graph = AssistantMode.ADMIN)
        runCurrent()
        vm.managementGuide(AssistantActionKind.OPEN_ADMIN_REPORTS); runCurrent()
        assertTrue(vm.uiState.value.messages.isNotEmpty())
        api.authorizationError = AssistantFailure("ASSISTANT_FORBIDDEN")
        vm.open(AssistantAction(AssistantActionKind.OPEN_ADMIN_REPORTS)); runCurrent()
        assertTrue(vm.uiState.value.accessDenied)
        assertEquals("ASSISTANT_FORBIDDEN", vm.uiState.value.error)
        assertTrue(vm.uiState.value.messages.isEmpty())
        assertFalse(vm.canShow())
        vm.open(AssistantAction(AssistantActionKind.OPEN_ADMIN_TOOLS)); runCurrent()
        assertEquals(1, api.authorizations.size)
    }
}
