package com.example.booking_app.feature.assistant.domain

import java.text.Normalizer
import java.util.Locale

/** Presentation hints stay on-device; venue IDs are never included in the model context. */
data class AssistantSearchOptions(val limit: Int = 3, val excludeVenueIds: Set<String> = emptySet()) {
    init { require(limit in 1..3 && excludeVenueIds.size <= 150) }
}
object AssistantSearchHints {
    internal fun normalize(text: String) = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "").replace('đ', 'd').replace(Regex("[^a-z0-9]+"), " ").trim()
        .replace(Regex(" (di|nhe|nha|voi|a)$"), "")
    private val generic = setOf("de xuat 1 san cho toi danh", "de xuat mot san cho toi danh", "kiem giup minh 1 san", "goi y cho minh mot san",
        "goi y giup minh mot san cau long", "chon cho toi mot san", "co san nao phu hop khong",
        "nen danh o san nao", "goi y vai san cho minh", "co cho nao danh cau long khong")
    // An explicit new district search must not inherit a previous venue, budget or time slot.
    private val searchStart = Regex("""^(?:(?:minh|toi) )?(?:muon (?:danh|choi) cau(?: long)?|(?:tim|kiem|goi y|de xuat)(?: cho (?:toi|minh))?(?: mot| [123])? san)\b""")
    private val numberedDistrict = Regex("""\b(?:quan|q)\s*\d{1,2}\b""")
    private val continuation = Regex("""\b(?:khac|nhu cu|nhu tren|vua roi|van|giu nguyen|tiep|hon|cung gia|do|nay)\b""")
    fun startsDistrictSearch(text: String): Boolean {
        val n = normalize(text)
        return searchStart.containsMatchIn(n) && numberedDistrict.containsMatchIn(n) && !continuation.containsMatchIn(n)
    }
    fun isGenericSuggestion(text: String) = normalize(text) in generic
    fun isOtherSuggestion(text: String) = normalize(text) in setOf("cho minh san khac", "co cho khac khong", "co san khac khong", "san khac", "goi y san khac")
    fun opensSearchScreen(text: String) = normalize(text) == "mo tim san"
    fun options(text: String, previousVenueIds: Set<String> = emptySet()): AssistantSearchOptions {
        val n = normalize(text)
        val count = Regex("\\b(1|mot|2|hai|3|ba) (?:san|co so|cho)\\b").find(n)?.groupValues?.get(1)
        val limit = when (count) { "1", "mot" -> 1; "2", "hai" -> 2; else -> 3 }
        val other = Regex("\\b(?:san|co so|cho) khac\\b").containsMatchIn(n)
        return AssistantSearchOptions(limit, if (other) previousVenueIds.take(150).toSet() else emptySet())
    }
}
