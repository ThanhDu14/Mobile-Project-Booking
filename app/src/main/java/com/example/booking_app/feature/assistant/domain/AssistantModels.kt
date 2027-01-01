package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.assistant.AssistantAction
import kotlinx.serialization.Serializable
import java.util.UUID

enum class AssistantPhase { IDLE, SUBMITTING, READING, READY, FAILED }

@Serializable enum class AssistantIntent { GUIDE, SEARCH, PREPARE_BOOKING, MY_BOOKINGS, BOOKING_STATUS, POLICY, UNCLEAR, OFF_TOPIC }
@Serializable enum class AssistantPriceUnit { HOUR, TOTAL, UNKNOWN }
@Serializable enum class AssistantBookingMode { SINGLE, RECURRING, UNKNOWN }
@Serializable data class AssistantPatch(
    val venueQuery: String? = null, val courtLabel: String? = null, val districtId: String? = null,
    val date: String? = null, val startTime: String? = null, val endTime: String? = null,
    val priceMin: Long? = null, val priceMax: Long? = null, val priceUnit: AssistantPriceUnit? = null,
    val bookingMode: AssistantBookingMode? = null, val amenityIds: List<String>? = null,
    val sort: String? = null, val period: String? = null,
) {
    fun merge(next: AssistantPatch) = AssistantPatch(
        next.venueQuery ?: venueQuery, next.courtLabel ?: courtLabel, next.districtId ?: districtId,
        next.date ?: date, next.startTime ?: startTime, next.endTime ?: endTime,
        next.priceMin ?: priceMin, next.priceMax ?: priceMax, next.priceUnit ?: priceUnit,
        next.bookingMode ?: bookingMode, next.amenityIds ?: amenityIds, next.sort ?: sort, next.period ?: period,
    )
}
@Serializable data class AssistantContext(
    val intent: AssistantIntent = AssistantIntent.UNCLEAR, val pendingField: String? = null,
    val venueQuery: String? = null, val courtLabel: String? = null, val districtId: String? = null,
    val date: String? = null, val startTime: String? = null, val endTime: String? = null,
    val priceMin: Long? = null, val priceMax: Long? = null, val priceUnit: AssistantPriceUnit? = null,
    val bookingMode: AssistantBookingMode? = null, val amenityIds: List<String>? = null, val sort: String? = null, val period: String? = null, val guideTopic: String? = null,
    @kotlinx.serialization.Transient val dayPart: String? = null,
) {
    companion object {
        fun of(intent: AssistantIntent, pending: String?, p: AssistantPatch) = AssistantContext(intent, pending,
            p.venueQuery, p.courtLabel, p.districtId, p.date, p.startTime, p.endTime, p.priceMin, p.priceMax,
            p.priceUnit, p.bookingMode, p.amenityIds, p.sort, p.period)
    }
}
@Serializable data class AssistantRequest(
    val action: String = "ASSISTANT_PARSE", val requestId: String, val conversationId: String,
    val contextRevision: Long, val text: String, val context: AssistantContext,
    val recentTaskMessages: List<String> = emptyList(), val knowledgeVersion: String = "assistant-guide-2",
)
@Serializable data class AssistantUsage(
    val turnsUsed: Int = 0, val reservedTurns: Int = 0, val turnLimit: Int = 20,
    val tokensUsed: Long = 0, val reservedTokens: Long = 0, val tokenLimit: Long = 20_000,
    val lockedUntil: Long? = null, val resetAt: String? = null, val serviceAvailable: Boolean = false,
) {
    val remaining: Int get() = (turnLimit - turnsUsed - reservedTurns).coerceAtLeast(0)
}
@Serializable data class AssistantReply(
    val requestId: String = "", val conversationId: String = "", val contextRevision: Long = -1,
    val status: String = "UNCLEAR", val intent: AssistantIntent = AssistantIntent.UNCLEAR,
    val patch: AssistantPatch = AssistantPatch(), val missingField: String? = null,
    val guideTopic: String? = null, val templateId: String? = null,
    val answerText: String? = null, val evidenceIds: List<String> = emptyList(),
    val usage: AssistantUsage = AssistantUsage(), val serverNow: String? = null,
    val supportId: String? = null, val source: String? = null,
)
data class AssistantCorrelation(val uid: String, val conversationId: String, val epoch: Long, val contextRevision: Long, val requestId: String) {
    fun matches(other: AssistantCorrelation?) = this == other
    fun accepts(reply: AssistantReply) = requestId == reply.requestId && conversationId == reply.conversationId && contextRevision == reply.contextRevision
}
object AssistantInput {
    fun truncate(value: String, limit: Int): String = value.substring(0, value.offsetByCodePoints(0, minOf(limit, value.codePointCount(0, value.length))))
    fun valid(value: String): Boolean = value.trim().let { it.isNotEmpty() && it.codePointCount(0, it.length) <= 1000 }
    fun redactContacts(value: String): String = value.replace(Regex("[\\p{L}\\p{N}._%+-]+@[\\p{L}\\p{N}.-]+\\.[\\p{L}]{2,}"), "[email]")
        .replace(Regex("(?<![0-9.])(?:\\+?84|0)(?:[ .()-]*[0-9]){8,10}(?![0-9]|\\.[0-9])(?!\\s*(?:đ|vnd)\\b)", RegexOption.IGNORE_CASE), "[phone]")
    fun redact(value: String): String = truncate(redactContacts(value)
        .replace(Regex("(?i)(otp|password|mật khẩu|token|api key|qr)\\s*[:=]?\\s*\\S+"), "[private]"), 1000)
}
@Serializable data class AssistantCard(val title: String, val detail: String, val action: AssistantAction? = null,
    @kotlinx.serialization.Transient val hourlyPrice: Long? = null)
@Serializable data class AssistantMessage(
    val id: String = UUID.randomUUID().toString(), val conversationId: String,
    val fromUser: Boolean, val text: String, val createdAt: Long = System.currentTimeMillis(),
    val cards: List<AssistantCard> = emptyList(), val actions: List<AssistantAction> = emptyList(),
)
