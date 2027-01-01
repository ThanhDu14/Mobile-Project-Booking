package com.example.booking_app.feature.assistant.ui

import dagger.hilt.android.lifecycle.HiltViewModel
import com.example.booking_app.R
import com.example.booking_app.core.network.AppError
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.core.session.*
import com.example.booking_app.feature.assistant.domain.*
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Shared by the activity: dismissing the dialog does not restart a request or discard context. */
data class AssistantUiState(
    val initialized: Boolean = false, val usageUnavailable: Boolean = false, val usageKnown: Boolean = false, val sessionGeneration: Long = 0, val guidesReady: Boolean = false, val available: Boolean = false, val guest: Boolean = true, val phase: AssistantPhase = AssistantPhase.IDLE,
    val messages: List<AssistantMessage> = emptyList(), val usage: AssistantUsage = AssistantUsage(),
    val suggestions: List<String> = emptyList(), val canCheckPending: Boolean = false,
    val retryText: String? = null, val retryEnabled: Boolean = true, val notice: Int? = null,
    val error: String? = null, val clearing: Boolean = false, val clearFailed: Boolean = false, val historyFailed: Boolean = false,
)
data class AssistantNavigation(val action: AssistantAction, val correlation: AssistantCorrelation?, val guestEpoch: Long)

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val api: AssistantApi,
    private val history: AssistantHistory,
    private val reader: AssistantReader,
    private val guideProvider: AssistantGuideProvider,
    private val session: SessionManager,
    modes: AppModeController,
    private val operations: AssistantHistoryOperationCoordinator,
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
    private var pendingAmbiguousTime: AssistantSmartRules.AmbiguousTimeRange? = null
    private var lastVenueInfoAspects: Set<VenueInfoAspect>? = null
    private var lastReviewSentiment: ReviewSentiment = ReviewSentiment.ALL
    private var uid: String? = null
    private var guestEpoch = 0L
    private var guestConversation = java.util.UUID.randomUUID().toString()

    init {
        viewModelScope.launch {
            state.map { it.sessionGeneration to it.usage.lockedUntil }.distinctUntilChanged()
                .collectLatest { (generation, until) ->
                    if (until == null) return@collectLatest
                    val wait = until - System.currentTimeMillis()
                    if (wait > 0) kotlinx.coroutines.delay(wait)
                    state.update { current ->
                        if (current.sessionGeneration != generation || current.usage.lockedUntil != until) current
                        else current.copy(usage = current.usage.copy(lockedUntil = null))
                    }
                }
        }
        viewModelScope.launch {
            try { guides = GuideAssistantUseCase(guideProvider.catalog()); state.update { it.copy(guidesReady = true) } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { state.update { it.copy(error = "Chưa tải được hướng dẫn.") } }
        }
        viewModelScope.launch {
            combine(session.sessionState, modes.mode) { s, mode -> s to mode }
                .distinctUntilChangedBy { (s, mode) ->
                    val usable = mode == AppMode.PLAYER && (s is SessionState.SignedIn || s is SessionState.SignedOut)
                    Triple((s as? SessionState.SignedIn)?.uid?.takeIf { usable }, (s as? SessionState.SignedIn)?.appRole, usable)
                }.collectLatest { (s, mode) ->
                val available = mode == AppMode.PLAYER && (s is SessionState.SignedIn || s is SessionState.SignedOut)
                val nextUid = (s as? SessionState.SignedIn)?.uid?.takeIf { available }
                val oldUid = uid
                usageJob?.cancel(); usageJob = null; usageVersion++
                retryUntil = 0L; sendRevision++; turnJob?.cancel(); sending = false; forgetPending()
                guestEpoch++; context = AssistantContext(); patch = AssistantPatch(); pendingAmbiguousTime = null
                lastVenueInfoAspects = null; lastReviewSentiment = ReviewSentiment.ALL
                guestConversation = java.util.UUID.randomUUID().toString()
                uid = nextUid
                state.value = AssistantUiState(initialized = true, sessionGeneration = guestEpoch, available = available, guest = nextUid == null, guidesReady = guides != null)
                if (s is SessionState.SignedOut && s.reason == SignOutReason.ACCOUNT_DELETED && oldUid != null) {
                    try { history.clear(oldUid) }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { state.update { it.copy(error = "Chưa xóa được lịch sử trên thiết bị.", clearFailed = true) } }
                }
                operations.activate(nextUid)
                if (nextUid != null) {
                    val current = operations.current(nextUid)
                    try {
                        val messages = history.load(nextUid)
                        if (current != null && valid(current)) state.update { it.copy(messages = messages) }
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { if (current != null && valid(current)) state.update { it.copy(historyFailed = true, error = "Không đọc được lịch sử. Hãy xóa lịch sử để tiếp tục.") } }
                    refreshUsage()
                }
            }
        }
    }
    private fun valid(c: AssistantCorrelation) = uid == c.uid && session.currentUid() == c.uid && operations.isCurrent(c) &&
        state.value.available && !state.value.clearing && !state.value.clearFailed

    fun refreshUsage() {
        val account = uid ?: return
        if (usageJob?.isActive == true) return
        val generation = state.value.sessionGeneration
        val version = ++usageVersion
        usageJob = viewModelScope.launch {
            try {
                val usage = withTimeoutOrNull(9_000) { api.usage() } ?: throw AssistantFailure("MODEL_TIMEOUT")
                // Quota belongs to the account, not a conversation revision. A newer parse result wins.
                if (uid == account && session.currentUid() == account && state.value.available &&
                    state.value.sessionGeneration == generation && version == usageVersion)
                    state.update { it.copy(usage = usage, usageKnown = true, usageUnavailable = false) }
            }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (version == usageVersion && generation == state.value.sessionGeneration) {
                    state.update { it.copy(usageUnavailable = true) }
                }
            }
        }
    }
    private var retryUntil = 0L
    private var sending = false
    private var pendingTurn: Turn? = null
    private data class Turn(
        val current: AssistantCorrelation, val text: String,
        val base: AssistantPatch, val searchOptions: AssistantSearchOptions, val lastHourly: Long?,
        // A disconnected client can poll before the server has even recorded the request.
        val missingAfterNanos: Long = System.nanoTime() + 9_000_000_000L
    )
    private fun forgetPending() {
        pendingTurn = null
        state.update { it.copy(canCheckPending = false, suggestions = emptyList()) }
    }

    private var turnJob: Job? = null
    private var sendRevision = 0L

    fun send(text: String): Boolean {
        val account = uid ?: return false
        if (!state.value.available || state.value.clearing || state.value.clearFailed || state.value.historyFailed) return false
        if (!AssistantInput.valid(text)) { state.update { it.copy(error = "Nhập từ 1 đến 1.000 ký tự.") }; return false }
        if ((state.value.usage.lockedUntil ?: 0) > System.currentTimeMillis()) {
            state.update { it.copy(error = "Ô nhập đang tạm khóa. Bạn vẫn dùng được các nút hướng dẫn.") }; return false
        }
        if (sending) return false
        // Re-entering an unresolved question checks the original ID instead of spending a second turn.
        if (pendingTurn?.text?.trim() == text.trim()) {
            checkPending()
            return true
        }
        val deadline = System.nanoTime() + 9_000_000_000L
        val generation = state.value.sessionGeneration
        val revision = ++sendRevision
        sending = true
        forgetPending()
        turnJob = viewModelScope.launch {
            var started: AssistantCorrelation? = null
            try {
                val remaining = ((deadline - System.nanoTime()) / 1_000_000).coerceAtLeast(1L)
                val completed = withTimeoutOrNull(remaining) {
                    val current = try {
                        operations.newRequest(account)
                    } catch (_: IllegalStateException) {
                        return@withTimeoutOrNull true
                    }
                    started = current
                    submit(current, text)
                    true
                }
                if (completed == null && revision == sendRevision && uid == account &&
                    session.currentUid() == account && state.value.sessionGeneration == generation &&
                    !state.value.clearing && started?.let { valid(it) } != false) {
                    showInterrupted(text)
                }
            } finally {
                if (revision == sendRevision) sending = false
            }
        }
        return true
    }

    private fun Exception.connectionLost() =
        this is AppError.Network || this is AppError.Timeout || this is java.io.IOException ||
            (this is AssistantFailure && code == "SERVICE_UNAVAILABLE" && source == null)

    private fun showInterrupted(text: String, disconnected: Boolean = false) {
        val pending = pendingTurn != null
        state.update { it.copy(phase = AssistantPhase.FAILED, canCheckPending = pending,
            retryText = if (pending) null else text, retryEnabled = !pending,
            error = null, notice = when {
                !pending -> R.string.assistant_timeout_v2
                disconnected -> R.string.assistant_connection_pending
                else -> R.string.assistant_timeout_pending
            }) }
    }

    private fun Exception.requiresLogin() = this is AppError.NotSignedIn ||
        (this is AssistantFailure && (code == "UNAUTHENTICATED" || reason == "AUTH_REQUIRED"))

    private fun requireLogin() {
        forgetPending()
        state.update { it.copy(phase = AssistantPhase.FAILED, retryText = null, retryEnabled = false,
            notice = R.string.assistant_auth_v2, error = null) }
    }

    /** Reads only app-owned search data. Never widen a missing district or resend text. */
    private suspend fun searchFallback(
        current: AssistantCorrelation,
        query: AssistantSearchHints.FallbackSearch?,
        options: AssistantSearchOptions,
    ): AssistantPresentation? {
        if (query == null || !valid(current)) return null
        val result = try {
            withTimeoutOrNull(1_000L) {
                val area = query.districtNumber?.let {
                    reader.activeDistrictId(it) ?: return@withTimeoutOrNull null
                }
                if (!valid(current)) return@withTimeoutOrNull null
                val criteria = query.patch.copy(districtId = area ?: query.patch.districtId)
                if (criteria.priceUnit == AssistantPriceUnit.UNKNOWN) return@withTimeoutOrNull null
                criteria to reader.search(criteria, options)
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException || !currentCoroutineContext().isActive) throw e
            null
        } catch (e: Exception) {
            if (e.requiresLogin()) {
                if (valid(current)) requireLogin()
                return null
            }
            null
        }
        if (!valid(current)) return null
        if (result == null) return AssistantPresentation.create(
            "Trợ lý SmashNow chưa lấy được danh sách sân theo yêu cầu. Bạn có thể mở Tìm sân để kiểm tra trực tiếp.",
            actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)), sourceVersion = "020")
        val (criteria, found) = result
        operations.ifCurrent(current) {
            if (valid(current)) {
                patch = criteria
                context = AssistantContext.of(AssistantIntent.SEARCH, null, criteria)
            }
        }
        return AssistantPresentation.create(
            found.text,
            found.cards, found.actions, found.checkedAtMillis, found.sourceVersion, found.complete)
    }

    /** Câu đủ rõ thì tìm thẳng, không tốn lượt AI. Trả `false` khi còn chi tiết chưa hiểu. */
    private suspend fun understood(
        current: AssistantCorrelation, text: String, base: AssistantPatch, asked: AssistantContext,
        searching: Boolean, options: AssistantSearchOptions,
    ): Boolean {
        val query = AssistantFullQuery.parse(text) ?: return false
        if (!searching && (!query.mentionsCourt || query.criteria < 2)) return false
        val district = when {
            query.districtNumber != null -> reader.activeDistrictId(query.districtNumber) ?: return false
            query.place != null -> reader.namedDistrictId(query.place) ?: return false
            else -> null
        }
        // Quận mới kèm chữ "sân" là một yêu cầu mới; còn lại là sửa điều kiện đang có.
        val previous = if (!searching || (district != null && query.mentionsCourt)) AssistantPatch() else base
        val next = query.patch
        val sameDay = next.date == null || next.date == previous.date
        val merged = previous.copy(
            districtId = district ?: previous.districtId,
            venueQuery = previous.venueQuery.takeIf { district == null }, courtLabel = previous.courtLabel.takeIf { district == null },
            date = next.date ?: previous.date,
            startTime = next.startTime ?: previous.startTime.takeIf { sameDay || query.dayPart == null },
            endTime = next.endTime ?: previous.endTime.takeIf { sameDay || query.dayPart == null },
            priceMin = if (next.priceUnit != null) next.priceMin else previous.priceMin,
            priceMax = if (next.priceUnit != null) next.priceMax else previous.priceMax,
            priceUnit = next.priceUnit ?: previous.priceUnit, sort = next.sort ?: previous.sort ?: "RATING",
        )
        val pending = when {
            merged.priceUnit == AssistantPriceUnit.UNKNOWN -> "priceUnit"
            merged.date != null && merged.startTime == null -> "time"
            merged.startTime != null && merged.date == null -> "date"
            else -> null
        }
        val result = if (pending != null) AssistantPresentation.create(question(pending), sourceVersion = "023")
            else reader.search(merged, options)
        operations.ifCurrent(current) { if (valid(current)) {
            patch = merged
            context = AssistantContext.of(AssistantIntent.SEARCH, pending, merged)
                .copy(dayPart = if (pending == "time") query.dayPart ?: asked.dayPart else null)
        } }
        accept(current, result)
        return true
    }

    private suspend fun submit(current: AssistantCorrelation, text: String) {
        val startedAt = System.nanoTime()
        var source = "DIRECT"
        var displayed = "DIRECT"
        var providerTurn: Turn? = null
        var awaitingProvider = false
        var reading = false
        val freshSearch = AssistantSearchHints.startsDistrictSearch(text) || AssistantSmartRules.shouldResetContext(text)
        val base = if (freshSearch) AssistantPatch() else patch
        val recovery = AssistantSearchHints.rankedFallback(text, base) ?: AssistantWindowQuery.endingFallback(text)
        val requestContext = if (freshSearch) AssistantContext() else context
        val previousVenueIds = state.value.messages.asSequence().filter { !it.fromUser && it.conversationId == current.conversationId }
            .flatMap { it.cards.asSequence() }.mapNotNull { it.action?.venueId }.take(150).toSet()
        val searchOptions = AssistantSearchHints.options(text, previousVenueIds)
        try {
            if (!valid(current)) return
            val user = AssistantMessage(conversationId = current.conversationId, fromUser = true, text = AssistantInput.redact(text.trim()))
            if (!history.append(current, user)) return
            operations.ifCurrent(current) { if (valid(current)) state.update { it.copy(messages = (it.messages + user).takeLast(50), phase = AssistantPhase.SUBMITTING, error = null, retryText = null, notice = null) } }
            if (AssistantSmartRules.isGeneralBadmintonOffTopic(text) || AssistantSmartRules.isPromptInjectionOrOffTopic(text)) {
                accept(current, AssistantPresentation.create(
                    "Trợ lý chỉ hỗ trợ tính năng trong SmashNow. Bạn muốn tìm sân, xem lịch đặt hay xem cách dùng app?",
                    sourceVersion = "023",
                ))
                return
            }
            AssistantSmartRules.socialPhaticReply(text)?.let { reply ->
                accept(current, AssistantPresentation.create(reply, sourceVersion = "023"))
                return
            }
            AssistantSmartRules.outOfAreaReply(text)?.let { outOfArea ->
                operations.ifCurrent(current) { if (valid(current)) { patch = AssistantPatch(); context = AssistantContext() } }
                accept(current, outOfArea)
                return
            }
            AssistantSmartRules.invalidDurationReply(text)?.let { durationError ->
                accept(current, AssistantPresentation.create(durationError, sourceVersion = "040"))
                return
            }
            // Kiểm tra từ khóa quá khứ rõ ràng ("hôm qua", "tuần trước") và ngày không tồn tại ("30/2");
            // ngày cụ thể (vd "1/12/2026") được kiểm tra bằng AppClock trong DomainAssistantReader để tương thích cả test.
            if (AssistantFollowUp.bookingPeriod(text) == null && MyBookingsAssistantUseCase.period(text) == null) {
                AssistantSmartRules.staticInvalidBookingDateReply(text)?.let { dateError ->
                    accept(current, AssistantPresentation.create(dateError, sourceVersion = "040"))
                    return
                }
            }
            // Các câu hỏi nghiệp vụ/hướng dẫn tính năng rõ ràng (chủ sân, xóa tài khoản, giữ chỗ 5 phút, đặt nhiều sân con...)
            // phải được trả lời thẳng, không bị dính vào ngữ cảnh tìm sân cũ.
            guides?.forText(text.trim())?.takeIf {
                it.sourceVersion.substringAfter(':') in setOf(
                    "OWNER_ONBOARDING", "DELETE_ACCOUNT", "AUTH_METHODS", "PAYMENT_OPTIONS",
                    "HOLD_DURATION", "MULTI_COURT", "FAVORITE", "COMMUNITY", "NOTIFICATION",
                    "RESCHEDULE", "DROP_IN", "EN_HELP",
                )
            }?.let { featureGuide ->
                operations.ifCurrent(current) { if (valid(current)) { patch = AssistantPatch(); context = AssistantContext(intent = AssistantIntent.GUIDE) } }
                accept(current, featureGuide)
                return
            }
            if (tryDirectSmartRules(current, text, searchOptions)) return
            if (AssistantSearchHints.nearest(text)) {
                val criteria = AssistantPatch(sort = "NEAREST")
                val result = reader.search(criteria, searchOptions)
                operations.ifCurrent(current) { if (valid(current)) { patch = AssistantPatch(); context = AssistantContext.of(AssistantIntent.SEARCH, null, patch) } }
                accept(current, result); return
            }
            AssistantSmartRules.standaloneRankedSearch(text)?.let { ranked ->
                val result = reader.search(ranked, searchOptions)
                operations.ifCurrent(current) { if (valid(current)) { patch = ranked; context = AssistantContext.of(AssistantIntent.SEARCH, null, ranked) } }
                accept(current, result); return
            }
            AssistantSmartRules.recurringSearch(text, reader)?.let { recurringPatch ->
                val result = reader.search(recurringPatch, searchOptions)
                operations.ifCurrent(current) { if (valid(current)) { patch = recurringPatch; context = AssistantContext.of(AssistantIntent.SEARCH, null, recurringPatch) } }
                accept(current, result); return
            }
            if (AssistantSearchHints.randomPick(text)) {
                val criteria = AssistantPatch(sort = "RATING")
                val hasExplicitCount = Regex("""\b(1|mot|2|hai|3|ba) (?:san|co so|cho)\b""").containsMatchIn(AssistantSearchHints.normalize(text))
                val randomLimit = if (hasExplicitCount) searchOptions.limit else 1
                val result = reader.search(criteria, searchOptions.copy(limit = randomLimit, randomPick = true))
                operations.ifCurrent(current) { if (valid(current)) { patch = criteria; context = AssistantContext.of(AssistantIntent.SEARCH, null, criteria) } }
                accept(current, result); return
            }
            if (AssistantSmartRules.isExplicitFreshSuggestion(text)) {
                val fresh = AssistantPatch(sort = "RATING")
                val result = reader.search(fresh, searchOptions)
                operations.ifCurrent(current) { if (valid(current)) { patch = fresh; context = AssistantContext.of(AssistantIntent.SEARCH, null, fresh) } }
                accept(current, result); return
            }
            if (AssistantSearchHints.isGenericSuggestion(text) ||
                (AssistantSearchHints.isFollowUpCountSuggestion(text) && requestContext.intent in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING))) {
                val recommendation = (if (requestContext.intent in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING)) base else AssistantPatch()).copy(sort = "RATING")
                val result = reader.search(recommendation, searchOptions)
                operations.ifCurrent(current) { if (valid(current)) { patch = recommendation; context = AssistantContext.of(AssistantIntent.SEARCH, null, recommendation) } }
                accept(current, result); return
            }
            if (AssistantSearchHints.isOtherSuggestion(text) &&
                (requestContext.intent in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING) || previousVenueIds.isNotEmpty())) {
                val alternatives = base.copy(venueQuery = null, courtLabel = null)
                val result = reader.search(alternatives, searchOptions)
                operations.ifCurrent(current) { if (valid(current)) {
                    patch = alternatives
                    context = AssistantContext.of(AssistantIntent.SEARCH, null, alternatives)
                } }
                accept(current, result); return
            }
            val windowQuery = AssistantWindowQuery.parse(text)
            if (windowQuery != null) {
                val result = reader.search(windowQuery, searchOptions)
                operations.ifCurrent(current) {
                    if (valid(current)) {
                        patch = windowQuery
                        context = AssistantContext.of(AssistantIntent.SEARCH, null, windowQuery)
                    }
                }
                accept(current, result)
                return
            }
            AssistantWindowQuery.clarification(text)?.let { prompt ->
                accept(current, AssistantPresentation.create(prompt, sourceVersion = "040"))
                return
            }
            val lastCards = state.value.messages.lastOrNull {
                !it.fromUser && it.conversationId == current.conversationId
            }?.cards.orEmpty()
            PolicyAssistantUseCase.answer(text, lastCards, reader)?.let { answer ->
                if (valid(current)) {
                    patch = AssistantPatch()
                    context = AssistantContext(intent = AssistantIntent.POLICY)
                    accept(current, answer)
                }
                return
            }
            val period = AssistantFollowUp.bookingPeriod(text) ?: MyBookingsAssistantUseCase.period(text)
            if (period == null && AssistantFollowUp.asksCalendarDate(text)) {
                accept(current, AssistantPresentation.create("Ngày xem lịch không hợp lệ. Bạn kiểm tra lại ngày nhé.", sourceVersion = "060"))
                return
            }
            if (period != null) {
                val result = loadBookings(period)
                operations.ifCurrent(current) {
                    if (valid(current)) {
                        patch = AssistantPatch()
                        context = AssistantContext(intent = AssistantIntent.MY_BOOKINGS)
                    }
                }
                accept(current, result)
                return
            }
            val previousCards = state.value.messages.asSequence()
                .filter { !it.fromUser && it.conversationId == current.conversationId }
                .lastOrNull()?.cards.orEmpty()
                .takeIf { cards ->
                    cards.all { card ->
                        val action = card.action
                        action?.venueId != null && (action.kind == AssistantActionKind.OPEN_VENUE ||
                            action.kind == AssistantActionKind.OPEN_BOOKING_GRID)
                    }
                }
                .orEmpty()
            val searching = requestContext.intent in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING)
            val selectedCard = previousCards.singleOrNull()?.takeIf { it.title == base.venueQuery }
            // Giải đáp khung giờ 1–11 mơ hồ sáng/tối ở lượt trước (vd "9h-11h" -> "Buổi sáng").
            val pendingAmb = pendingAmbiguousTime
            val dayPartReply = if (pendingAmb != null) AssistantSmartRules.resolveDayPartReply(text) else null
            if (pendingAmb != null && dayPartReply != null) {
                pendingAmbiguousTime = null
                val resolved = pendingAmb.resolve(dayPartReply)
                if (resolved != null) {
                    val criteria = base.copy(
                        date = pendingAmb.date?.toString() ?: base.date,
                        startTime = resolved.first,
                        endTime = resolved.second,
                    )
                    val pending = if (criteria.date == null) "date" else null
                    val chosen = selectedCard?.takeIf { it.title == criteria.venueQuery }
                    val result = when {
                        pending != null -> AssistantPresentation.create(question(pending), cards = listOfNotNull(chosen), sourceVersion = "023")
                        chosen != null -> checkChosenVenue(criteria, chosen)
                        else -> reader.search(criteria, searchOptions)
                    }
                    operations.ifCurrent(current) {
                        if (valid(current)) {
                            patch = criteria
                            context = AssistantContext.of(AssistantIntent.SEARCH, pending, criteria)
                        }
                    }
                    accept(current, result); return
                }
            }
            if (pendingAmb != null) pendingAmbiguousTime = null
            if (tryVenueInfoAndQueries(current, text, base, previousCards, searchOptions)) return
            // A venue list also asks for a window, even without a server missingField.
            val awaitingWindow = searching && (requestContext.pendingField in setOf("time", "date") ||
                (requestContext.pendingField == "priceUnit" && selectedCard != null &&
                    (base.date == null || base.startTime == null || base.endTime == null)))
            val suggested = searching && requestContext.pendingField == null && previousCards.isNotEmpty() && base.date == null
            val continuation = AssistantWindowQuery.availability(text, if (searching) base else AssistantPatch())
                ?: if (awaitingWindow || suggested || (searching && base.date != null)) {
                    AssistantWindowQuery.continuation(text, base, requestContext.dayPart)
                } else null
            val normalized = AssistantSearchHints.normalize(text)
            val shift = when (normalized) {
                "som hon 30 phut" -> -30
                "muon hon 30 phut", "tre hon 30 phut" -> 30
                else -> null
            }
            val comparison = Regex("""(?:tim san |co san nao )?re hon(?: (san .+?))?(?: khong)?""").matchEntire(normalized)
            val refinement = when {
                searching && shift != null -> {
                    val range = AssistantWindowQuery.shift(base.startTime, base.endTime, shift)
                    if (range == null || base.date == null) {
                        accept(current, AssistantPresentation.create("Bạn nhập ngày và giờ bắt đầu, kết thúc trong cùng ngày nhé.", sourceVersion = "040"))
                        return
                    }
                    base.copy(startTime = range.first, endTime = range.second)
                }
                searching && comparison != null && (comparison.groupValues[1].isEmpty() ||
                    AssistantSearchHints.isOrdinalSelection(comparison.groupValues[1])) -> {
                    val reference = comparison.groupValues[1]
                    val card = if (reference.isEmpty()) previousCards.singleOrNull()
                        else AssistantSearchHints.ordinalCardIndex(reference, previousCards.size)?.let(previousCards::get)
                    val cheaper = AssistantFollowUp.verifiedMerge(base, AssistantPatch(), text, card?.hourlyPrice)
                    if (cheaper == null) {
                        val prompt = if (reference.isEmpty() && previousCards.size > 1 && base.priceUnit != AssistantPriceUnit.TOTAL)
                            "Bạn muốn so với sân nào? Ví dụ “Rẻ hơn sân thứ hai”."
                        else "Mình chưa có mốc giá giờ phù hợp để so sánh. Bạn cho mình giới hạn giá và đơn vị nhé."
                        accept(current, AssistantPresentation.create(prompt, cards = previousCards, sourceVersion = "020"))
                        return
                    }
                    cheaper.copy(venueQuery = null, courtLabel = null)
                }
                else -> null
            }
            AssistantSmartRules.ordinalWithDate(text, previousCards)?.let { (chosen, chosenDate) ->
                val selected = base.copy(districtId = null, venueQuery = chosen.title, date = chosenDate.toString(), startTime = null, endTime = null)
                operations.ifCurrent(current) {
                    if (valid(current)) {
                        patch = selected
                        context = AssistantContext.of(AssistantIntent.SEARCH, "time", selected)
                    }
                }
                accept(current, AssistantPresentation.create(
                    "${chosen.title}: ${question("time")}",
                    cards = listOf(chosen),
                    sourceVersion = "023",
                ))
                return
            }
            AssistantSmartRules.selectCardByName(text, previousCards)?.let { chosen ->
                val selected = base.copy(venueQuery = chosen.title, courtLabel = null)
                operations.ifCurrent(current) {
                    if (valid(current)) {
                        patch = selected
                        context = AssistantContext.of(AssistantIntent.SEARCH, null, selected)
                    }
                }
                accept(current, AssistantPresentation.create(
                    "Chạm vào ${chosen.title} để xem giá và chọn giờ.",
                    cards = listOf(chosen),
                    sourceVersion = "023",
                ))
                return
            }
            if (previousCards.isNotEmpty() && AssistantSearchHints.isOrdinalSelection(text)) {
                val idx = AssistantSearchHints.ordinalCardIndex(text, previousCards.size)
                val result = if (idx != null) {
                    val chosen = previousCards[idx]
                    val selected = base.copy(venueQuery = chosen.title, courtLabel = null)
                    val availability = AssistantSearchHints.asksOrdinalAvailability(text)
                    val missing = when {
                        !availability -> null
                        selected.startTime == null || selected.endTime == null -> "time"
                        selected.date == null -> "date"
                        else -> null
                    }
                    operations.ifCurrent(current) {
                        if (valid(current)) {
                            patch = selected
                            context = AssistantContext.of(AssistantIntent.SEARCH, missing, selected)
                        }
                    }
                    if (availability && missing == null) {
                        checkChosenVenue(selected, chosen)
                    } else {
                        val prompt = when {
                            !availability -> "Chạm vào ${chosen.title} để xem giá và chọn giờ."
                            selected.date == null && missing == "time" -> "Bạn muốn kiểm tra ${chosen.title} ngày nào, từ mấy giờ đến mấy giờ?"
                            else -> "${chosen.title}: " + question(requireNotNull(missing))
                        }
                        AssistantPresentation.create(prompt, cards = listOf(chosen), sourceVersion = "023")
                    }
                } else {
                    AssistantPresentation.create(
                        text = "Danh sách vừa rồi chỉ có ${previousCards.size} cơ sở. Bạn chọn lại số thứ tự hoặc chạm vào sân nhé.",
                        actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
                        sourceVersion = "023",
                    )
                }
                accept(current, result); return
            }
            AssistantSmartRules.compoundCalendarSearch(text, reader)?.let { (compoundPatch, compoundPending) ->
                val result = if (compoundPending != null) {
                    AssistantPresentation.create(question(compoundPending), sourceVersion = "023")
                } else {
                    reader.search(compoundPatch, searchOptions)
                }
                operations.ifCurrent(current) {
                    if (valid(current)) {
                        patch = compoundPatch
                        context = AssistantContext.of(AssistantIntent.SEARCH, compoundPending, compoundPatch)
                    }
                }
                accept(current, result); return
            }
            val filters = refinement?.let { AssistantFollowUp.Filter(it, needsUnit = requestContext.pendingField == "priceUnit") }
                ?: continuation?.let { AssistantFollowUp.Filter(it, needsUnit = requestContext.pendingField == "priceUnit") }
                ?: AssistantFollowUp.filters(text, requestContext, base, reader)
            // Khi câu chứa khoảng giờ 1–11 mơ hồ (vd "1h-5h đi", "9h-11h") mà filters không phân giải được giờ cụ thể,
            // hỏi rõ buổi sáng/chiều/tối kèm chip chọn nhanh thay vì lặp lại "Bạn muốn chơi từ mấy giờ đến mấy giờ?".
            val ambiguousResolvedLater = filters == null ||
                (continuation != null && filters.patch.startTime == null && filters.patch.endTime == null)
            if (ambiguousResolvedLater) {
                AssistantSmartRules.ambiguousTimeRange(text)?.let { ambiguous ->
                    val nextPatch = base.copy(date = ambiguous.date?.toString() ?: base.date)
                    val field = if (ambiguous.isAfternoonSecondOption) "dayPartAfternoon" else "dayPart"
                    operations.ifCurrent(current) {
                        if (valid(current)) {
                            pendingAmbiguousTime = ambiguous
                            patch = nextPatch
                            context = AssistantContext.of(AssistantIntent.SEARCH, field, nextPatch)
                        }
                    }
                    accept(current, AssistantPresentation.create(
                        ambiguous.prompt(),
                        cards = listOfNotNull(selectedCard),
                        sourceVersion = "040",
                    ))
                    return
                }
            }
            if (filters != null) {
                if (filters.invalidPrice) {
                    accept(current, AssistantPresentation.create("Không có giá phù hợp với khoảng này. Bạn thử mức giá khác nhé.",
                        actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)), sourceVersion = "020"))
                    return
                }
                val criteria = filters.patch
                val relaxedWithoutTime = (base.priceMax != null || base.priceMin != null) &&
                    criteria.priceMax == null && criteria.priceMin == null &&
                    criteria.startTime == null && criteria.venueQuery == null
                val checkingWindow = !relaxedWithoutTime && (shift != null || criteria.priceUnit == AssistantPriceUnit.TOTAL ||
                    ((awaitingWindow || continuation != null) && criteria.venueQuery == base.venueQuery &&
                        criteria.districtId == base.districtId))
                val pending = when {
                    filters.needsUnit -> "priceUnit"
                    checkingWindow && (criteria.startTime == null || criteria.endTime == null) -> "time"
                    checkingWindow && criteria.date == null -> "date"
                    else -> null
                }
                val chosen = selectedCard?.takeIf { checkingWindow && it.title == criteria.venueQuery }
                val result = when {
                    pending != null -> AssistantPresentation.create(question(pending), cards = listOfNotNull(chosen), sourceVersion = "023")
                    chosen != null -> checkChosenVenue(criteria, chosen)
                    else -> reader.search(criteria, searchOptions)
                }
                operations.ifCurrent(current) {
                    if (valid(current)) {
                        patch = criteria
                        context = AssistantContext.of(AssistantIntent.SEARCH, pending, criteria).copy(
                            dayPart = if (pending == "time") AssistantWindowQuery.dayPart(text)
                                ?: requestContext.dayPart?.takeIf { criteria.date == base.date } else null)
                    }
                }
                accept(current, result)
                return
            }
            if (AssistantPriceQuestion.matches(text)) {
                val named = AssistantPriceQuestion.venueName(text)
                val name = named.ifEmpty { base.venueQuery ?: previousCards.singleOrNull()?.title.orEmpty() }
                val dayFilter = AssistantPriceQuestion.dayFilter(text)
                val prices = if (name.isEmpty()) null else reader.venuePricesForScope(name, dayFilter)
                if (prices != null) {
                    val asked = AssistantPatch(venueQuery = prices.cards.singleOrNull()?.title ?: name)
                    operations.ifCurrent(current) { if (valid(current)) {
                        patch = if (prices.cards.isNotEmpty()) asked else AssistantPatch()
                        context = AssistantContext.of(AssistantIntent.SEARCH, null, patch)
                    } }
                    accept(current, prices); return
                }
            }
            if (understood(current, text, base, requestContext, searching, searchOptions)) return
            AssistantSmartRules.directVenueLookupName(text)?.let { venueCandidate ->
                if (reader.namedDistrictId(venueCandidate) == null) {
                    reader.resolveVenueByName(venueCandidate)?.let { found ->
                        val nextPatch = if (found.cards.size == 1) AssistantPatch(venueQuery = found.cards.single().title) else AssistantPatch()
                        operations.ifCurrent(current) { if (valid(current)) { patch = nextPatch; context = AssistantContext.of(AssistantIntent.SEARCH, null, nextPatch) } }
                        accept(current, found); return
                    }
                }
            }
            if (AssistantSearchHints.isOrdinalSelection(text)) {
                val idx = AssistantSearchHints.ordinalCardIndex(text, previousCards.size)
                val result = if (idx != null) {
                    val chosen = previousCards[idx]
                    val selected = base.copy(venueQuery = chosen.title, courtLabel = null)
                    val availability = AssistantSearchHints.asksOrdinalAvailability(text)
                    val missing = when {
                        !availability -> null
                        selected.startTime == null || selected.endTime == null -> "time"
                        selected.date == null -> "date"
                        else -> null
                    }
                    operations.ifCurrent(current) {
                        if (valid(current)) {
                            patch = selected
                            context = AssistantContext.of(AssistantIntent.SEARCH, missing, selected)
                        }
                    }
                    if (availability && missing == null) {
                        checkChosenVenue(selected, chosen)
                    } else {
                        val prompt = when {
                            !availability -> "Chạm vào ${chosen.title} để xem giá và chọn giờ."
                            selected.date == null && missing == "time" -> "Bạn muốn kiểm tra ${chosen.title} ngày nào, từ mấy giờ đến mấy giờ?"
                            else -> "${chosen.title}: " + question(requireNotNull(missing))
                        }
                        AssistantPresentation.create(prompt, cards = listOf(chosen), sourceVersion = "023")
                    }
                } else {
                    AssistantPresentation.create(
                        text = if (previousCards.isEmpty()) "Chưa có danh sách sân gợi ý nào trước đó. Bạn hãy tìm hoặc chọn một cơ sở trước nhé."
                        else "Danh sách vừa rồi chỉ có ${previousCards.size} cơ sở. Bạn chọn lại số thứ tự hoặc chạm vào sân nhé.",
                        actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
                        sourceVersion = "023",
                    )
                }
                accept(current, result); return
            }
            if (AssistantLocalCommands.isBookingConfirmationRequest(text)) {
                val activeCard = previousCards.firstOrNull { it.title == base.venueQuery } ?: previousCards.singleOrNull()
                val result = AssistantPresentation.create(
                    text = if (activeCard == null) "Bạn chọn sân trước nhé, mình không tự đặt thay được."
                        else "Chạm vào sân để chọn giờ và xác nhận đặt. Mình không tự đặt thay được.",
                    cards = listOfNotNull(activeCard),
                    actions = if (activeCard == null) listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)) else emptyList(),
                    sourceVersion = "023",
                )
                accept(current, result); return
            }
            val randomPick = AssistantSearchHints.randomPick(text)
            val nearest = AssistantSearchHints.nearest(text)
            val area = if (randomPick || nearest) null else AssistantSearchHints.districtCandidate(text)?.let { reader.namedDistrictId(it) }
            if (nearest || randomPick || area != null) {
                val criteria = AssistantPatch(districtId = area, sort = if (nearest) "NEAREST" else "RATING")
                val result = reader.search(criteria, if (randomPick) AssistantSearchOptions(1, randomPick = true) else searchOptions)
                operations.ifCurrent(current) {
                    if (valid(current)) {
                        // Location is a one-shot navigation request, never a sticky model preference.
                        patch = if (nearest) AssistantPatch() else criteria
                        context = AssistantContext.of(AssistantIntent.SEARCH, null, patch)
                    }
                }
                accept(current, result)
                return
            }
            val fixed = guides?.forText(text.trim())
            if (fixed != null) {
                operations.ifCurrent(current) { if (valid(current)) {
                    patch = AssistantPatch()
                    context = AssistantContext(intent = AssistantIntent.GUIDE)
                } }
                accept(current, fixed)
                return
            }
            val local = AssistantLocalCommands.action(text)
            if (local != null) {
                val result = if (local == AssistantActionKind.OPEN_SEARCH && AssistantSearchHints.opensSearchScreen(text)) {
                    AssistantPresentation.create("Mở Tìm sân để xem danh sách và bản đồ cơ sở.", actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)), sourceVersion = "020")
                } else if (local == AssistantActionKind.OPEN_MY_BOOKINGS && AssistantSearchHints.normalize(text).startsWith("mo ")) {
                    AssistantPresentation.create("Chọn Lịch đặt của tôi để xem các đơn đã đặt.", actions = listOf(AssistantAction(local)), sourceVersion = "060")
                } else if (local == AssistantActionKind.OPEN_SEARCH) reader.search(AssistantPatch(), searchOptions) else loadBookings(null)
                operations.ifCurrent(current) { if (valid(current)) { patch = AssistantPatch(); context = if (local == AssistantActionKind.OPEN_SEARCH) AssistantContext(intent = AssistantIntent.SEARCH) else AssistantContext() } }
                accept(current, result); return
            }
            val coolingDown = System.nanoTime() < retryUntil
            if (coolingDown && recovery == null && guides?.offline(text) == null) {
                throw AssistantFailure("RATE_LIMITED", "BUSY")
            }
            if (coolingDown || (state.value.usageKnown && !state.value.usage.serviceAvailable)) {
                displayed = "FALLBACK"
                if (!coolingDown) refreshUsage()
                val localResult = searchFallback(current, recovery, searchOptions)
                if (!valid(current) || state.value.notice == R.string.assistant_auth_v2) return
                accept(current, localResult ?: guides?.offline(text) ?: AssistantPresentation.create(
                    "Trợ lý SmashNow đang hỗ trợ bằng hướng dẫn có sẵn. Bạn có thể chọn một chủ đề bên dưới hoặc mở Tìm sân, Lịch đặt để tiếp tục.",
                    actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH), AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)), sourceVersion = "assistant-guide-2"))
                return
            }
            source = "UNVERIFIED"
            val lastHourly = if (requestContext.intent in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING)) {
                state.value.messages.lastOrNull { !it.fromUser && it.conversationId == current.conversationId }
                    ?.cards?.singleOrNull()?.hourlyPrice
            } else null
            val turn = Turn(current, text, base, searchOptions, lastHourly)
            awaitingProvider = true
            val request = AssistantRequest(requestId = current.requestId, conversationId = current.conversationId,
                contextRevision = current.contextRevision, text = text.trim(), context = requestContext)
            // Only a turn that reached parse can have a billable result. Keep its identity
            // through delivery in case the connection drops during the subsequent data read.
            providerTurn = turn
            val reply = if (recovery != null || guides?.offline(text) != null) {
                withTimeoutOrNull(7_850L) { api.parse(request) }
                    ?: throw AssistantFailure("MODEL_TIMEOUT", "TIMEOUT")
            } else api.parse(request)
            awaitingProvider = false
            if (!valid(current) || !current.accepts(reply)) return
            source = reply.source ?: "UNVERIFIED"
            displayed = when (source) {
                "GENERATED" -> "MODEL"
                "CACHE", "REPLAY" -> "CACHED"
                "FIXED" -> "DIRECT"
                else -> "UNVERIFIED"
            }
            operations.ifCurrent(current) { if (valid(current)) { usageVersion++; state.update { it.copy(usage = reply.usage, usageKnown = true, phase = AssistantPhase.READING) } } }
            reading = reply.intent in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING, AssistantIntent.MY_BOOKINGS, AssistantIntent.BOOKING_STATUS) && reply.missingField == null && reply.status != "PENDING"
            deliver(turn, reply)
        } catch (timeout: TimeoutCancellationException) {
            displayed = "ERROR"
            // Save the ID before the outer nine-second deadline unwinds.
            if (valid(current)) pendingTurn = providerTurn
            if (!currentCoroutineContext().isActive) throw timeout
            if (valid(current)) showInterrupted(text)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            if (!valid(current)) return
            val failure = e as? AssistantFailure
            if (!reading) source = failure?.source ?: source
            if (e.requiresLogin()) {
                displayed = "ERROR"
                awaitingProvider = false
                requireLogin()
                return
            }
            val disconnected = e.connectionLost()
            if (disconnected || failure?.code == "MODEL_TIMEOUT" || failure?.reason == "TIMEOUT") {
                pendingTurn = providerTurn
            }
            failure?.retryAfterSeconds?.let { retryUntil = System.nanoTime() + it * 1_000_000_000L }
            if (awaitingProvider && (failure?.reason in setOf("BUSY", "UNAVAILABLE", "TIMEOUT", "SERVICE_LIMIT", "PERSONAL_LIMIT") ||
                    failure?.code in setOf("MODEL_TIMEOUT", "MODEL_UNAVAILABLE") || disconnected)) {
                val recovered = searchFallback(current, recovery, searchOptions) ?: guides?.offline(text)
                if (!valid(current) || state.value.notice == R.string.assistant_auth_v2) return
                if (recovered != null) {
                    displayed = "FALLBACK"
                    reading = recovered.cards.isNotEmpty()
                    accept(current, recovered)
                    return
                }
            }
            displayed = "ERROR"
            if (pendingTurn != null) {
                showInterrupted(text, disconnected)
                return
            }
            val notice = when {
                disconnected -> R.string.assistant_network_v2
                failure?.code == "TOKEN_BUDGET_LIMIT" -> R.string.assistant_token_limit
                failure?.reason == "PERSONAL_LIMIT" || failure?.code == "DAILY_TURN_LIMIT" -> R.string.assistant_personal_limit
                failure?.reason == "SERVICE_LIMIT" || failure?.code == "SERVICE_BUDGET_LIMIT" -> R.string.assistant_service_limit
                failure?.reason == "BUSY" -> R.string.assistant_busy_v2
                failure?.code == "MODEL_TIMEOUT" -> R.string.assistant_timeout_v2
                else -> null
            }
            val wait = (retryUntil - System.nanoTime()).coerceAtLeast(0L)
            state.update { it.copy(phase = AssistantPhase.FAILED, notice = notice,
                retryText = if (failure?.reason in setOf("SERVICE_LIMIT", "PERSONAL_LIMIT", "AUTH_REQUIRED") || failure?.code in setOf("DAILY_TURN_LIMIT", "TOKEN_BUDGET_LIMIT", "OFF_TOPIC_LOCKED",
                    "ACCOUNT_LOCKED", "ACCOUNT_DELETING", "UNAUTHENTICATED", "SERVICE_BUDGET_LIMIT")) null else text,
                retryEnabled = wait == 0L, error = if (notice == null) errorText(e) else null) }
            if (wait > 0) viewModelScope.launch {
                kotlinx.coroutines.delay(wait / 1_000_000L + 1)
                if (valid(current)) state.update { it.copy(retryEnabled = true) }
            }
        } finally {
            if (awaitingProvider && displayed in setOf("ERROR", "FALLBACK") && valid(current)) {
                // The server may have charged a dispatched generation even when the response failed.
                // Allow the current usage polling window to expire. Never resend the question.
                val version = usageVersion
                viewModelScope.launch {
                    kotlinx.coroutines.delay(1_100)
                    if (version == usageVersion && valid(current) && !sending) refreshUsage()
                }
            }
            if (com.example.booking_app.BuildConfig.DEBUG && valid(current)) {
                val elapsed = (System.nanoTime() - startedAt) / 1_000_000
                android.util.Log.d("DuBai", "display=$displayed read=$reading durationMs=$elapsed")
            }
        }
    }

    /** Reuse the original request ID. No transcript, parse or chargeable retry. */
    fun checkPending() {
        val turn = pendingTurn ?: return
        if (sending || !valid(turn.current)) return
        // A poll returns usage too. Invalidate the scheduled quota read so it cannot
        // consume the same one-per-second poll slot as this request.
        usageVersion++
        val revision = ++sendRevision
        sending = true
        state.update { it.copy(phase = AssistantPhase.READING, canCheckPending = false, notice = null, error = null) }
        turnJob = viewModelScope.launch {
            try {
                val done = withTimeoutOrNull(9_000) {
                    kotlinx.coroutines.delay(1_000) // server allows one usage poll per second
                    if (!valid(turn.current)) return@withTimeoutOrNull true
                    val reply = api.poll(turn.current)
                    if (!valid(turn.current)) return@withTimeoutOrNull true
                    if (!turn.current.accepts(reply)) throw AssistantFailure("REQUEST_CONFLICT")
                    usageVersion++
                    state.update { it.copy(usage = reply.usage, usageKnown = true) }
                    try {
                        deliver(turn, reply)
                    } catch (e: Exception) {
                        if (revision == sendRevision && valid(turn.current)) pendingTurn = turn
                        throw e
                    }
                    true
                }
                if (done == null) throw AssistantFailure("MODEL_TIMEOUT")
            } catch (e: Exception) {
                if (e is CancellationException && !currentCoroutineContext().isActive) throw e
                if (!valid(turn.current)) return@launch
                when {
                    e.requiresLogin() -> requireLogin()
                    e is AssistantFailure && e.code == "REQUEST_NOT_FOUND" &&
                        System.nanoTime() < turn.missingAfterNanos -> {
                        state.update { it.copy(phase = AssistantPhase.FAILED, canCheckPending = true,
                            notice = R.string.assistant_check_later, error = null) }
                    }
                    e is AssistantFailure && (e.source == "REPLAY" || e.code == "REQUEST_NOT_FOUND") -> {
                        // A terminal error is different from the poll itself timing out.
                        forgetPending()
                        state.update { it.copy(phase = AssistantPhase.FAILED, retryText = turn.text,
                            retryEnabled = true, notice = null, error = errorText(e)) }
                    }
                    else -> state.update { it.copy(phase = AssistantPhase.FAILED, notice = null,
                        canCheckPending = true, error = "Chưa kiểm tra được kết quả. Bạn có thể thử lại sau.") }
                }
            } finally {
                if (revision == sendRevision) sending = false
            }
        }
    }

    private suspend fun deliver(turn: Turn, reply: AssistantReply) {
        val (current, text, base, searchOptions, lastHourly) = turn
        if (reply.status == "PENDING") {
            val alreadyPending = pendingTurn == turn
            pendingTurn = turn
            if (alreadyPending) state.update { it.copy(phase = AssistantPhase.READY, canCheckPending = true,
                error = "Trợ lý SmashNow vẫn đang xử lý. Bạn có thể kiểm tra lại sau.") }
            else accept(current, AssistantPresentation.create(
                "Trợ lý SmashNow đang xử lý. Bấm Kiểm tra kết quả để xem lại mà không gửi câu hỏi mới.", sourceVersion = "023"))
            return
        }
        pendingTurn = null
        val bookingDate = reply.patch.date?.takeIf {
            reply.intent in setOf(AssistantIntent.MY_BOOKINGS, AssistantIntent.BOOKING_STATUS)
        }
        if (bookingDate != null && runCatching { java.time.LocalDate.parse(bookingDate) }.isFailure) {
            accept(current, AssistantPresentation.create("Ngày xem lịch không hợp lệ. Bạn kiểm tra lại ngày nhé.", sourceVersion = "060"))
            return
        }
        val isSearch = reply.intent in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING)
        val checked = if (isSearch) AssistantFollowUp.verifiedMerge(base, reply.patch, text, lastHourly)
            else AssistantPatch(period = reply.patch.period, date = bookingDate)
        if (checked == null) {
            accept(current, AssistantPresentation.create(
                "Bạn muốn tìm sân ở mức giá nào? Hãy ghi rõ giới hạn theo giờ, ví dụ “dưới 100k/giờ”.",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)), sourceVersion = "020"))
            return
        }
        val (merged, pending) = SearchConversationUseCase.plan(checked, reply, text)
        val result = if (pending != null) {
            AssistantPresentation.create(question(pending), sourceVersion = "023")
        } else when (reply.intent) {
            AssistantIntent.GUIDE -> guides?.grounded(reply) ?: guides?.topic(reply.guideTopic ?: "HELP") ?: fallback(text)
            AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING ->
                merged.venueQuery?.takeIf { AssistantPriceQuestion.matches(text) }?.let { reader.venuePrices(it) }
                    ?: reader.search(merged, searchOptions)
            AssistantIntent.MY_BOOKINGS, AssistantIntent.BOOKING_STATUS -> loadBookings(bookingDate ?: merged.period)
            AssistantIntent.POLICY -> guides?.grounded(reply) ?: guides?.topic("CANCEL") ?: fallback(text)
            AssistantIntent.OFF_TOPIC -> AssistantPresentation.create("Trợ lý chỉ hỗ trợ tính năng trong SmashNow. Bạn muốn tìm sân, xem lịch đặt hay xem cách dùng app?", sourceVersion = "023")
            AssistantIntent.UNCLEAR -> fallback(text)
        }
        if (!valid(current)) return
        operations.ifCurrent(current) { if (valid(current)) { patch = merged; context = AssistantContext.of(reply.intent, pending, merged).copy(guideTopic = reply.guideTopic) } }
        accept(current, result)
    }

    private suspend fun loadBookings(period: String?): AssistantPresentation = try {
        reader.myBookings(period)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (e.connectionLost() || e.requiresLogin()) throw e
        AssistantPresentation.create("Chưa tải được lịch đặt. Hãy thử lại.",
            actions = listOf(AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)),
            checkedAtMillis = System.currentTimeMillis(), sourceVersion = "060", complete = true)
    }

    private suspend fun accept(c: AssistantCorrelation, result: AssistantPresentation) {
        if (!valid(c)) return
        // FR-012: câu trả lời về đơn luôn kèm thời điểm tra cứu; kết quả tìm sân thì không cần.
        val aboutBookings = (result.cards.mapNotNull { it.action } + result.actions).any {
            it.kind == AssistantActionKind.OPEN_BOOKING_DETAIL || it.kind == AssistantActionKind.OPEN_MY_BOOKINGS
        }
        val source = if (result.checkedAtMillis == null || !aboutBookings) "" else "\nCập nhật ${AssistantDisplay.time(result.checkedAtMillis)}"
        val message = AssistantMessage(conversationId = c.conversationId, fromUser = false,
            text = AssistantInput.truncate(result.text + source, 600), cards = result.cards, actions = result.actions)
        if (!history.append(c, message)) return
        operations.ifCurrent(c) { if (valid(c)) state.update { it.copy(messages = (it.messages + message).takeLast(50), phase = AssistantPhase.READY, error = null, notice = null, retryText = null,
            suggestions = if (pendingTurn == null) AssistantSuggestions.forResult(context) else emptyList(),
            canCheckPending = pendingTurn != null) } }
    }
    fun guide(topic: String) {
        if (sending) return
        val result = guides?.topic(topic) ?: return
        forgetPending()
        if (!state.value.available) return
        viewModelScope.launch {
            val account = uid
            if (account == null || state.value.clearing || state.value.clearFailed || state.value.historyFailed) {
                val message = AssistantMessage(conversationId = guestConversation, fromUser = false, text = result.text, actions = result.actions)
                state.update { it.copy(messages = (it.messages + message).takeLast(50)) }
            } else {
                val c = runCatching { operations.newRequest(account) }.getOrNull() ?: return@launch
                operations.ifCurrent(c) { if (valid(c)) {
                    patch = AssistantPatch()
                    context = AssistantContext(intent = AssistantIntent.GUIDE, guideTopic = topic)
                } }
                try { accept(c, result) } catch (e: CancellationException) { throw e }
                catch (_: Exception) { if (valid(c)) state.update { it.copy(error = "Chưa lưu được lịch sử.", historyFailed = true) } }
            }
        }
    }
    fun newConversation() {
        if (state.value.clearing || state.value.clearFailed || state.value.historyFailed) return
        sendRevision++
        turnJob?.cancel()
        forgetPending()
        sending = false
        viewModelScope.launch {
            val fresh = uid?.let { operations.newConversation(it) }
            guestEpoch++; guestConversation = java.util.UUID.randomUUID().toString()
            patch = AssistantPatch(); context = AssistantContext(); pendingAmbiguousTime = null
            lastVenueInfoAspects = null; lastReviewSentiment = ReviewSentiment.ALL
            state.update { it.copy(phase = AssistantPhase.IDLE, error = null, notice = null, retryText = null) }
            if (fresh != null) guides?.topic("HELP")?.let { accept(fresh, it) }
        }
    }
    fun clearHistory(expectedSessionGeneration: Long? = null) {
        if (!state.value.available || state.value.clearing || (expectedSessionGeneration != null && expectedSessionGeneration != state.value.sessionGeneration)) return
        val account = uid
        sendRevision++; turnJob?.cancel(); sending = false; forgetPending()
        state.update { it.copy(clearing = true, error = null, notice = null, retryText = null) }
        viewModelScope.launch {
            try {
                if (account != null) { history.clear(account); operations.newConversation(account) }
                if (uid != account) return@launch
                guestEpoch++; patch = AssistantPatch(); context = AssistantContext(); pendingAmbiguousTime = null
                lastVenueInfoAspects = null; lastReviewSentiment = ReviewSentiment.ALL
                state.update { it.copy(messages = emptyList(), clearing = false, clearFailed = false, historyFailed = false, phase = AssistantPhase.IDLE) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (uid == account) state.update { it.copy(clearing = false, clearFailed = true, error = "Chưa xóa được lịch sử. Hãy thử xóa lại.") } }
        }
    }
    fun open(action: AssistantAction) {
        if (sending) return
        forgetPending()
        if (action.kind == AssistantActionKind.OPEN_GUIDE) { guide(action.guideTopic ?: "HELP"); return }
        if (!state.value.available || state.value.clearing) return
        viewModelScope.launch {
            val account = uid
            if (account == null) {
                if (action.kind in setOf(AssistantActionKind.OPEN_SEARCH, AssistantActionKind.OPEN_MY_BOOKINGS))
                    navigation.send(AssistantNavigation(action, null, guestEpoch))
                return@launch
            }
            val c = runCatching { operations.newRequest(account) }.getOrNull() ?: return@launch
            try {
                if (reader.validateAction(action) && valid(c)) operations.ifCurrent(c) {
                    if (valid(c)) navigation.trySend(AssistantNavigation(action, c, guestEpoch))
                } else if (valid(c)) state.update { it.copy(error = "Dữ liệu đã thay đổi hoặc bạn không có quyền mở mục này. Hãy kiểm tra lại giờ và ngân sách.") }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (valid(c)) state.update { it.copy(error = "Chưa kiểm tra được dữ liệu. Hãy thử lại.") } }
        }
    }
    fun accepts(effect: AssistantNavigation) = if (effect.correlation != null) valid(effect.correlation)
        else uid == null && effect.guestEpoch == guestEpoch && state.value.available
    private fun fallback(text: String = ""): AssistantPresentation {
        val n = AssistantSearchHints.normalize(text)
        val prompt = when {
            Regex("""\b(?:lam sao|cach|the nao|o dau|vi sao|tai sao)\b""").containsMatchIn(n) ->
                "Nội dung hướng dẫn này chưa có thông tin xác minh trong tài liệu hiện tại. Bạn có thể mở Tìm sân hoặc Lịch đặt để kiểm tra trực tiếp."
            Regex("""\b(?:ket thuc|truoc \d|gio)\b""").containsMatchIn(n) ->
                "Bạn muốn tìm sân ở khu vực nào, từ mấy giờ đến mấy giờ?"
            else -> "Bạn muốn tìm sân, xem lịch đặt hay xem hướng dẫn sử dụng?"
        }
        return AssistantPresentation.create(
            prompt,
            actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH), AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)),
            sourceVersion = "023",
        )
    }
    private suspend fun tryDirectSmartRules(
        current: AssistantCorrelation,
        text: String,
        searchOptions: AssistantSearchOptions,
    ): Boolean {
        AssistantSmartRules.openingHoursQuery(text)?.let { oh ->
            val distId = oh.districtNumber?.let { reader.activeDistrictId(it) }
                ?: oh.districtName?.let { reader.namedDistrictId(it) }
            reader.searchByOpeningHours(oh.minCloseMinutes, oh.maxOpenMinutes, distId, searchOptions.limit)?.let { res ->
                val nextPatch = AssistantPatch(districtId = distId, sort = "RATING")
                operations.ifCurrent(current) { if (valid(current)) { patch = nextPatch; context = AssistantContext.of(AssistantIntent.SEARCH, null, nextPatch) } }
                accept(current, res); return true
            }
        }
        AssistantSmartRules.compareVenuesQuery(text)?.let { (a, b) ->
            reader.compareVenues(a, b)?.let { cmp ->
                operations.ifCurrent(current) { if (valid(current)) { patch = AssistantPatch(); context = AssistantContext(intent = AssistantIntent.SEARCH) } }
                accept(current, cmp); return true
            }
        }
        AssistantSmartRules.countVenuesQuery(text)?.let { cq ->
            val distId = cq.districtNumber?.let { reader.activeDistrictId(it) }
                ?: cq.districtName?.let { reader.namedDistrictId(it) }
            reader.countVenues(distId)?.let { cnt ->
                operations.ifCurrent(current) { if (valid(current)) { patch = AssistantPatch(districtId = distId); context = AssistantContext.of(AssistantIntent.SEARCH, null, patch) } }
                accept(current, cnt); return true
            }
        }
        AssistantSmartRules.lowestRatedQuery(text)?.let { lq ->
            val distId = lq.districtNumber?.let { reader.activeDistrictId(it) }
                ?: lq.districtName?.let { reader.namedDistrictId(it) }
            reader.searchLowestRated(distId, searchOptions.limit)?.let { res ->
                val nextPatch = AssistantPatch(districtId = distId, sort = "RATING")
                operations.ifCurrent(current) { if (valid(current)) { patch = nextPatch; context = AssistantContext.of(AssistantIntent.SEARCH, null, nextPatch) } }
                accept(current, res); return true
            }
        }
        AssistantSmartRules.overLimitSearchQuery(text)?.let { ol ->
            val distId = ol.districtNumber?.let { reader.activeDistrictId(it) }
                ?: ol.districtName?.let { reader.namedDistrictId(it) }
            val criteria = AssistantPatch(districtId = distId, sort = "RATING")
            val found = reader.search(criteria, searchOptions.copy(limit = 3))
            val note = "Trợ lý hiển thị tối đa 3 sân mỗi lượt (bạn yêu cầu ${ol.requestedCount} sân). Nhấn Tìm sân để xem đầy đủ danh sách nhé."
            val combined = AssistantPresentation.create(
                text = "${found.text}\n$note",
                cards = found.cards,
                actions = (found.actions + AssistantAction(AssistantActionKind.OPEN_SEARCH)).distinctBy { it.kind },
                checkedAtMillis = found.checkedAtMillis,
                sourceVersion = found.sourceVersion,
                complete = found.complete,
            )
            operations.ifCurrent(current) { if (valid(current)) { patch = criteria; context = AssistantContext.of(AssistantIntent.SEARCH, null, criteria) } }
            accept(current, combined); return true
        }
        return false
    }

    private suspend fun tryVenueInfoAndQueries(
        current: AssistantCorrelation,
        text: String,
        base: AssistantPatch,
        previousCards: List<AssistantCard>,
        searchOptions: AssistantSearchOptions,
    ): Boolean {
        AssistantSmartRules.followUpVenueSwitch(text)?.let { switchedVenue ->
            val aspects = lastVenueInfoAspects
            if (aspects != null && reader.namedDistrictId(switchedVenue) == null) {
                reader.venueInfo(switchedVenue, aspects, lastReviewSentiment)?.let { infoResult ->
                    val asked = AssistantPatch(venueQuery = infoResult.cards.singleOrNull()?.title ?: switchedVenue)
                    operations.ifCurrent(current) { if (valid(current)) { patch = asked; context = AssistantContext.of(AssistantIntent.SEARCH, null, asked) } }
                    accept(current, infoResult); return true
                }
            }
        }
        AssistantSmartRules.minRatingQuery(text)?.let { rq ->
            val distId = rq.districtNumber?.let { reader.activeDistrictId(it) }
                ?: rq.districtName?.let { reader.namedDistrictId(it) }
            reader.searchByMinRating(rq.minRating, distId, searchOptions.limit)?.let { ratedResult ->
                val nextPatch = AssistantPatch(districtId = distId, sort = "RATING")
                operations.ifCurrent(current) { if (valid(current)) { patch = nextPatch; context = AssistantContext.of(AssistantIntent.SEARCH, null, nextPatch) } }
                accept(current, ratedResult); return true
            }
        }
        AssistantSmartRules.venueInfoQuery(text)?.let { infoQuery ->
            val targetName = infoQuery.name.ifEmpty { base.venueQuery ?: previousCards.singleOrNull()?.title.orEmpty() }
            if (targetName.isEmpty() && previousCards.size > 1) {
                operations.ifCurrent(current) {
                    if (valid(current)) {
                        lastVenueInfoAspects = infoQuery.aspects
                        lastReviewSentiment = infoQuery.sentiment
                    }
                }
                accept(current, AssistantPresentation.create(
                    "Danh sách vừa rồi có ${previousCards.size} cơ sở. Bạn muốn xem thông tin của sân nào?",
                    cards = previousCards,
                    sourceVersion = "030",
                ))
                return true
            }
            if (targetName.isNotEmpty()) {
                reader.venueInfo(targetName, infoQuery.aspects, infoQuery.sentiment)?.let { infoResult ->
                    val asked = AssistantPatch(venueQuery = infoResult.cards.singleOrNull()?.title ?: targetName)
                    operations.ifCurrent(current) {
                        if (valid(current)) {
                            lastVenueInfoAspects = infoQuery.aspects
                            lastReviewSentiment = infoQuery.sentiment
                            patch = if (infoResult.cards.isNotEmpty()) asked else AssistantPatch()
                            context = AssistantContext.of(AssistantIntent.SEARCH, null, patch)
                        }
                    }
                    accept(current, infoResult); return true
                }
            }
        }
        AssistantSmartRules.amenitySearchQuery(text)?.let { aq ->
            val distId = aq.districtNumber?.let { reader.activeDistrictId(it) }
                ?: aq.districtName?.let { reader.namedDistrictId(it) }
            reader.searchByAmenity(aq.amenities, distId, aq.priceMax, aq.priceUnit, searchOptions.limit)?.let { res ->
                val nextPatch = AssistantPatch(districtId = distId, sort = "RATING")
                operations.ifCurrent(current) { if (valid(current)) { patch = nextPatch; context = AssistantContext.of(AssistantIntent.SEARCH, null, nextPatch) } }
                accept(current, res); return true
            }
        }
        AssistantSmartRules.standaloneDurationSearch(text)?.let { durPatch ->
            val result = reader.search(durPatch, searchOptions)
            operations.ifCurrent(current) { if (valid(current)) { patch = durPatch; context = AssistantContext.of(AssistantIntent.SEARCH, null, durPatch) } }
            accept(current, result); return true
        }
        return false
    }

    private suspend fun checkChosenVenue(criteria: AssistantPatch, chosen: AssistantCard): AssistantPresentation {
        val fresh = reader.search(criteria, AssistantSearchOptions())
        if (fresh.sourceVersion == "040" && fresh.cards.isEmpty()) return fresh
        val match = fresh.cards.singleOrNull { it.action?.venueId == chosen.action?.venueId }
        return if (match == null) AssistantPresentation.create(
            "Mình chưa xác nhận được ${chosen.title} còn trống giờ này. Bạn thử đổi giờ nhé.",
            actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)), sourceVersion = "020")
        else AssistantPresentation.create("${chosen.title} còn trống khung giờ này:",
            cards = listOf(match), sourceVersion = "020", checkedAtMillis = fresh.checkedAtMillis, complete = fresh.complete)
    }

    private fun question(field: String) = when (field) {
        "date" -> "Bạn muốn chơi ngày nào?"; "time" -> "Bạn muốn chơi từ mấy giờ đến mấy giờ? Ví dụ 6h sáng–8h sáng hoặc 18h–20h."
        "priceUnit" -> "Ngân sách bạn nói là cho mỗi giờ hay tổng cả buổi?"; "location" -> "Bạn muốn tìm sân ở quận hoặc khu vực nào?"
        "venue" -> "Bạn muốn chọn cơ sở nào?"
        "court" -> "Bạn muốn chọn sân số mấy trong cơ sở?"; else -> "Bạn muốn tìm sân, xem lịch đặt hay xem cách dùng app?"
    }
    private fun errorText(error: Exception): String = when ((error as? AssistantFailure)?.code) {
        "MODEL_TIMEOUT", "REQUEST_NOT_FOUND" -> "Không có kết quả để xem lại. Gửi lại câu hỏi có thể dùng thêm một lượt AI."
        "OFF_TOPIC_LOCKED" -> "Ô nhập đang tạm khóa vì nhiều câu ngoài phạm vi. Các nút hướng dẫn vẫn dùng được."
        "DAILY_TURN_LIMIT" -> "Bạn đã dùng hết lượt AI hôm nay. Lượt đặt lại lúc 00:00 giờ Việt Nam."
        "TOKEN_BUDGET_LIMIT" -> "Bạn đã dùng hết ngân sách AI hôm nay. Các chức năng trong app vẫn dùng được."
        "SERVICE_BUDGET_LIMIT", "MODEL_UNAVAILABLE", "MODEL_CAPABILITY_CHANGED" -> "AI hiện chưa khả dụng. Bạn vẫn có thể dùng hướng dẫn và mở chức năng trong app."
        "RATE_LIMITED" -> "Bạn gửi hơi nhanh. Hãy chờ một lát rồi thử lại."
        else -> "Chưa thể xử lý. Gửi lại có thể sử dụng một lượt AI mới. Bạn vẫn có thể chọn hướng dẫn."
    }
}
