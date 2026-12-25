package com.example.booking_app.feature.assistant

import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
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
    private var screen: AssistantProbeScreen? = null

    @org.junit.Before fun openScreen() {
        if (androidx.test.platform.app.InstrumentationRegistry.getArguments().containsKey("dubaiSession")) {
            screen = AssistantProbeScreen()
        }
    }

    @org.junit.After fun closeScreen() { screen?.close() }

    @Test fun directQuestionsSurviveAnOutage() = runBlocking {
        org.junit.Assume.assumeTrue(isolatedFixtureContext().packageName == "com.example.booking_app.adminlocal")
        exercise(null)
    }

    @Test fun switchingAccountPreventsCrossUserBookingsAndWritesNothing() = runBlocking {
        val context = isolatedFixtureContext()
        org.junit.Assume.assumeTrue(context.packageName == "com.example.booking_app.adminlocal")
        val catalog = JsonAssistantGuideCatalog(context.assets.open("assistant/guides.vi.json").bufferedReader().use { it.readText() })
        val session = AssistantFixtureSession("player-a")
        session.sessionState.value = SessionState.SignedIn("player-a", AppRole.PLAYER, true)
        val mode = object : AppModeController {
            override val mode = MutableStateFlow(AppMode.PLAYER)
            override fun modeFor(state: SessionState) = AppMode.PLAYER
            override suspend fun switchTo(target: AppMode) = error("No mode changes")
        }
        val api = object : AssistantApi {
            override suspend fun parse(request: AssistantRequest) = error("No AI call expected")
            override suspend fun usage(requestId: String?) = AssistantUsage(serviceAvailable = false)
        }
        val history = object : AssistantHistory {
            private val store = mutableMapOf<String, MutableList<AssistantMessage>>()
            override suspend fun load(uid: String) = store[uid]?.toList().orEmpty()
            override suspend fun append(correlation: AssistantCorrelation, message: AssistantMessage): Boolean {
                if (session.currentUid() != correlation.uid) return false
                store.getOrPut(correlation.uid) { mutableListOf() }.add(message)
                return true
            }
            override suspend fun clear(uid: String) { store.remove(uid) }
        }
        var writeCalls = 0
        val reader = object : AssistantReader {
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions) = error("Unexpected")
            override suspend fun myBookings(period: String?): AssistantPresentation {
                val owner = session.currentUid() ?: error("No user")
                return AssistantPresentation.create("bookings-$owner", sourceVersion = "060", complete = true)
            }
            override suspend fun validateAction(action: AssistantAction): Boolean {
                if (action.kind == AssistantActionKind.OPEN_BOOKING_DETAIL) {
                    return action.bookingId == "booking-${session.currentUid()}"
                }
                writeCalls++
                return false
            }
        }
        val vm = AssistantViewModel(api, history, reader, AssistantGuideProvider { catalog }, session, mode, AssistantHistoryOperationCoordinator())
        try {
            withTimeout(10_000L) {
                vm.uiState.first { it.guidesReady && it.usageKnown && !it.guest }
                withContext(Dispatchers.Main) { vm.send("Tôi đặt sân nào rồi?") }
                val first = vm.uiState.first { it.messages.size >= 2 }
                assertTrue(first.messages.last().text.startsWith("bookings-player-a"))
                session.uid = "player-b"
                session.sessionState.value = SessionState.SignedIn("player-b", AppRole.PLAYER, true)
                val switched = vm.uiState.first { it.messages.isEmpty() && it.usageKnown }
                assertTrue(switched.messages.isEmpty())
                withContext(Dispatchers.Main) { vm.send("Tôi đặt sân nào rồi?") }
                val second = vm.uiState.first { it.messages.size >= 2 }
                assertTrue(second.messages.last().text.startsWith("bookings-player-b"))
                assertFalse(second.messages.any { it.text.contains("player-a") })
                assertFalse(reader.validateAction(AssistantAction(AssistantActionKind.OPEN_BOOKING_DETAIL, bookingId = "booking-player-a")))
                assertEquals(0, writeCalls)
            }
        } finally {
            vm.viewModelScope.cancel()
        }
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

    @Test fun wifiSample() = runBlocking {
        org.junit.Assume.assumeTrue(androidx.test.platform.app.InstrumentationRegistry.getArguments().containsKey("dubaiWifi"))
        sample50()
    }

    @Test fun loopbackSample() = runBlocking {
        val args = androidx.test.platform.app.InstrumentationRegistry.getArguments()
        org.junit.Assume.assumeTrue(args.containsKey("dubaiLoopback50") && !args.containsKey("dubaiWifi"))
        sample50()
    }

    private suspend fun sample50() {
        val network = AssistantLocalModule()
        exercise(null, sampleApi = network)
        var errors = 0
        repeat(20) { index ->
            // Two players, each limited to five generations per minute.
            if (index == 10) requireNotNull(screen).waitForQuotaWindow()
            delay(1200)
            val api = AssistantLocalModule()
            try {
                exercise(api, index % 4, api)
            } catch (e: Throwable) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                android.util.Log.i("DuBaiQA", "failed=$index type=" + e.javaClass.simpleName)
                errors++
            }
        }
        assertEquals(0, errors)
    }

    @Test fun keyboardSendAndCardLeadToTheRequestedGrid() = runBlocking {
        org.junit.Assume.assumeTrue(isolatedFixtureContext().packageName == "com.example.booking_app.adminlocal")
        screen = AssistantProbeScreen()
        exercise(null, keyboard = true)
    }

    /** Five clean fixtures for SC-007 rehearsal. Never count these as participants. */
    @Test fun rehearseFiveSessions() = runBlocking {
        org.junit.Assume.assumeTrue(isolatedFixtureContext().packageName == "com.example.booking_app.adminlocal")
        for (session in 1..5) {
            screen = AssistantProbeScreen()
            try {
                exercise(null, keyboard = true, rehearsal = session)
            } finally {
                screen?.close()
                screen = null
            }
        }
    }

    private suspend fun exercise(remote: AssistantLocalModule?, index: Int = 0,
                                 sampleApi: AssistantLocalModule? = null, keyboard: Boolean = false, rehearsal: Int = 0) {
        val context = isolatedFixtureContext()
        check(context.packageName == "com.example.booking_app.adminlocal")
        val catalog = JsonAssistantGuideCatalog(context.assets.open("assistant/guides.vi.json").bufferedReader().use { it.readText() })
        val player = if (rehearsal == 0) "player-a" else "demo-$rehearsal"
        val session = AssistantFixtureSession(player)
        session.sessionState.value = SessionState.SignedIn(player, AppRole.PLAYER, true)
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
        val day = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1)
        var validated: AssistantAction? = null
        val reader = object : AssistantReader {
            override suspend fun activeDistrictId(number: String) = if (number == "12") "q12" else null
            override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                if (keyboard) {
                    check(patch.venueQuery == "Cơ sở A" && patch.courtLabel == "Sân 1")
                    val action = AssistantAction(AssistantActionKind.OPEN_BOOKING_GRID, venueId = "v1", courtId = "c1",
                        date = requireNotNull(patch.date).replace("-", ""), startTime = patch.startTime, endTime = patch.endTime, quotedHourly = 80000L)
                    return AssistantPresentation.create("Kết quả thử",
                        cards = listOf(AssistantCard("Cơ sở A", "Sân 1", action)), sourceVersion = "040", complete = true)
                }
                val network = sampleApi ?: remote
                if (network != null) {
                    val rows = network.candidates(patch.districtId, patch.priceMax)
                    val expected = when {
                        patch.districtId == "q12" && patch.priceMax == 99999L -> listOf("a")
                        patch.districtId == "q12" -> listOf("b", "a")
                        patch.districtId == null -> listOf("b", "a", "c")
                        else -> error("Unexpected district")
                    }
                    check(rows.map { it.action?.venueId } == expected)
                    if (remote != null) {
                        check(patch.sort == "RATING" && patch.startTime == null && patch.endTime == null)
                        check(patch.priceMin == null && patch.priceMax == null && patch.venueQuery == null)
                    }
                    return AssistantPresentation.create("Gợi ý theo đánh giá", cards = rows.take(options.limit),
                        sourceVersion = "020", complete = true)
                }
                if (offline) throw com.example.booking_app.core.network.AppError.Network
                return AssistantPresentation.create("${patch.districtId ?: "all"}-${options.limit}", sourceVersion = "020", complete = true)
            }
            override suspend fun myBookings(period: String?): AssistantPresentation {
                check(rehearsal > 0 && period == "THIS_WEEK" && session.currentUid() == player)
                return AssistantPresentation.create("Lịch mẫu tuần này $rehearsal", sourceVersion = "060", complete = true)
            }
            override suspend fun validateAction(action: AssistantAction): Boolean {
                if (!keyboard) return false
                check(validated == null)
                validated = action
                return true
            }
        }
        val vm = AssistantViewModel(remote ?: api, history, reader, AssistantGuideProvider { catalog }, session, mode, AssistantHistoryOperationCoordinator())
        try {
            withTimeout(if (sampleApi != null && remote == null) 320_000L else 10_000L) {
                vm.uiState.first { it.guidesReady && it.usageKnown && !it.guest }
                if (keyboard) {
                    if (rehearsal > 0) {
                        val host = requireNotNull(screen)
                        val (guide, guideMs) = host.send(vm, if (rehearsal % 2 == 0) "Xem ma QR o dau" else "Xem mã QR ở đâu")
                        check(guide.text == catalog.get("QR")?.text)
                        check(guide.actions.single().kind == AssistantActionKind.OPEN_MY_BOOKINGS)
                        val (week, weekMs) = host.send(vm, if (rehearsal % 2 == 0) "Lich tuan nay" else "Lịch đặt tuần này")
                        check(week.text == "Lịch mẫu tuần này $rehearsal")
                        android.util.Log.i("DuBaiQA", "fixture=$rehearsal guideMs=$guideMs weekMs=$weekMs")
                    }
                    val date = day.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy", java.util.Locale.ROOT))
                    val action = requireNotNull(screen).verifyKeyboardAndCard(vm,
                        "Sân 1 tại Cơ sở A ngày $date từ 18h đến 20h còn trống không?")
                    assertEquals(validated, action)
                    assertEquals(AssistantActionKind.OPEN_BOOKING_GRID, action.kind)
                    assertEquals("v1", action.venueId)
                    assertEquals("c1", action.courtId)
                    assertEquals(day.toString().replace("-", ""), action.date)
                    assertEquals("1800", action.startTime)
                    assertEquals("2000", action.endTime)
                    if (rehearsal > 0) requireNotNull(screen).showFixtureGrid(action, rehearsal)
                    assertEquals(0, calls)
                    return@withTimeout
                }
                suspend fun sample(group: String, question: String, expected: String) {
                    val (answer, elapsed) = requireNotNull(screen).send(vm, question)
                    val ok = when {
                        group != "fallback" -> answer.cards.joinToString("") { it.action!!.venueId!! } == expected
                        question.startsWith("Đến sân") -> answer.actions.singleOrNull()?.kind?.name == "OPEN_MY_BOOKINGS"
                        else -> answer.cards.joinToString("") { it.action!!.venueId!! } == "bac" &&
                            answer.text.contains("Tìm sân")
                    }
                    android.util.Log.i("DuBaiQA", "group=$group ms=$elapsed correct=$ok frame=true")
                    check(ok && elapsed <= 10000)
                }
                if (sampleApi != null && remote == null) {
                    repeat(5) {
                        sample("direct", "Đề xuất 1 sân cho tôi đánh", "b")
                        sample("direct", "Đề xuất 1 sân cho tôi đánh đi", "b")
                        sample("direct", "Tìm sân ở Quận 12", "ba")
                        sample("follow", "Dưới 100k/giờ", "a")
                        sample("fallback", "Nay đánh đâu cho vui, ưu tiên chỗ được khen nhiều?", "")
                        sample("fallback", "Đến sân rồi thì đưa gì để họ biết mình đã đặt?", "")
                        // Keep each round independent of the prior district and message cap.
                        if (it < 4) {
                            withContext(Dispatchers.Main) { vm.clearHistory() }
                            vm.uiState.first { state -> state.messages.isEmpty() && !state.clearing }
                        }
                    }
                    assertEquals(0, calls)
                    return@withTimeout
                }
                if (remote != null) {
                    val text = listOf(
                        "Đến sân rồi thì đưa gì để họ biết mình đã đặt?",
                        "Nay đánh đâu cho vui, ưu tiên chỗ được khen nhiều?",
                        "Muốn xem vị trí các sân trên bản đồ thì làm thế nào?",
                        "Muốn đánh cầu ở Quận 12, chỗ nào được đánh giá tốt nhỉ?",
                    )[index]
                    val (answer, elapsed) = requireNotNull(screen).send(vm, text)
                    val reply = checkNotNull(remote.last) {
                        // Record the actual frame even when an offline guide replaced the expected model reply.
                        val group = if (index % 2 == 0) "GUIDE" else "SEARCH"
                        val recovered = when (index) {
                            0 -> answer.actions.singleOrNull()?.kind == AssistantActionKind.OPEN_MY_BOOKINGS
                            2 -> answer.actions.singleOrNull()?.kind == AssistantActionKind.OPEN_SEARCH
                            else -> answer.cards.joinToString("") { it.action!!.venueId!! } ==
                                (if (index == 1) "bac" else "ba")
                        }
                        // A useful fallback is still a failed Gemini probe.
                        android.util.Log.i("DuBaiQA", "group=$group ms=$elapsed correct=false frame=true recovered=$recovered")
                        "No provider reply for probe $index"
                    }
                    assertEquals("GENERATED", reply.source)
                    assertNull(reply.missingField)
                    assertFalse(answer.fromUser)
                    if (index % 2 == 0) {
                        assertEquals(AssistantIntent.GUIDE, reply.intent)
                        assertEquals(if (index == 0) "QR" else "MAP", reply.guideTopic)
                        assertTrue(reply.evidenceIds.isNotEmpty())
                        assertEquals(if (index == 0) AssistantActionKind.OPEN_MY_BOOKINGS else AssistantActionKind.OPEN_SEARCH,
                            answer.actions.single().kind)
                        assertTrue(!reply.answerText.isNullOrBlank() && answer.text == reply.answerText)
                    } else {
                        assertEquals(AssistantIntent.SEARCH, reply.intent)
                        assertEquals(if (index == 1) "bac" else "ba", answer.cards.joinToString("") { it.action!!.venueId!! })
                    }
                    android.util.Log.i("DuBaiQA", "group=${reply.intent} ms=$elapsed correct=true support=${reply.supportId} frame=true")
                    check(elapsed <= 10000)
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
