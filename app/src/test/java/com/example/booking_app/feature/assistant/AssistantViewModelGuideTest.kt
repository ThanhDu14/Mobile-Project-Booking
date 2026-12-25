package com.example.booking_app.feature.assistant

import com.example.booking_app.core.testing.MainDispatcherRule
import com.example.booking_app.core.network.AppError
import com.example.booking_app.core.session.*
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.feature.assistant.data.AssistantTransport
import com.example.booking_app.feature.assistant.data.SupabaseAssistantApi
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.assistant.ui.AssistantViewModel
import kotlinx.serialization.json.*
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantViewModelGuideTest {
    @get:Rule val main = MainDispatcherRule()
    internal class Api(private val enabled: Boolean = true, private val usagePending: CompletableDeferred<AssistantUsage>? = null) : AssistantApi {
        val calls = mutableListOf<Pair<AssistantRequest, CompletableDeferred<AssistantReply>>>()
        var pollError: Exception? = null
        val polls = mutableListOf<String>()
        override suspend fun poll(correlation: AssistantCorrelation): AssistantReply {
            polls += correlation.requestId
            pollError?.let { throw it }
            return AssistantReply(requestId = correlation.requestId, conversationId = correlation.conversationId,
                contextRevision = correlation.contextRevision, status = "PARSED", intent = AssistantIntent.SEARCH,
                patch = AssistantPatch(districtId = "q12"), usage = AssistantUsage(serviceAvailable = true))
        }
        var usageCalls = 0
        var charged = 0
        override suspend fun parse(request: AssistantRequest): AssistantReply = CompletableDeferred<AssistantReply>().also { calls += request to it }.await()
        override suspend fun usage(requestId: String?): AssistantUsage { usageCalls++; return usagePending?.await() ?: AssistantUsage(serviceAvailable = enabled, turnsUsed = charged) }
        fun finish(index: Int, district: String) {
            val (r, d) = calls[index]
            d.complete(AssistantReply(requestId = r.requestId, conversationId = r.conversationId, contextRevision = r.contextRevision, status = "PARSED", intent = AssistantIntent.SEARCH, patch = AssistantPatch(districtId = district)))
        }
    }
    internal class History : AssistantHistory {
        val saved = mutableListOf<AssistantMessage>(); var failClear = false; var clearCalls = 0
        override suspend fun load(uid: String) = saved.toList()
        override suspend fun append(correlation: AssistantCorrelation, message: AssistantMessage): Boolean { saved += message; return true }
        override suspend fun clear(uid: String) { clearCalls++; if (failClear) error("IO"); saved.clear() }
    }
    internal class Reader : AssistantReader {
        override suspend fun activeDistrictId(number: String) = "q$number"
        override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions) = AssistantPresentation.create(patch.districtId ?: "search",
            cards = if (patch.sort == "RATING") listOf(AssistantCard("Cơ sở mẫu", "Quận 12", AssistantAction(com.example.booking_app.core.assistant.AssistantActionKind.OPEN_VENUE,
                venueId = if ("v1" in options.excludeVenueIds) "v2" else "v1"))) else emptyList(), sourceVersion = "020", complete = true)
        override suspend fun myBookings(period: String?) = AssistantPresentation.create("own bookings", sourceVersion = "060", complete = true)
        override suspend fun validateAction(action: AssistantAction) = true
    }
    internal fun setup(guest: Boolean = false,
        states: MutableStateFlow<SessionState> = MutableStateFlow(if (guest) SessionState.SignedOut(null) else SessionState.SignedIn("a", AppRole.PLAYER, true)),
        gate: AssistantHistoryOperationCoordinator = AssistantHistoryOperationCoordinator(),
        reader: AssistantReader = Reader(),
        aiEnabled: Boolean = true,
        usagePending: CompletableDeferred<AssistantUsage>? = null,
        catalog: AssistantGuideCatalog? = null,
        history: History = History(),
        modes: MutableStateFlow<AppMode> = MutableStateFlow(AppMode.PLAYER),
    ): Triple<AssistantViewModel, Api, History> {
        val session = mockk<SessionManager>(); every { session.sessionState } returns states
        every { session.currentUid() } answers { (states.value as? SessionState.SignedIn)?.uid }
        val mode = mockk<AppModeController>(); every { mode.mode } returns modes
        val guides = object : AssistantGuideCatalog {
            override val version = "test"
            override fun get(topic: String) = if (topic == "HELP") AssistantGuide(topic, "Hướng dẫn", listOf("xin chào"), emptyList(), listOf("023")) else null
            override fun match(text: String) = if (text == "xin chào") get("HELP") else null
        }
        val provider = AssistantGuideProvider { catalog ?: guides }
        val api = Api(aiEnabled, usagePending)
        return Triple(AssistantViewModel(api, history, reader, provider, session, mode, gate), api, history)
    }
    @Test fun `price refinement and unit answer keep district without model calls`() = runTest {
        val seen = mutableListOf<AssistantPatch>()
        val reader = object : AssistantReader by Reader() {
            override suspend fun namedDistrictId(name: String) = if (name == "tan binh") "tb" else null
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                seen += patch
                return Reader().search(patch, options)
            }
        }
        val (vm, api, _) = setup(reader = reader, aiEnabled = false); runCurrent()
        fun ask(q: String) { vm.send(q); runCurrent() }
        ask("Tìm sân quận 12")
        ask("Dưới 100k/giờ")
        assertEquals("q12", seen.last().districtId)
        assertEquals(99999L, seen.last().priceMax)
        ask("Đổi sang Tân Bình")
        assertEquals("tb", seen.last().districtId)
        assertEquals(99999L, seen.last().priceMax)
        ask("Tối đa 80k")
        assertEquals(3, seen.size)
        ask("Theo giờ")
        assertEquals(80000L, seen.last().priceMax)
        assertEquals("tb", seen.last().districtId)
        ask("Tìm sân Tân Bình dưới 90k/giờ")
        assertEquals(89999L, seen.last().priceMax)
        assertEquals("tb", seen.last().districtId)
        assertTrue(api.calls.isEmpty())
    }

    @Test fun `common personal schedule questions use only signed-in reader`() = runTest {
        val periods = mutableListOf<String?>()
        val reader = object : AssistantReader by Reader() {
            override suspend fun myBookings(period: String?): AssistantPresentation {
                periods += period
                return Reader().myBookings(period)
            }
        }
        val (vm, api, _) = setup(reader = reader, aiEnabled = false); runCurrent()
        for (q in listOf("Tuần này tôi đã đặt sân nào?", "Lịch sắp tới của mình", "Hôm nay tôi có lịch đánh cầu không?", "Ngày mai tôi có lịch không?")) {
            vm.send(q); runCurrent()
        }
        assertEquals(listOf("THIS_WEEK", "UPCOMING", "TODAY", "TOMORROW"), periods)
        assertTrue(api.calls.isEmpty())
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
    @Test fun `seven local needs across three outages bypass generation`() = runTest {
        val input = java.io.File("../scripts/testdata/assistant/v2-fallback.json").readText()
        val rows = Json.parseToJsonElement(input).jsonArray
        val data = Json.parseToJsonElement(java.io.File("../scripts/testdata/assistant/v2-domain.json").readText()).jsonObject
        val venues = data.getValue("venues").jsonArray.map { it.jsonObject }
        val orders = data.getValue("orders").jsonArray.map { it.jsonObject }
        val player = "player-a"
        val expectedIds = mapOf("recommend" to "b", "district" to "b,a", "price" to "a",
            "window" to "a", "own" to "one,two")
        assertEquals(21, rows.size)
        assertEquals(21, rows.map { it.jsonArray.take(2) }.distinct().size)
        for (row in rows) {
            val (mode, case, text, expected) = row.jsonArray.map { it.jsonPrimitive.content }
            val reader = object : AssistantReader by Reader() {
                fun online() {
                    if (mode == "offline") throw com.example.booking_app.core.network.AppError.Network
                }
                override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                    online()
                    val result = when {
                        patch.priceMax != null -> patch.priceMax.toString()
                        patch.courtLabel != null -> "${patch.courtLabel} ${patch.startTime} ${patch.endTime}"
                        else -> patch.districtId ?: "search"
                    }
                    val ids = venues.filter { venue ->
                        (patch.districtId == null || venue.getValue("districtId").jsonPrimitive.content == patch.districtId) &&
                            (patch.priceMax == null || venue.getValue("price").jsonPrimitive.long <= patch.priceMax) &&
                            (patch.courtLabel == null || venue.getValue("slots").jsonArray
                                .map { it.jsonPrimitive.content }.containsAll(listOf("0600", "0630")))
                    }.sortedByDescending { it.getValue("rating").jsonPrimitive.int }.take(options.limit)
                    val cards = ids.map { AssistantCard(it.getValue("id").jsonPrimitive.content, "020") }
                    return AssistantPresentation.create(result, cards, sourceVersion = "020", complete = true)
                }
                override suspend fun myBookings(period: String?): AssistantPresentation {
                    online()
                    val ids = orders.filter { it.getValue("owner").jsonPrimitive.content == player }
                        .sortedBy { it.getValue("page").jsonPrimitive.int }
                    val cards = ids.map { AssistantCard(it.getValue("id").jsonPrimitive.content, "060") }
                    return AssistantPresentation.create("own bookings", cards, sourceVersion = "060", complete = true)
                }
            }
            val usage = CompletableDeferred<AssistantUsage>()
            when (mode) {
                "service_limit" -> usage.completeExceptionally(AssistantFailure("SERVICE_BUDGET_LIMIT"))
                "offline" -> usage.completeExceptionally(com.example.booking_app.core.network.AppError.Network)
                else -> usage.complete(AssistantUsage(serviceAvailable = false))
            }
            val (vm, api, _) = setup(reader = reader, usagePending = usage,
                states = MutableStateFlow(SessionState.SignedIn(player, AppRole.PLAYER, true)))
            runCurrent()
            vm.send(text); runCurrent()
            val state = vm.uiState.value
            assertTrue("$mode $case", api.calls.isEmpty())
            if (expected == "NETWORK") {
                assertEquals(AssistantPhase.FAILED, state.phase)
                assertEquals(com.example.booking_app.R.string.assistant_network_v2, state.notice)
                assertEquals(text, state.retryText)
                assertFalse(state.canCheckPending)
            } else {
                assertEquals(AssistantPhase.READY, state.phase)
                val answer = state.messages.last()
                expectedIds[case]?.let { ids ->
                    assertEquals("$mode $case", ids, answer.cards.joinToString(",") { it.title })
                }
                assertEquals("$mode $case", expected, if (case == "open") answer.actions.single().kind.name else answer.text)
            }
        }
    }

    @Test fun `opening bookings keeps a navigation action even with the model off`() = runTest {
        val (vm, api, _) = setup(aiEnabled = false); runCurrent()
        vm.send("Mở lịch đặt"); runCurrent()
        assertEquals("OPEN_MY_BOOKINGS", vm.uiState.value.messages.last().actions.single().kind.name)
        vm.send("Tôi đặt sân nào rồi?"); runCurrent()
        assertEquals("own bookings", vm.uiState.value.messages.last().text)
        assertTrue(api.calls.isEmpty())
    }

    @Test fun `three reported queries work without any model generation`() = runTest {
        val (vm, api, _) = setup(aiEnabled = false); runCurrent()
        for (text in listOf("Đề xuất 1 sân cho tôi đánh", "Đề xuất 1 sân cho tôi đánh đi", "Tìm sân ở Quận 12")) {
            vm.send(text); runCurrent()
            assertEquals(AssistantPhase.READY, vm.uiState.value.phase)
            assertEquals(1, vm.uiState.value.messages.last().cards.size)
        }
        assertEquals("q12", vm.uiState.value.messages.last().text)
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
    @Test fun `new conversation discards older response before reading or persisting`() = runTest {
        val (vm, api, history) = setup(); runCurrent()
        vm.send("tìm sân q10 có chỗ giữ xe"); runCurrent()
        vm.newConversation(); runCurrent()
        vm.send("tìm sân q3 có chỗ giữ xe"); runCurrent()
        assertEquals(2, api.calls.size)
        api.finish(1, "q3"); runCurrent()
        api.finish(0, "q10"); runCurrent()
        assertEquals("q3", vm.uiState.value.messages.last().text)
        assertFalse(history.saved.any { !it.fromUser && it.text == "q10" })
        assertEquals(AssistantPhase.READY, vm.uiState.value.phase)
    }
    @Test fun `nearest then random then a named district are independent and use no model`() = runTest {
        val seen = mutableListOf<Pair<AssistantPatch, AssistantSearchOptions>>()
        val reader = object : AssistantReader by Reader() {
            override suspend fun namedDistrictId(name: String) = if (name == "tan binh") "tb" else null
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                seen += patch to options
                return Reader().search(patch, options)
            }
        }
        val (vm, api, _) = setup(reader = reader); runCurrent()
        for (query in listOf("Tôi muốn tìm sân gần đây", "Tôi muốn đánh cầu sân ngẫu nhiên", "Chọn sân Tân Bình")) {
            vm.send(query); runCurrent()
        }
        assertEquals(3, seen.size)
        assertEquals("NEAREST", seen[0].first.sort)
        assertTrue(seen[1].second.randomPick)
        assertEquals(1, seen[1].second.limit)
        assertEquals(null, seen[1].first.districtId)
        assertEquals("tb", seen[2].first.districtId)
        assertEquals("RATING", seen[2].first.sort)
        assertFalse(seen[2].second.randomPick)
        assertTrue(api.calls.isEmpty())
        vm.send("Chọn sân Tân Bình có phòng tắm"); runCurrent()
        assertEquals(1, api.calls.size)
    }

    @Test fun `standalone district search drops stale filters while another suggestion keeps the new district`() = runTest {
        val seen = mutableListOf<AssistantPatch>()
        val reader = object : AssistantReader by Reader() {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                seen += patch
                return Reader().search(patch, options)
            }
        }
        val (vm, api, _) = setup(reader = reader); runCurrent()
        vm.send("Tìm sân dưới 1k/giờ"); runCurrent()
        assertEquals(999L, seen.last().priceMax)
        vm.send("Muốn đánh cầu ở Quận 12, chỗ nào được đánh giá tốt nhỉ?"); runCurrent()
        assertEquals(AssistantContext(), api.calls.single().first.context)
        api.finish(0, "q12"); runCurrent()
        assertEquals(AssistantPatch(districtId = "q12", sort = "RATING"), seen.last())
        vm.send("Sân khác"); runCurrent()
        assertEquals(3, seen.size)
        assertEquals(seen[1], seen[2])
        assertFalse(AssistantSearchHints.startsDistrictSearch("Tìm sân khác ở Quận 12"))
        assertFalse(AssistantSearchHints.startsDistrictSearch("Tìm sân rẻ hơn ở Quận 12"))
        assertTrue(AssistantSearchHints.startsDistrictSearch("Muon danh cau o Quan 12, cho nao duoc danh gia tot nhi?"))
    }

    @Test fun `503 on map question uses offline guide and reconciles usage without a resend`() = runTest {
        val catalog = com.example.booking_app.feature.assistant.data.JsonAssistantGuideCatalog(
            java.io.File("src/main/assets/assistant/guides.vi.json").readText()
        )
        val (vm, api) = setup(catalog = catalog)
        runCurrent()
        vm.send("Muốn xem vị trí các sân trên bản đồ thì làm thế nào?")
        runCurrent()
        api.charged = 1
        api.calls.single().second.completeExceptionally(AssistantFailure("MODEL_UNAVAILABLE", "BUSY"))
        runCurrent()
        val result = vm.uiState.value
        assertEquals(AssistantPhase.READY, result.phase)
        assertEquals(catalog.get("MAP")!!.text, result.messages.last().text)
        assertEquals("OPEN_SEARCH", result.messages.last().actions.single().kind.name)
        assertNull(result.retryText)
        advanceTimeBy(1101); runCurrent()
        assertEquals(19, vm.uiState.value.usage.remaining)
        assertEquals(1, api.calls.size)
    }

    @Test fun `S2 service down reads ranked district cards without a second model turn`() = runTest {
        val catalog = com.example.booking_app.feature.assistant.data.JsonAssistantGuideCatalog(
            java.io.File("src/main/assets/assistant/guides.vi.json").readText()
        )
        val question = "Muốn đánh cầu ở Quận 12, chỗ nào được đánh giá tốt nhỉ?"
        val (vm, api, _) = setup(catalog = catalog)
        runCurrent()
        assertTrue(vm.send(question))
        runCurrent()
        val first = api.calls.single()
        first.second.completeExceptionally(AssistantFailure("MODEL_UNAVAILABLE", "BUSY"))
        runCurrent()
        val failed = vm.uiState.value
        assertEquals(AssistantPhase.READY, failed.phase)
        assertNull(failed.retryText)
        assertTrue(failed.messages.last().text.endsWith("q12"))
        assertEquals(1, failed.messages.last().cards.size)
        advanceTimeBy(10_001)
        runCurrent()
        assertEquals(1, api.calls.size)
        assertTrue(vm.send(question))
        runCurrent()
        assertEquals(2, api.calls.size)
        assertNotEquals(first.first.requestId, api.calls.last().first.requestId)
        api.finish(1, "q12")
        runCurrent()
        assertEquals("q12", vm.uiState.value.messages.last().text)
        assertNull(vm.uiState.value.retryText)
    }

    @Test fun `a failed generation reconciles quota once without replaying text`() = runTest {
        val (vm, api, _) = setup(); runCurrent()
        vm.send("tìm sân q10 có chỗ giữ xe"); runCurrent()
        api.charged = 1
        api.calls.single().second.completeExceptionally(AssistantFailure("MODEL_UNAVAILABLE", "BUSY"))
        runCurrent()
        assertEquals(AssistantPhase.FAILED, vm.uiState.value.phase)
        advanceTimeBy(1101); runCurrent()
        assertEquals(19, vm.uiState.value.usage.remaining)
        assertEquals(2, api.usageCalls)
        assertEquals(1, api.calls.size)
        assertEquals(AssistantPhase.FAILED, vm.uiState.value.phase)
    }

    @Test fun `duplicate taps and late completions never charge an automatic retry`() = runTest {
        val (vm, api, history) = setup(); runCurrent()
        val text = "tìm sân q10 có chỗ giữ xe"
        vm.send(text); vm.send(text); runCurrent()
        assertEquals(1, api.calls.size)
        advanceTimeBy(10_001); runCurrent()
        assertTrue(vm.uiState.value.canCheckPending)
        assertNull(vm.uiState.value.retryText)
        api.finish(0, "stale"); runCurrent()
        assertFalse(history.saved.any { it.text == "stale" })
        vm.send("Tìm sân Q10 có phòng tắm"); runCurrent()
        assertEquals(2, api.calls.size)
        assertNotEquals(api.calls.first().first.requestId, api.calls.last().first.requestId)
        api.finish(1, "q10"); runCurrent()
        assertNull(vm.uiState.value.retryText)
        assertEquals("q10", vm.uiState.value.messages.last().text)
    }

    @Test fun `a blocked history gate counts toward the send deadline`() = runTest {
        val gate = AssistantHistoryOperationCoordinator()
        val (vm, api, _) = setup(gate = gate); runCurrent()
        val release = CompletableDeferred<Unit>()
        backgroundScope.launch { gate.ifCurrent(gate.current("a")!!) { release.await() } }
        runCurrent()
        vm.send("tìm sân q10 có chỗ giữ xe"); runCurrent()
        advanceTimeBy(9_999); runCurrent()
        assertEquals(AssistantPhase.FAILED, vm.uiState.value.phase)
        release.complete(Unit); runCurrent()
        assertTrue(api.calls.isEmpty())
    }

    @Test fun `timeout ends waiting without automatically resending the question`() = runTest {
        val (vm, api, _) = setup(); runCurrent()
        vm.send("tìm sân q10 có chỗ giữ xe"); runCurrent()
        advanceTimeBy(9_999); runCurrent()
        assertEquals(AssistantPhase.FAILED, vm.uiState.value.phase)
        advanceTimeBy(1); runCurrent()
        assertEquals(AssistantPhase.FAILED, vm.uiState.value.phase)
        advanceTimeBy(1); runCurrent()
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
        vm.send("tìm sân q3 có chỗ giữ xe"); runCurrent()
        assertEquals(1, api.calls.size)
        api.finish(0, "q3"); runCurrent()
    }
    @Test fun `failed clear blocks submit until an explicit successful retry`() = runTest {
        val (vm, api, history) = setup(); runCurrent()
        history.failClear = true; vm.clearHistory(); runCurrent()
        vm.send("tìm sân q3 có chỗ giữ xe"); runCurrent(); assertTrue(api.calls.isEmpty())
        assertTrue(vm.uiState.value.clearFailed)
        history.failClear = false; vm.clearHistory(); runCurrent()
        assertFalse(vm.uiState.value.clearFailed)
        vm.send("tìm sân q3 có chỗ giữ xe"); runCurrent(); assertEquals(1, api.calls.size)
        api.finish(0, "q3"); runCurrent()
    }

    @Test fun failureNoticesAndManualRecoveryStayInSameSession() = runTest {
        val prompt = "Tìm sân Q10 có chỗ giữ xe"
        val failures = listOf(
            com.example.booking_app.core.network.AppError.NotSignedIn to com.example.booking_app.R.string.assistant_auth_v2,
            AssistantFailure("UNAUTHENTICATED", "AUTH_REQUIRED") to com.example.booking_app.R.string.assistant_auth_v2,
            AssistantFailure("DAILY_TURN_LIMIT", "PERSONAL_LIMIT") to com.example.booking_app.R.string.assistant_personal_limit,
            AssistantFailure("TOKEN_BUDGET_LIMIT", "PERSONAL_LIMIT") to com.example.booking_app.R.string.assistant_token_limit,
            AssistantFailure("SERVICE_BUDGET_LIMIT", "SERVICE_LIMIT") to com.example.booking_app.R.string.assistant_service_limit,
            AssistantFailure("MODEL_UNAVAILABLE", "BUSY") to com.example.booking_app.R.string.assistant_busy_v2,
            AssistantFailure("MODEL_TIMEOUT", "TIMEOUT") to com.example.booking_app.R.string.assistant_timeout_pending,
            AppError.Network to com.example.booking_app.R.string.assistant_connection_pending,
            AppError.Timeout to com.example.booking_app.R.string.assistant_connection_pending,
            java.io.IOException("response lost") to com.example.booking_app.R.string.assistant_connection_pending,
            AssistantFailure("SERVICE_UNAVAILABLE") to com.example.booking_app.R.string.assistant_connection_pending,
            AssistantFailure("INVALID_MODEL_RESULT", "UNKNOWN") to null,
        )
        for ((failure, notice) in failures) {
            val (vm, api, _) = setup()
            runCurrent()
            val generation = vm.uiState.value.sessionGeneration
            vm.send(prompt)
            runCurrent()
            api.calls.single().second.completeExceptionally(failure)
            runCurrent()
            val failed = vm.uiState.value
            assertEquals(AssistantPhase.FAILED, failed.phase)
            assertEquals(notice, failed.notice)
            if (notice == null) assertTrue(failed.error?.contains("Chưa thể xử lý") == true)
            val blocked = failure is com.example.booking_app.core.network.AppError.NotSignedIn || failure is AssistantFailure && failure.reason in
                setOf("AUTH_REQUIRED", "PERSONAL_LIMIT", "SERVICE_LIMIT")
            val pending = notice == com.example.booking_app.R.string.assistant_connection_pending ||
                notice == com.example.booking_app.R.string.assistant_timeout_pending
            assertEquals(pending, failed.canCheckPending)
            assertEquals(if (blocked || pending) null else prompt, failed.retryText)
            advanceTimeBy(10_001)
            runCurrent()
            assertEquals(1, api.calls.size)
            if (pending) {
                vm.checkPending()
                advanceTimeBy(1_001)
                runCurrent()
                assertEquals(1, api.calls.size)
                assertEquals(AssistantPhase.READY, vm.uiState.value.phase)
                continue
            }
            // Simulate restored auth/network/quota. Only a new user action may submit again.
            assertTrue(vm.send(prompt))
            runCurrent()
            assertEquals(2, api.calls.size)
            assertNotEquals(api.calls.first().first.requestId, api.calls.last().first.requestId)
            api.finish(1, "q10")
            runCurrent()
            assertEquals(generation, vm.uiState.value.sessionGeneration)
            assertEquals(AssistantPhase.READY, vm.uiState.value.phase)
            assertEquals("q10", vm.uiState.value.messages.last().text)
            assertNull(vm.uiState.value.notice)
            assertNull(vm.uiState.value.error)
        }
    }

    @Test fun lostParseResponseSendsOnlyTheOriginalIdOnTheWire() = runTest {
        val requests = mutableListOf<JsonObject>()
        val api = SupabaseAssistantApi(AssistantTransport { body ->
            if ("requestId" !in body) return@AssistantTransport """{"usage":{"serviceAvailable":true}}"""
            requests += body
            if (requests.size == 1) throw AppError.Network
            buildJsonObject {
                for (key in listOf("requestId", "conversationId", "contextRevision")) {
                    put(key, requests.first().getValue(key))
                }
                put("status", "PARSED")
                put("source", "REPLAY")
                put("intent", "SEARCH")
                putJsonObject("patch") { put("districtId", "q12") }
                putJsonObject("usage") { put("turnsUsed", 1); put("serviceAvailable", true) }
            }.toString()
        })
        val session = mockk<SessionManager>()
        every { session.sessionState } returns MutableStateFlow(SessionState.SignedIn("a", AppRole.PLAYER, true))
        every { session.currentUid() } returns "a"
        val mode = mockk<AppModeController>()
        every { mode.mode } returns MutableStateFlow(AppMode.PLAYER)
        val catalog = mockk<AssistantGuideCatalog>()
        every { catalog.match(any()) } returns null
        every { catalog.get(any()) } returns null
        val vm = AssistantViewModel(api, History(), Reader(), AssistantGuideProvider { catalog },
            session, mode, AssistantHistoryOperationCoordinator())
        runCurrent()
        val text = "Tìm sân Q12 có chỗ giữ xe"
        assertTrue(vm.send(text))
        runCurrent()
        assertTrue(vm.uiState.value.canCheckPending)
        assertEquals("ASSISTANT_PARSE", requests.single().getValue("action").jsonPrimitive.content)
        assertTrue(vm.send(text))
        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(2, requests.size)
        assertEquals(buildJsonObject {
            put("action", "ASSISTANT_USAGE")
            put("requestId", requests.first().getValue("requestId"))
        }, requests.last())
        assertEquals("q12", vm.uiState.value.messages.last().text)
        assertEquals(19, vm.uiState.value.usage.remaining)
        assertFalse(vm.uiState.value.canCheckPending)
    }

    @Test fun lostResponseAndRepeatedChecksNeverSubmitAnotherParse() = runTest {
        val (vm, api, history) = setup()
        val prompt = "Tìm sân Q12 có chỗ giữ xe"
        runCurrent()
        vm.send(prompt)
        runCurrent()
        val (request, deferred) = api.calls.single()
        deferred.completeExceptionally(AppError.Network)
        runCurrent()
        assertFalse(vm.uiState.value.retryEnabled)
        for (error in listOf(AssistantFailure("REQUEST_NOT_FOUND"), AppError.Network, null)) {
            api.pollError = error
            assertTrue(vm.send("  $prompt "))
            assertFalse(vm.send(prompt))
            vm.checkPending()
            advanceTimeBy(1_001)
            runCurrent()
            assertNull(vm.uiState.value.retryText)
            assertEquals(error != null, vm.uiState.value.canCheckPending)
            if (error is AssistantFailure) {
                assertEquals(com.example.booking_app.R.string.assistant_check_later, vm.uiState.value.notice)
            }
        }
        assertEquals(List(3) { request.requestId }, api.polls)
        assertEquals(1, api.calls.size)
        assertEquals(1, history.saved.count { it.fromUser })
        assertEquals("q12", history.saved.last().text)
    }

    @Test fun losingSearchDataAfterParseStillReusesThePaidResult() = runTest {
        var reads = 0
        val reader = object : AssistantReader by Reader() {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                if (++reads == 1) throw AppError.Network
                return AssistantPresentation.create(requireNotNull(patch.districtId), sourceVersion = "020")
            }
        }
        val (vm, api) = setup(reader = reader)
        runCurrent()
        vm.send("Tìm sân Q12 có chỗ giữ xe")
        runCurrent()
        api.finish(0, "q12")
        runCurrent()
        assertTrue(vm.uiState.value.canCheckPending)
        assertNull(vm.uiState.value.retryText)
        vm.checkPending()
        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(listOf(api.calls.single().first.requestId), api.polls)
        assertEquals(2, reads)
        assertEquals("q12", vm.uiState.value.messages.last().text)
    }

    @Test fun disconnectedRankedFallbackCanBeCheckedButNeverAcrossAccounts() = runTest {
        val states = MutableStateFlow<SessionState>(SessionState.SignedIn("a", AppRole.PLAYER, true))
        val (vm, api) = setup(states = states)
        runCurrent()
        vm.send("Muốn đánh cầu ở Quận 12, chỗ nào được đánh giá tốt nhỉ?")
        runCurrent()
        api.calls.single().second.completeExceptionally(AppError.Network)
        runCurrent()
        assertTrue(vm.uiState.value.messages.last().text.endsWith("q12"))
        assertTrue(vm.uiState.value.canCheckPending)
        assertNull(vm.uiState.value.retryText)
        vm.checkPending()
        runCurrent()
        states.value = SessionState.SignedIn("b", AppRole.PLAYER, true)
        runCurrent()
        advanceTimeBy(1_100)
        runCurrent()
        vm.checkPending()
        advanceTimeBy(1_100)
        runCurrent()
        assertFalse(vm.uiState.value.canCheckPending)
        assertTrue(api.polls.isEmpty())
        assertEquals(1, api.calls.size)
    }

    @Test fun timeoutPollsOriginalRequestAndNeverChargesAnotherGeneration() = runTest {
        for (serverTimeout in listOf(false, true)) {
            val (vm, api, _) = setup()
            runCurrent()
            val text = "Tìm sân Q12 có chỗ giữ xe"
            vm.send(text)
            runCurrent()
            val (request, response) = api.calls.single()
            if (serverTimeout) response.completeExceptionally(AssistantFailure("MODEL_TIMEOUT", "TIMEOUT"))
            advanceTimeBy(10_001)
            runCurrent()
            assertTrue(vm.uiState.value.canCheckPending)
            assertNull(vm.uiState.value.retryText)
            assertTrue(api.polls.isEmpty())
            if (serverTimeout) vm.checkPending() else vm.send(text)
            advanceTimeBy(1_001)
            runCurrent()
            assertEquals(listOf(request.requestId), api.polls)
            assertEquals(1, api.calls.size)
            assertEquals("q12", vm.uiState.value.messages.last().text)
            assertFalse(vm.uiState.value.canCheckPending)
        }
    }

    @Test fun terminalPollOnlyOffersExplicitRetryAndAuthExpiryRequiresLogin() = runTest {
        for (expired in listOf(false, true)) {
            val (vm, api) = setup()
            runCurrent()
            val text = "Tìm sân Q12 có chỗ giữ xe"
            vm.send(text)
            runCurrent()
            api.calls.single().second.completeExceptionally(AssistantFailure("MODEL_TIMEOUT", "TIMEOUT"))
            runCurrent()
            api.pollError = if (expired) com.example.booking_app.core.network.AppError.NotSignedIn
                else AssistantFailure("MODEL_TIMEOUT", "TIMEOUT", source = "REPLAY")
            vm.checkPending()
            advanceTimeBy(1_001)
            runCurrent()
            assertFalse(vm.uiState.value.canCheckPending)
            assertEquals(if (expired) null else text, vm.uiState.value.retryText)
            if (expired) assertEquals(com.example.booking_app.R.string.assistant_auth_v2, vm.uiState.value.notice)
            assertEquals(1, api.calls.size)
            assertEquals(1, api.polls.size)
        }
    }

    @Test fun priceClarificationPreservesParkingDistrictAndStrictBound() = runTest {
        val seen = mutableListOf<AssistantPatch>()
        val reader = object : AssistantReader by Reader() {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                seen += patch
                return Reader().search(patch, options)
            }
        }
        val (vm, api) = setup(reader = reader)
        runCurrent()
        vm.send("Tìm sân Q12 có chỗ giữ xe, dưới 100k")
        runCurrent()
        val (request, response) = api.calls.single()
        response.complete(AssistantReply(requestId = request.requestId, conversationId = request.conversationId,
            contextRevision = request.contextRevision, status = "PARSED", intent = AssistantIntent.SEARCH,
            patch = AssistantPatch(districtId = "q12", amenityIds = listOf("parking"), priceMax = 100000),
            usage = AssistantUsage(serviceAvailable = true)))
        runCurrent()
        assertTrue(seen.isEmpty())
        assertEquals(listOf("Mỗi giờ", "Cả buổi"), vm.uiState.value.suggestions)
        vm.send("Theo giờ")
        runCurrent()
        assertEquals(1, api.calls.size)
        assertEquals(AssistantPatch(districtId = "q12", amenityIds = listOf("parking"),
            priceMax = 99999, priceUnit = AssistantPriceUnit.HOUR), seen.single())
    }

    @Test fun timeRangeIsNotANegativeBudget() {
        val slot = AssistantPatch(startTime = "1800", endTime = "2000")
        fun parse(q: String) = AssistantFollowUp.verifiedMerge(AssistantPatch(), slot, q, null)
        for (time in listOf("18h-20h", "18:00 - 20:00", "18h30-20h30")) {
            assertEquals(slot.copy(priceMax = 299999, priceUnit = AssistantPriceUnit.TOTAL),
                parse("$time, tổng dưới 300k"))
            assertEquals(99999L, parse("$time, dưới 100k/h")?.priceMax)
        }
        for (value in listOf("-300k", "+300k", "−300k", "300,5k", "300k hoặc 500k", "300k/giờ")) {
            assertNull(value, parse("18h-20h, tổng dưới $value"))
        }
    }

    @Test fun transientPollFailureKeepsOriginalIdAndDoesNotRaceUsageRead() = runTest {
        val (vm, api) = setup()
        runCurrent()
        vm.send("Tìm sân Q12 có chỗ giữ xe")
        runCurrent()
        val (request, response) = api.calls.single()
        response.completeExceptionally(AssistantFailure("MODEL_TIMEOUT", "TIMEOUT"))
        runCurrent()
        api.pollError = AssistantFailure("RATE_LIMITED", "BUSY")
        vm.checkPending()
        advanceTimeBy(1_200)
        runCurrent()
        assertTrue(vm.uiState.value.canCheckPending)
        assertNull(vm.uiState.value.retryText)
        assertEquals(1, api.usageCalls)
        api.pollError = null
        vm.checkPending()
        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(listOf(request.requestId, request.requestId), api.polls)
        assertEquals(1, api.calls.size)
        assertFalse(vm.uiState.value.canCheckPending)
    }

    @Test fun rankedRecoveryHonoursDistrictAndRejectsUnparsedFilters() = runTest {
        for (question in listOf("Tìm sân Q12 nhiều sao dưới 100k", "Tìm sân Q12 đánh giá tốt có gửi xe",
            "Tìm sân Q12 không cần đánh giá tốt", "Tìm sân Q12 nhiều sao 18h", "Tìm sân Q12 nhiều sao Q1")) {
            assertNull(question, AssistantSearchHints.rankedFallback(question))
        }
        val reader = object : AssistantReader by Reader() {
            override suspend fun activeDistrictId(number: String): String? = null
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation =
                throw AssertionError("Do not remove an unresolved district")
        }
        val (vm, api) = setup(reader = reader)
        runCurrent()
        vm.send("Tìm sân Q12 nhiều sao")
        runCurrent()
        api.calls.single().second.completeExceptionally(AssistantFailure("MODEL_TIMEOUT", "TIMEOUT"))
        runCurrent()
        assertTrue(vm.uiState.value.canCheckPending)
        val message = vm.uiState.value.messages.last()
        assertTrue(message.cards.isEmpty())
        assertEquals("OPEN_SEARCH", message.actions.single().kind.name)
    }

    @Test fun slowModelLeavesTimeForRankedSearchAndReplayOfOriginalId() = runTest {
        val (vm, api) = setup()
        runCurrent()
        val text = "Muốn đánh cầu ở Quận 12, chỗ nào được đánh giá tốt nhỉ?"
        vm.send(text)
        advanceTimeBy(8_500)
        runCurrent()
        assertTrue(vm.uiState.value.messages.last().text.endsWith("q12"))
        assertTrue(vm.uiState.value.canCheckPending)
        assertNull(vm.uiState.value.retryText)
        vm.send(text)
        advanceTimeBy(1_100)
        runCurrent()
        assertEquals(listOf(api.calls.single().first.requestId), api.polls)
        assertFalse(vm.uiState.value.canCheckPending)
    }

    @Test fun todaysRankedFallbackDoesNotInventAvailabilityOrLoseTheDate() = runTest {
        val seen = mutableListOf<AssistantPatch>()
        val reader = object : AssistantReader by Reader() {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                seen += patch
                return Reader().search(patch, options)
            }
        }
        val (vm, api) = setup(reader = reader, aiEnabled = false)
        runCurrent()
        vm.send("Nay đánh đâu cho vui, ưu tiên chỗ được khen nhiều?")
        runCurrent()
        val today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toString()
        assertEquals(AssistantPatch(date = today, sort = "RATING"), seen.single())
        assertTrue(api.calls.isEmpty())
    }
    @Test fun `new conversation invalidates a late parser result and history write`() = runTest {
        val (vm, api, history) = setup(aiEnabled = true); runCurrent()
        assertTrue(vm.send("Câu hỏi cần AI chưa có mẫu")); runCurrent()
        assertEquals(1, api.calls.size)
        vm.newConversation(); runCurrent()
        api.finish(0, "q99"); runCurrent()
        advanceTimeBy(100)
        assertTrue(vm.uiState.value.messages.none { it.text.contains("q99") })
        assertTrue(history.saved.none { it.text.contains("q99") })
        assertEquals(AssistantPhase.READY, vm.uiState.value.phase)
    }

    @Test fun `clear invalidates a late parser result and leaves no stale pending turn`() = runTest {
        val (vm, api, history) = setup(aiEnabled = true); runCurrent()
        vm.send("Câu hỏi cần AI chưa có mẫu"); runCurrent()
        assertEquals(1, api.calls.size)
        vm.clearHistory(); runCurrent()
        api.finish(0, "q88"); runCurrent()
        advanceTimeBy(100)
        assertTrue(vm.uiState.value.messages.isEmpty())
        assertTrue(history.saved.isEmpty())
        assertFalse(vm.uiState.value.canCheckPending)
    }

}
