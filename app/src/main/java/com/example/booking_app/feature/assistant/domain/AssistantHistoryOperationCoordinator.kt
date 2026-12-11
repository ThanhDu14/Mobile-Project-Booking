package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.assistant.AssistantMode
import com.example.booking_app.core.assistant.AssistantScope
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** One process-wide gate per account. No nested entry, including across accounts. */
@Singleton
class AssistantHistoryOperationCoordinator @Inject constructor() {
    private class HeldAccount(val uid: String) : AbstractCoroutineContextElement(Key) {
        companion object Key : CoroutineContext.Key<HeldAccount>
    }
    private val gates = ConcurrentHashMap<String, Mutex>()
    private val states = ConcurrentHashMap<String, AssistantCorrelation>()
    private val blocked = ConcurrentHashMap.newKeySet<AssistantScope>()
    private val epochs = AtomicLong()
    private val switches = Mutex()
    @Volatile private var activeUid: String? = null

    internal suspend fun requireHeld(uid: String) {
        check(currentCoroutineContext()[HeldAccount]?.uid == uid) { "HISTORY_GATE_REQUIRED" }
    }
    private suspend fun ensureOutside() {
        check(currentCoroutineContext()[HeldAccount] == null) { "NESTED_HISTORY_OPERATION" }
    }
    private suspend fun <T> operation(uid: String, block: suspend () -> T): T {
        ensureOutside()
        return gates.computeIfAbsent(uid) { Mutex() }.withLock {
            withContext(HeldAccount(uid)) { block() }
        }
    }
    suspend fun activate(uid: String?, mode: AssistantMode = AssistantMode.PLAYER) {
        ensureOutside()
        switches.withLock {
            if (activeUid == uid && (uid == null || states[uid]?.mode == mode)) return@withLock
            activeUid?.let { old -> operation(old) { states.remove(old); activeUid = null } }
            if (uid != null) operation(uid) {
                states[uid] = fresh(uid, mode)
                activeUid = uid
            }
        }
    }
    private fun fresh(uid: String, mode: AssistantMode) =
        AssistantCorrelation(uid, UUID.randomUUID().toString(), epochs.incrementAndGet(), 0, UUID.randomUUID().toString(), mode)
    fun current(uid: String): AssistantCorrelation? = states[uid]?.takeIf {
        activeUid == uid && AssistantScope(uid, it.mode) !in blocked
    }
    fun isCurrent(value: AssistantCorrelation): Boolean = current(value.uid) == value

    suspend fun newRequest(uid: String): AssistantCorrelation = operation(uid) {
        val previous = checkNotNull(current(uid)) { "SESSION_CHANGED_OR_CLEAR_PENDING" }
        previous.copy(contextRevision = previous.contextRevision + 1, requestId = UUID.randomUUID().toString()).also { states[uid] = it }
    }
    suspend fun newConversation(uid: String): AssistantCorrelation = operation(uid) {
        val previous = checkNotNull(current(uid)) { "SESSION_CHANGED_OR_CLEAR_PENDING" }
        fresh(uid, previous.mode).also { states[uid] = it }
    }
    suspend fun <T> ifCurrent(value: AssistantCorrelation, block: suspend () -> T): T? = operation(value.uid) {
        if (!isCurrent(value)) return@operation null
        val result = block()
        result.takeIf { isCurrent(value) }
    }
    suspend fun <T> load(uid: String, mode: AssistantMode, block: suspend () -> T): T? = operation(uid) {
        val current = current(uid)?.takeIf { it.mode == mode } ?: return@operation null
        block().takeIf { isCurrent(current) }
    }
    suspend fun clear(uid: String, mode: AssistantMode = AssistantMode.PLAYER, delete: suspend () -> Unit) {
        ensureOutside()
        val scope = AssistantScope(uid, mode)
        blocked.add(scope)
        operation(uid) {
            if (activeUid == uid && states[uid]?.mode == mode) states[uid] = fresh(uid, mode)
            // On any failure/cancellation the barrier remains; only successful retry reopens writes.
            delete()
            blocked.remove(scope)
        }
    }
}
