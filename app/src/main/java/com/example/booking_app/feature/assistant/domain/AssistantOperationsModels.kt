package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.core.assistant.AssistantMode
import kotlinx.serialization.Serializable

@Serializable
data class AssistantOperationsRequest(
    val mode: AssistantMode,
    val text: String,
    val requestId: String,
    val conversationId: String,
    val contextRevision: Long,
    val venueId: String? = null,
    val action: String = "ASSISTANT_OPERATIONS",
)

@Serializable
data class AssistantOperationsReply(
    val requestId: String,
    val conversationId: String,
    val contextRevision: Long,
    val operations: AssistantOperationsResult,
) {
    fun matches(request: AssistantOperationsRequest) = requestId == request.requestId &&
        conversationId == request.conversationId && contextRevision == request.contextRevision
}

@Serializable
data class AssistantVenueChoice(val id: String, val name: String)

@Serializable
enum class AssistantOperationsStatus {
    GUIDE, UNCLEAR, SELECT_VENUE, NO_VENUE, INVALID_PERIOD, INCOMPLETE, STATISTICS, SUMMARY,
}

@Serializable
data class AssistantOperationsCounts(
    val pendingApplications: Int? = null,
    val openReports: Int? = null,
    val pendingBookings: Int? = null,
    val confirmedBookings: Int? = null,
    val completedBookings: Int? = null,
    val waitingCheckIn: Int? = null,
    val checkedIn: Int? = null,
    val bookedSlots: Int? = null,
    val blockedSlots: Int? = null,
)

@Serializable
data class AssistantOperationsResult(
    val status: AssistantOperationsStatus,
    val targets: List<AssistantActionKind> = emptyList(),
    val venue: AssistantVenueChoice? = null,
    val choices: List<AssistantVenueChoice> = emptyList(),
    val from: String? = null,
    val to: String? = null,
    val counts: AssistantOperationsCounts? = null,
    val checkedAt: Long? = null,
    val topic: String? = null,
)
