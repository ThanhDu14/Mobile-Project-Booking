package com.example.booking_app.feature.assistant.domain

/** Keeps only structured criteria. Weekly configuration belongs to 041, never a single-day quote. */
internal object SearchConversationUseCase {
    data class Plan(val criteria: AssistantPatch, val pendingField: String?)

    fun normalize(patch: AssistantPatch): AssistantPatch =
        if (patch.bookingMode != AssistantBookingMode.RECURRING) patch
        else patch.copy(date = null, startTime = null, endTime = null, courtLabel = null, period = null)

    fun plan(checked: AssistantPatch, reply: AssistantReply, text: String): Plan {
        val isSearch = reply.intent in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING)
        val merged = normalize(checked).let {
            if (it.sort == "NEAREST" && !Regex("""\b(gan|quanh|vi tri|nearby|nearest)\b""").containsMatchIn(AssistantSearchHints.normalize(text))) {
                it.copy(sort = "RATING")
            } else it
        }
        val pending = when {
            merged.bookingMode == AssistantBookingMode.RECURRING ->
                reply.missingField?.takeIf { it in setOf("venue", "location") }
            isSearch && merged.priceUnit == AssistantPriceUnit.UNKNOWN -> "priceUnit"
            isSearch && reply.missingField == null && merged.date != null &&
                merged.startTime == null && merged.endTime == null &&
                (reply.intent == AssistantIntent.PREPARE_BOOKING || merged.courtLabel != null ||
                    AssistantSearchHints.asksAvailability(text)) -> "time"
            !isSearch || merged.priceUnit != AssistantPriceUnit.TOTAL -> reply.missingField
            merged.startTime == null || merged.endTime == null -> "time"
            merged.date == null -> "date"
            else -> reply.missingField?.takeUnless { it == "priceUnit" }
        }
        return Plan(merged, pending)
    }
}
