package com.example.booking_app.feature.search.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Bounded per repository. Never cache slots, requests in flight, cancellations or failures. */
internal class VenueStaticCache<T : Any>(private val elapsed: () -> Long) {
    private data class Entry<T>(val at: Long, val value: T)
    private val locks = Array(32) { Mutex() }
    private val entries = LinkedHashMap<String, Entry<T>>(16, .75f, true)

    suspend fun get(id: String, load: suspend () -> T): T =
        locks[id.hashCode().and(31)].withLock {
            val hit = synchronized(entries) { entries[id] }
            if (hit != null && elapsed() - hit.at in 0 until 600_000L) return@withLock hit.value
            val value = load()
            synchronized(entries) {
                entries[id] = Entry(elapsed(), value)
                if (entries.size > 150) entries.remove(entries.keys.first())
            }
            value
        }
}
