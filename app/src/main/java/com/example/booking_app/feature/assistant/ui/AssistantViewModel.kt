package com.example.booking_app.feature.assistant.ui

import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.core.assistant.AssistantMode
import com.example.booking_app.core.assistant.AssistantScope
import com.example.booking_app.core.assistant.AssistantVisibilityPolicy
import com.example.booking_app.core.session.*
import com.example.booking_app.feature.assistant.domain.*
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** Shared by the activity: dismissing the dialog does not restart a request or discard context. */
data class AssistantUiState(
    val initialized: Boolean = false, val usageKnown: Boolean = false, val sessionGeneration: Long = 0, val guidesReady: Boolean = false, val available: Boolean = false, val guest: Boolean = true, val phase: AssistantPhase = AssistantPhase.IDLE,
    val messages: List<AssistantMessage> = emptyList(), val usage: AssistantUsage = AssistantUsage(),
    val error: String? = null, val clearing: Boolean = false, val clearFailed: Boolean = false, val historyFailed: Boolean = false,
    val mode: AssistantMode = AssistantMode.PLAYER,
    val venueChoices: List<AssistantVenueChoice> = emptyList(),
    val accessDenied: Boolean = false,
)
data class AssistantNavigation(
    val action: AssistantAction,
    val correlation: AssistantCorrelation?,
    val guestEpoch: Long,
    val dialogGeneration: Long,
)

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val api: AssistantApi,
    private val history: AssistantHistory,
    private val reader: AssistantReader,
    private val guideProvider: AssistantGuideProvider,
    private val session: SessionManager,
    private val modes: AppModeController,
    private val operations: AssistantHistoryOperationCoordinator,
    private val operationsPresentation: AssistantOperationsPresentation,
) : ViewModel() {
    private val state = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = state.asStateFlow()
    private val navigation = Channel<AssistantNavigation>(Channel.BUFFERED)
    val effects = navigation.receiveAsFlow()
    private var usageJob: Job? = null
    private var usageVersion = 0L
    private var guides: GuideAssistantUseCase? = null
    private var context = AssistantContext()
    private var patch = AssistantPatch()
    private val graph = MutableStateFlow<AssistantMode?>(null)
    private val deniedScope = MutableStateFlow<AssistantScope?>(null)
    private var scope: AssistantScope? = null
    private val uid: String? get() = scope?.uid
    private var lastAccount: String? = null
    private var managementRequest: Job? = null
    private var venuePrompt: Pair<AssistantCorrelation, String>? = null
    private var guestEpoch = 0L
    private var dialogGeneration = 0L
    private var guestConversation = java.util.UUID.randomUUID().toString()

    init {
        viewModelScope.launch {
            try { guides = GuideAssistantUseCase(guideProvider.catalog()); state.update { it.copy(guidesReady = true) } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { state.update { it.copy(error = "Chưa tải được hướng dẫn.") } }
        }
        viewModelScope.launch {
            combine(session.sessionState, modes.mode, graph, deniedScope) { s, mode, currentGraph, denied ->
                val candidate = AssistantVisibilityPolicy.scope(s, mode, currentGraph)
                Triple(candidate to (candidate != null && candidate == denied), (s as? SessionState.SignedIn)?.uid, (s as? SessionState.SignedOut)?.reason)
            }.distinctUntilChanged().collectLatest { (access, account, signOutReason) ->
                val (candidate, accessDenied) = access
                val next = candidate.takeUnless { accessDenied }
                val nextUid = next?.uid
                val oldUid = lastAccount
                if (account != null || session.sessionState.value is SessionState.SignedOut) lastAccount = account
                val denied = deniedScope.value
                val signedIn = session.sessionState.value as? SessionState.SignedIn
                if (denied != null && (signedIn?.uid != denied.uid || signedIn?.managementAuthorized != true)) deniedScope.value = null
                usageJob?.cancel(); usageJob = null; usageVersion++
                managementRequest?.cancel()
                venuePrompt = null
                guestEpoch++; context = AssistantContext(); patch = AssistantPatch()
                guestConversation = java.util.UUID.randomUUID().toString()
                scope = next
                val currentMode = candidate?.mode ?: AssistantMode.PLAYER
                state.value = AssistantUiState(
                    initialized = true, sessionGeneration = guestEpoch, available = next != null,
                    guest = candidate?.uid == null, guidesReady = guides != null, mode = currentMode,
                    accessDenied = accessDenied,
                    phase = if (accessDenied) AssistantPhase.FAILED else AssistantPhase.IDLE,
                    error = if (accessDenied) operationsPresentation.error(currentMode, "ASSISTANT_FORBIDDEN") else null,
                )
                if (signOutReason == SignOutReason.ACCOUNT_DELETED && oldUid != null) {
                    withContext(NonCancellable) {
                        val failed = AssistantMode.entries.map { mode -> runCatching { history.clear(oldUid, mode) } }
                            .any { it.isFailure }
                        if (failed) state.update { it.copy(error = "Chưa xóa được lịch sử trên thiết bị.") }
                    }
                }
                operations.activate(nextUid, currentMode)
                if (nextUid != null) {
                    val current = operations.current(nextUid)
                    try {
                        val messages = history.load(nextUid, currentMode)
                        if (current != null && valid(current)) state.update { it.copy(messages = messages) }
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { if (current != null && valid(current)) state.update { it.copy(historyFailed = true, error = "Không đọc được lịch sử. Hãy xóa lịch sử để tiếp tục.") } }
                    refreshUsage()
                }
            }
        }
    }
    fun setGraph(mode: AssistantMode?) { graph.value = mode }
    fun canShow() = scope != null && scope == liveScope() && state.value.available

    private fun liveScope() = AssistantVisibilityPolicy.scope(session.sessionState.value, modes.mode.value, graph.value)
        ?.takeUnless { it == deniedScope.value }

    private fun valid(c: AssistantCorrelation): Boolean {
        val requested = AssistantScope(c.uid, c.mode)
        return scope == requested && liveScope() == requested && operations.isCurrent(c) &&
            state.value.available && !state.value.clearing && !state.value.clearFailed
    }

    fun refreshUsage() {
        val currentScope = scope?.takeIf { it.mode == AssistantMode.PLAYER && it == liveScope() } ?: return
        val account = currentScope.uid ?: return
        if (usageJob?.isActive == true) return
        val generation = state.value.sessionGeneration
        val version = ++usageVersion
        usageJob = viewModelScope.launch {
            try {
                val usage = api.usage()
                // Quota belongs to the account, not a conversation revision. A newer parse result wins.
                if (scope == currentScope && liveScope() == currentScope && state.value.available &&
                    state.value.sessionGeneration == generation && version == usageVersion)
                    state.update { it.copy(usage = usage, usageKnown = true) }
            }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Guide buttons remain available when usage cannot be refreshed. */ }
        }
    }
    fun send(text: String) {
        val currentScope = scope?.takeIf { it == liveScope() } ?: return
        val account = currentScope.uid ?: return
        if (!state.value.available || state.value.clearing || state.value.clearFailed || state.value.historyFailed) return
        if (!AssistantInput.valid(text)) { state.update { it.copy(error = "Nhập từ 1 đến 1.000 ký tự.") }; return }
        if (currentScope.mode != AssistantMode.PLAYER) {
            sendOperations(currentScope, text.trim())
            return
        }
        if ((state.value.usage.lockedUntil ?: 0) > System.currentTimeMillis()) {
            state.update { it.copy(error = "Ô nhập đang tạm khóa. Bạn vẫn dùng được các nút hướng dẫn.") }; return
        }
        viewModelScope.launch {
            val current = runCatching { operations.newRequest(account) }.getOrNull() ?: return@launch
            val deadline = System.nanoTime() + 15_000_000_000L
            suspend fun <T> withinDeadline(block: suspend () -> T): T {
                val remaining = (deadline - System.nanoTime()) / 1_000_000
                if (remaining <= 0) throw AssistantFailure("MODEL_TIMEOUT")
                return withTimeout(remaining) { block() }
            }
            val base = patch
            val requestContext = context
            try {
                if (current.mode != currentScope.mode || !valid(current)) return@launch
                val user = AssistantMessage(conversationId = current.conversationId, fromUser = true, text = AssistantInput.redact(text.trim()))
                if (!history.append(current, user)) return@launch
                operations.ifCurrent(current) { if (valid(current)) state.update { it.copy(messages = (it.messages + user).takeLast(50), phase = AssistantPhase.SUBMITTING, error = null) } }
                val previousVenueIds = state.value.messages.asSequence().filter { !it.fromUser && it.conversationId == current.conversationId }
                    .flatMap { it.cards.asSequence() }.mapNotNull { it.action?.venueId }.take(150).toSet()
                val searchOptions = AssistantSearchHints.options(text, previousVenueIds)
                if (AssistantSearchHints.isGenericSuggestion(text)) {
                    val recommendation = (if (requestContext.intent in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING)) base else AssistantPatch()).copy(sort = "RATING")
                    val result = withinDeadline { reader.search(recommendation, searchOptions) }
                    operations.ifCurrent(current) { if (valid(current)) { patch = recommendation; context = AssistantContext.of(AssistantIntent.SEARCH, null, recommendation) } }
                    accept(current, result); return@launch
                }
                if (AssistantSearchHints.isOtherSuggestion(text) && requestContext.intent in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING)) {
                    val result = withinDeadline { reader.search(base, searchOptions) }
                    accept(current, result); return@launch
                }
                val fixed = guides?.forText(text.trim())
                if (fixed != null) { accept(current, fixed); return@launch }
                val local = AssistantLocalCommands.action(text)
                if (local != null) {
                    val result = if (local == AssistantActionKind.OPEN_SEARCH && AssistantSearchHints.opensSearchScreen(text)) {
                        AssistantPresentation.create("Mở Tìm sân để xem danh sách và bản đồ cơ sở.", actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)), sourceVersion = "020")
                    } else if (local == AssistantActionKind.OPEN_SEARCH) withinDeadline { reader.search(AssistantPatch(), searchOptions) } else withinDeadline { reader.myBookings(null) }
                    operations.ifCurrent(current) { if (valid(current)) { patch = AssistantPatch(); context = if (local == AssistantActionKind.OPEN_SEARCH) AssistantContext(intent = AssistantIntent.SEARCH) else AssistantContext() } }
                    accept(current, result); return@launch
                }
                if (state.value.usageKnown && !state.value.usage.serviceAvailable) {
                    accept(current, AssistantPresentation.create(
                        "DuBai đang hỗ trợ bằng hướng dẫn có sẵn. Bạn có thể chọn một chủ đề bên dưới hoặc mở Tìm sân, Lịch đặt để tiếp tục.",
                        actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH), AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)), sourceVersion = "assistant-guide-1"))
                    return@launch
                }
                val reply = withinDeadline { api.parse(AssistantRequest(requestId = current.requestId, conversationId = current.conversationId,
                    contextRevision = current.contextRevision, text = text.trim(), context = requestContext)) }
                if (!valid(current) || !current.accepts(reply)) return@launch
                operations.ifCurrent(current) { if (valid(current)) { usageVersion++; state.update { it.copy(usage = reply.usage, usageKnown = true, phase = AssistantPhase.READING) } } }
                val merged = base.merge(reply.patch)
                val result = if (reply.status == "PENDING") {
                    AssistantPresentation.create("Yêu cầu vẫn đang được xử lý. Không gửi lại ngay vì có thể dùng một lượt AI mới.", sourceVersion = "023")
                } else if (reply.missingField != null) {
                    AssistantPresentation.create(question(reply.missingField), sourceVersion = "023")
                } else when (reply.intent) {
                    AssistantIntent.GUIDE -> guides?.grounded(reply) ?: guides?.topic(reply.guideTopic ?: "HELP") ?: fallback()
                    AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING -> withinDeadline { reader.search(merged, searchOptions) }
                    AssistantIntent.MY_BOOKINGS, AssistantIntent.BOOKING_STATUS -> withinDeadline { reader.myBookings(merged.period) }
                    AssistantIntent.POLICY -> guides?.topic("CANCEL") ?: fallback()
                    AssistantIntent.OFF_TOPIC -> AssistantPresentation.create("Trợ lý chỉ hỗ trợ tính năng trong SmashNow. Bạn muốn tìm sân, xem lịch đặt hay xem cách dùng app?", sourceVersion = "023")
                    AssistantIntent.UNCLEAR -> fallback()
                }
                if (!valid(current)) return@launch
                operations.ifCurrent(current) { if (valid(current)) { patch = merged; context = AssistantContext.of(reply.intent, reply.missingField, merged).copy(guideTopic = reply.guideTopic) } }
                accept(current, result)
            } catch (_: TimeoutCancellationException) {
                operations.ifCurrent(current) { if (valid(current)) state.update { it.copy(phase = AssistantPhase.FAILED, error = "Yêu cầu đã hết thời gian. Gửi lại có thể sử dụng một lượt AI mới.") } }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (com.example.booking_app.BuildConfig.DEBUG) android.util.Log.w("DuBai", "request failure: " + ((e as? AssistantFailure)?.code ?: e.javaClass.simpleName))
                operations.ifCurrent(current) {
                    if (valid(current)) state.update { it.copy(phase = AssistantPhase.FAILED, error = errorText(e)) }
                }
            }
        }
    }
    private fun sendOperations(requestScope: AssistantScope, text: String, venueId: String? = null) {
        val account = requestScope.uid ?: return
        managementRequest?.cancel()
        managementRequest = viewModelScope.launch {
            if (requestScope != liveScope()) return@launch
            val current = runCatching { operations.newRequest(account) }.getOrNull() ?: return@launch
            if (current.mode != requestScope.mode || !valid(current)) return@launch
            venuePrompt = null
            val question = if (venueId == null) AssistantMessage(
                conversationId = current.conversationId, fromUser = true, text = AssistantInput.redact(text),
            ) else null
            state.update {
                val messages = if (question != null) (it.messages + question).takeLast(50) else it.messages
                it.copy(messages = messages, phase = AssistantPhase.SUBMITTING, error = null, venueChoices = emptyList())
            }
            try {
                val request = AssistantOperationsRequest(
                    current.mode, text, current.requestId, current.conversationId, current.contextRevision, venueId,
                )
                withTimeout(15_000) {
                    val reply = api.lookup(request)
                    if (!valid(current) || !reply.matches(request)) return@withTimeout
                    val result = reply.operations
                    state.update { it.copy(phase = AssistantPhase.READING) }
                    val presentation = operationsPresentation.answer(current.mode, result)
                    if (!valid(current)) return@withTimeout
                    // Recheck venue authority after the source read and before displaying the summary.
                    if (result.venue != null) {
                        val target = requireNotNull(presentation.actions.firstOrNull())
                        if (!api.authorize(target)) throw AssistantFailure("ASSISTANT_VENUE_UNAVAILABLE")
                    }
                    if (!valid(current)) return@withTimeout
                    val choosingVenue = result.status == AssistantOperationsStatus.SELECT_VENUE && current.mode == AssistantMode.OWNER
                    if (choosingVenue) {
                        venuePrompt = current to text
                        state.update { it.copy(venueChoices = result.choices.distinctBy { venue -> venue.id }) }
                    }
                    // Keep free text and operational snapshots in the current session only.
                    val keepGuide = result.status in setOf(AssistantOperationsStatus.GUIDE, AssistantOperationsStatus.UNCLEAR)
                    accept(current, presentation, persist = keepGuide)
                }
            } catch (e: TimeoutCancellationException) {
                if (valid(current)) state.update {
                    it.copy(phase = AssistantPhase.FAILED, error = operationsPresentation.error(current.mode, null))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                managementError(current, e)
            }
        }
    }

    fun chooseVenue(venueId: String, generation: Long) {
        val (request, text) = venuePrompt ?: return
        val requestScope = scope ?: return
        if (state.value.sessionGeneration == generation && valid(request) && state.value.venueChoices.any { it.id == venueId }) {
            sendOperations(requestScope, text, venueId)
        }
    }

    private fun managementError(c: AssistantCorrelation, error: Exception) {
        if (!valid(c)) return
        val code = (error as? AssistantFailure)?.code
        if (code in setOf("ASSISTANT_FORBIDDEN", "ACCOUNT_LOCKED", "ACCOUNT_DELETING")) {
            deniedScope.value = AssistantScope(c.uid, c.mode)
            return
        }
        state.update { it.copy(phase = AssistantPhase.FAILED, error = operationsPresentation.error(c.mode, code)) }
    }

    private suspend fun accept(c: AssistantCorrelation, result: AssistantPresentation, persist: Boolean = true) {
        if (!valid(c)) return
        val source = if (result.checkedAtMillis == null) "" else "\nCập nhật: ${AssistantDisplay.time(result.checkedAtMillis)}" + if (result.complete) "" else "\nDữ liệu chỉ bao phủ phần đã tải."
        val message = AssistantMessage(conversationId = c.conversationId, fromUser = false,
            text = AssistantInput.truncate(result.text + source, 600), cards = result.cards, actions = result.actions)
        if (persist && !history.append(c, message)) return
        operations.ifCurrent(c) { if (valid(c)) state.update { it.copy(messages = (it.messages + message).takeLast(50), phase = AssistantPhase.READY, error = null) } }
    }
    fun guide(topic: String) {
        val result = guides?.topic(topic) ?: return
        val currentScope = scope?.takeIf { it == liveScope() && it.mode == AssistantMode.PLAYER } ?: return
        viewModelScope.launch {
            if (currentScope != scope || currentScope != liveScope()) return@launch
            val account = uid
            if (account == null || state.value.clearing || state.value.clearFailed || state.value.historyFailed) {
                val message = AssistantMessage(conversationId = guestConversation, fromUser = false, text = result.text, actions = result.actions)
                state.update { it.copy(messages = (it.messages + message).takeLast(50)) }
            } else {
                val c = runCatching { operations.newRequest(account) }.getOrNull() ?: return@launch
                try { accept(c, result) } catch (e: CancellationException) { throw e }
                catch (_: Exception) { if (valid(c)) state.update { it.copy(error = "Chưa lưu được lịch sử.", historyFailed = true) } }
            }
        }
    }

    fun managementGuide(target: AssistantActionKind? = null, checkIn: Boolean = false) {
        val currentScope = scope?.takeIf { it.mode != AssistantMode.PLAYER && it == liveScope() } ?: return
        val account = currentScope.uid ?: return
        if (target != null && target.mode != currentScope.mode) return
        viewModelScope.launch {
            if (currentScope != scope || currentScope != liveScope()) return@launch
            val c = runCatching { operations.newRequest(account) }.getOrNull() ?: return@launch
            if (c.mode != currentScope.mode || !valid(c)) return@launch
            venuePrompt = null
            state.update { it.copy(venueChoices = emptyList()) }
            val guide = operationsPresentation.guide(c.mode, target, checkIn)
            try { accept(c, guide, persist = !state.value.historyFailed) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { managementError(c, e) }
        }
    }

    fun newConversation() {
        if (state.value.clearing || state.value.clearFailed || state.value.historyFailed) return
        val currentScope = scope ?: return
        viewModelScope.launch {
            if (currentScope != liveScope()) return@launch
            val fresh = currentScope.uid?.let { runCatching { operations.newConversation(it) }.getOrNull() }
            guestEpoch++; guestConversation = java.util.UUID.randomUUID().toString()
            patch = AssistantPatch(); context = AssistantContext(); venuePrompt = null
            state.update { it.copy(phase = AssistantPhase.IDLE, error = null, venueChoices = emptyList()) }
            if (fresh != null && valid(fresh)) {
                if (fresh.mode == AssistantMode.PLAYER) guides?.topic("HELP")?.let { accept(fresh, it) }
                else accept(fresh, operationsPresentation.guide(fresh.mode))
            }
        }
    }
    fun clearHistory(expectedSessionGeneration: Long? = null) {
        if (!state.value.available || state.value.clearing || (expectedSessionGeneration != null && expectedSessionGeneration != state.value.sessionGeneration)) return
        val currentScope = scope?.takeIf { it == liveScope() } ?: return
        val account = currentScope.uid
        val generation = state.value.sessionGeneration
        state.update { it.copy(clearing = true, error = null) }
        viewModelScope.launch {
            try {
                if (account != null) history.clear(account, currentScope.mode)
                if (scope != currentScope || liveScope() != currentScope || state.value.sessionGeneration != generation) return@launch
                guestEpoch++; patch = AssistantPatch(); context = AssistantContext(); venuePrompt = null
                state.update { it.copy(messages = emptyList(), clearing = false, clearFailed = false, historyFailed = false, phase = AssistantPhase.IDLE, venueChoices = emptyList()) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (scope == currentScope && liveScope() == currentScope && state.value.sessionGeneration == generation) state.update { it.copy(clearing = false, clearFailed = true, error = "Chưa xóa được lịch sử. Hãy thử xóa lại.") } }
        }
    }
    fun open(action: AssistantAction) {
        val currentScope = scope?.takeIf { it == liveScope() && it.mode == action.kind.mode } ?: return
        if (action.kind == AssistantActionKind.OPEN_GUIDE) { guide(action.guideTopic ?: "HELP"); return }
        if (!state.value.available || state.value.clearing) return
        val dialog = dialogGeneration
        viewModelScope.launch {
            if (currentScope != liveScope() || dialog != dialogGeneration) return@launch
            val account = currentScope.uid
            if (account == null) {
                if (action.kind in setOf(AssistantActionKind.OPEN_SEARCH, AssistantActionKind.OPEN_MY_BOOKINGS))
                    navigation.send(AssistantNavigation(action, null, guestEpoch, dialog))
                return@launch
            }
            val c = runCatching { operations.newRequest(account) }.getOrNull() ?: return@launch
            if (c.mode != currentScope.mode || !valid(c) || dialog != dialogGeneration) return@launch
            venuePrompt = null
            state.update {
                if (c.mode == AssistantMode.PLAYER) it.copy(venueChoices = emptyList())
                else it.copy(venueChoices = emptyList(), phase = AssistantPhase.READING, error = null)
            }
            try {
                val authorized = if (c.mode == AssistantMode.PLAYER) reader.validateAction(action) else api.authorize(action)
                if (authorized && valid(c)) operations.ifCurrent(c) {
                    if (valid(c)) {
                        state.update { it.copy(phase = AssistantPhase.READY, error = null) }
                        if (dialog == dialogGeneration) navigation.trySend(AssistantNavigation(action, c, guestEpoch, dialog))
                    }
                } else if (valid(c)) state.update {
                    it.copy(phase = AssistantPhase.FAILED, error = "Dữ liệu đã thay đổi hoặc bạn không có quyền mở mục này.")
                }
            } catch (e: TimeoutCancellationException) {
                if (c.mode != AssistantMode.PLAYER) managementError(c, e)
                else if (valid(c)) state.update { it.copy(error = "Chưa kiểm tra được dữ liệu. Hãy thử lại.") }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (c.mode != AssistantMode.PLAYER) managementError(c, e)
                else if (valid(c)) state.update { it.copy(error = "Chưa kiểm tra được dữ liệu. Hãy thử lại.") }
            }
        }
    }
    fun dismissed() { dialogGeneration++ }

    fun accepts(effect: AssistantNavigation) = effect.dialogGeneration == dialogGeneration &&
        if (effect.correlation != null) valid(effect.correlation)
        else scope == AssistantScope(null, AssistantMode.PLAYER) && scope == liveScope() &&
            effect.guestEpoch == guestEpoch && state.value.available

    fun navigationFailed(effect: AssistantNavigation, message: String) {
        if (accepts(effect)) state.update { it.copy(phase = AssistantPhase.FAILED, error = message) }
    }

    private fun fallback() = AssistantPresentation.create("Bạn muốn tìm sân, xem lịch đặt hay xem hướng dẫn sử dụng?", actions = listOf(
        AssistantAction(AssistantActionKind.OPEN_SEARCH), AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)), sourceVersion = "023")
    private fun question(field: String) = when (field) {
        "date" -> "Bạn muốn đặt ngày nào?"; "time" -> "Bạn muốn chơi từ mấy giờ đến mấy giờ? Hãy ghi rõ sáng hoặc tối."
        "priceUnit" -> "Ngân sách bạn nói là cho mỗi giờ hay tổng cả buổi?"; "venue" -> "Bạn muốn chọn cơ sở nào?"
        "court" -> "Bạn muốn chọn sân số mấy trong cơ sở?"; else -> "Bạn muốn tìm sân, xem lịch đặt hay xem cách dùng app?"
    }
    private fun errorText(error: Exception): String = when ((error as? AssistantFailure)?.code) {
        "OFF_TOPIC_LOCKED" -> "Ô nhập đang tạm khóa vì nhiều câu ngoài phạm vi. Các nút hướng dẫn vẫn dùng được."
        "DAILY_TURN_LIMIT" -> "Bạn đã dùng hết lượt AI hôm nay. Lượt đặt lại lúc 00:00 giờ Việt Nam."
        "TOKEN_BUDGET_LIMIT" -> "Bạn đã dùng hết ngân sách AI hôm nay. Các chức năng trong app vẫn dùng được."
        "SERVICE_BUDGET_LIMIT", "MODEL_UNAVAILABLE", "MODEL_CAPABILITY_CHANGED" -> "AI hiện chưa khả dụng. Bạn vẫn có thể dùng hướng dẫn và mở chức năng trong app."
        "RATE_LIMITED" -> "Bạn gửi hơi nhanh. Hãy chờ một lát rồi thử lại."
        else -> "Chưa thể xử lý. Gửi lại có thể sử dụng một lượt AI mới. Bạn vẫn có thể chọn hướng dẫn."
    }
}
