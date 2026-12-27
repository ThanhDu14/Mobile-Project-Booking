package com.example.booking_app.feature.search.data

/** The cursor belongs to the last document read, including locally rejected documents. */
internal class VenuePages<D : Any, R : Any>(
    private val secondPhase: Boolean,
    private val fetch: suspend (D?, Boolean) -> Pair<List<D>, Boolean>,
    private val evaluate: suspend (List<D>) -> List<R>,
) {
    private var cursor: D? = null
    private var unpriced = false
    private var exhausted = false
    private val ready = ArrayDeque<R>()
    var fromCache = false
        private set
    val hasMore get() = ready.isNotEmpty() || !exhausted

    suspend fun nextPage(): List<R> {
        var batches = 0
        while (ready.size < 20 && !exhausted && batches++ < 4) {
            val (docs, cached) = fetch(cursor, unpriced)
            fromCache = fromCache || cached
            ready.addAll(evaluate(docs))
            cursor = docs.lastOrNull()
            if (docs.size < 25) {
                exhausted = !secondPhase || unpriced
                unpriced = true
                cursor = null
            }
        }
        return List(minOf(20, ready.size)) { ready.removeFirst() }
    }
}

/** Read past false positives without retaining a whole district in memory. */
internal suspend fun <D : Any> matchingNameCandidates(
    limit: Int,
    fetch: suspend (D?) -> List<D>,
    matches: (D) -> Boolean,
): List<D> {
    val result = mutableListOf<D>()
    var cursor: D? = null
    do {
        val batch = fetch(cursor)
        for (item in batch) {
            if (matches(item)) result.add(item)
            if (result.size == limit) return result
        }
        cursor = batch.lastOrNull()
    } while (batch.size == limit)
    return result
}
