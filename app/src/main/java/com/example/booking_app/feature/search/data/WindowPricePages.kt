package com.example.booking_app.feature.search.data

import com.example.booking_app.feature.search.domain.model.HomeVenue

/** A price is final only after all remaining lower bounds (including ties) exceed it. */
internal class WindowPricePages<T>(
    candidates: List<T>,
    private val lowerBound: (T) -> Long,
    private val order: Comparator<HomeVenue>,
    private val evaluate: suspend (List<T>) -> List<HomeVenue>,
) {
    private val remaining = ArrayDeque(candidates.sortedBy(lowerBound))
    private val found = mutableListOf<HomeVenue>()
    val hasMore get() = remaining.isNotEmpty() || found.isNotEmpty()

    suspend fun nextPage(): List<HomeVenue> {
        repeat(4) {
            val ready = readyCount()
            if (ready >= 20 || remaining.isEmpty()) return takeReady(ready)
            val batch = List(minOf(20 - ready, remaining.size)) { remaining.removeFirst() }
            found += evaluate(batch)
            found.sortWith(order)
        }
        return takeReady(readyCount())
    }

    private fun readyCount(): Int {
        if (remaining.isEmpty()) return found.size
        val bound = lowerBound(remaining.first())
        return found.takeWhile { (it.windowPricePerHour ?: Long.MAX_VALUE) < bound }.size
    }

    private fun takeReady(count: Int): List<HomeVenue> {
        val page = found.take(minOf(20, count))
        found.subList(0, page.size).clear()
        return page
    }
}
