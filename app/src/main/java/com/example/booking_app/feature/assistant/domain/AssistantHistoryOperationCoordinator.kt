package com.example.booking_app.feature.assistant.domain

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
    private val blocked = ConcurrentHashMap.newKeySet<String>()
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
    suspend fun deactivate(uid: String) {
        ensureOutside()
        switches.withLock {
            if (activeUid == uid) operation(uid) {
                states.remove(uid)
                activeUid = null
            }
        }
    }

    suspend fun activate(uid: String?) {
        ensureOutside()
        switches.withLock {
            if (activeUid == uid) return@withLock
            activeUid?.let { old -> operation(old) { states.remove(old); activeUid = null } }
            if (uid != null) operation(uid) {
                states[uid] = fresh(uid)
                activeUid = uid
            }
        }
    }
    private fun fresh(uid: String) = AssistantCorrelation(uid, UUID.randomUUID().toString(), epochs.incrementAndGet(), 0, UUID.randomUUID().toString())
    fun current(uid: String): AssistantCorrelation? = states[uid]?.takeIf { activeUid == uid && uid !in blocked }
    fun isCurrent(value: AssistantCorrelation): Boolean = current(value.uid) == value

    suspend fun newRequest(uid: String): AssistantCorrelation = operation(uid) {
        val previous = checkNotNull(current(uid)) { "SESSION_CHANGED_OR_CLEAR_PENDING" }
        previous.copy(contextRevision = previous.contextRevision + 1, requestId = UUID.randomUUID().toString()).also { states[uid] = it }
    }
    suspend fun newConversation(uid: String): AssistantCorrelation = operation(uid) {
        check(current(uid) != null) { "SESSION_CHANGED_OR_CLEAR_PENDING" }
        fresh(uid).also { states[uid] = it }
    }
    suspend fun <T> ifCurrent(value: AssistantCorrelation, block: suspend () -> T): T? = operation(value.uid) {
        if (!isCurrent(value)) return@operation null
        val result = block()
        result.takeIf { isCurrent(value) }
    }
    suspend fun <T> load(uid: String, block: suspend () -> T): T? = operation(uid) {
        if (current(uid) == null) null else block().takeIf { current(uid) != null }
    }
    suspend fun clear(uid: String, delete: suspend () -> Unit) {
        ensureOutside()
        blocked.add(uid)
        operation(uid) {
            if (activeUid == uid) states[uid] = fresh(uid)
            // On any failure/cancellation the barrier remains; only successful retry reopens writes.
            delete()
            blocked.remove(uid)
        }
    }
}
