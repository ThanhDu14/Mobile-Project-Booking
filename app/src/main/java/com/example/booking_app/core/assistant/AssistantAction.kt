package com.example.booking_app.core.assistant

import kotlinx.serialization.Serializable

@Serializable
enum class AssistantActionKind(val mode: AssistantMode = AssistantMode.PLAYER) {
    OPEN_SEARCH, OPEN_VENUE, OPEN_BOOKING_GRID, OPEN_RECURRING_BOOKING, OPEN_MY_BOOKINGS, OPEN_BOOKING_DETAIL, OPEN_GUIDE,
    OPEN_OWNER_BOOKINGS(AssistantMode.OWNER),
    OPEN_OWNER_CALENDAR(AssistantMode.OWNER),
    OPEN_OWNER_MESSAGES(AssistantMode.OWNER),
    OPEN_OWNER_VENUES(AssistantMode.OWNER),
    OPEN_OWNER_STATISTICS(AssistantMode.OWNER),
    OPEN_ADMIN_APPLICATIONS(AssistantMode.ADMIN),
    OPEN_ADMIN_REPORTS(AssistantMode.ADMIN),
    OPEN_ADMIN_USERS(AssistantMode.ADMIN),
    OPEN_ADMIN_VENUES(AssistantMode.ADMIN),
    OPEN_ADMIN_TOOLS(AssistantMode.ADMIN),
}
@Serializable data class AssistantPriceConstraint(val unit: String, val minVnd: Long? = null, val maxVnd: Long? = null)
@Serializable data class AssistantAction(
    val kind: AssistantActionKind, val venueId: String? = null, val courtId: String? = null,
    val date: String? = null, val startTime: String? = null, val endTime: String? = null,
    val bookingId: String? = null, val guideTopic: String? = null,
    val actionId: String = java.util.UUID.randomUUID().toString(), val priceConstraint: AssistantPriceConstraint? = null,
)
