package com.example.booking_app.core.session

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Short-lived snapshots for list rendering. Server-authorized actions use their own reads. */
internal class SessionReadCache<K, V>(
    private val session: SessionManager,
    private val scope: CoroutineScope,
    private val role: AppRole,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) {
    private data class Entry<V>(val value: V, val expiresAt: Long)

    private val lock = Any()
    private var uid: String? = null
    private val entries = mutableMapOf<K, Entry<V>>()
    private val inFlight = mutableMapOf<K, Deferred<V>>()

    init {
        scope.launch {
            session.sessionState.map(::account).distinctUntilChanged().collect {
                synchronized(lock) { updateAccount(account(session.sessionState.value)) }
            }
        }
    }

    suspend fun get(key: K, refresh: Boolean = false, fetch: suspend (String) -> V): V {
        val (account, pending) = synchronized(lock) {
            val current = account(session.sessionState.value)
            updateAccount(current)
            checkNotNull(current) { "Phiên đăng nhập không còn quyền truy cập" }
            val request = inFlight[key] ?: run {
                if (!refresh) entries[key]?.takeIf { now() < it.expiresAt }?.let { return it.value }
                start(key, current, fetch)
            }
            current to request
        }
        val value = pending.await()
        synchronized(lock) {
            check(account == account(session.sessionState.value)) { "Phiên đăng nhập đã thay đổi" }
        }
        return value
    }

    fun invalidate(key: K) = synchronized(lock) {
        entries.remove(key)
        inFlight.remove(key)?.cancel()
    }

    private fun start(key: K, account: String, fetch: suspend (String) -> V): Deferred<V> {
        lateinit var pending: Deferred<V>
        pending = scope.async(start = CoroutineStart.LAZY) {
            val value = fetch(account)
            synchronized(lock) {
                if (inFlight[key] === pending && account == account(session.sessionState.value)) {
                    entries[key] = Entry(value, now() + CACHE_MILLIS)
                }
            }
            value
        }
        inFlight[key] = pending
        pending.invokeOnCompletion { synchronized(lock) { if (inFlight[key] === pending) inFlight.remove(key) } }
        pending.start()
        return pending
    }

    private fun updateAccount(account: String?) {
        if (account == uid) return
        uid = account
        entries.clear()
        val oldRequests = inFlight.values.toList()
        inFlight.clear()
        oldRequests.forEach { it.cancel() }
    }

    private fun account(state: SessionState): String? =
        (state as? SessionState.SignedIn)?.takeIf { it.appRole == role }?.uid

    private companion object { const val CACHE_MILLIS = 30_000L }
}
