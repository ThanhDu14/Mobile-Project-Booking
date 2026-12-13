package com.example.booking_app.core.assistant

import kotlinx.serialization.Serializable

@Serializable enum class AssistantActionKind { OPEN_SEARCH, OPEN_VENUE, OPEN_BOOKING_GRID, OPEN_RECURRING_BOOKING, OPEN_MY_BOOKINGS, OPEN_BOOKING_DETAIL, OPEN_GUIDE }
@Serializable data class AssistantPriceConstraint(val unit: String, val minVnd: Long? = null, val maxVnd: Long? = null)
@Serializable data class AssistantAction(
    val kind: AssistantActionKind, val venueId: String? = null, val courtId: String? = null,
    val date: String? = null, val startTime: String? = null, val endTime: String? = null,
    val bookingId: String? = null, val guideTopic: String? = null,
    val nearest: Boolean = false,
    val actionId: String = java.util.UUID.randomUUID().toString(), val priceConstraint: AssistantPriceConstraint? = null,
    val quotedHourly: Long? = null, val matchedCourtName: String? = null, val matchedVenueName: String? = null,
) {
    init {
        if (date != null || startTime != null || endTime != null) {
            val window = requireNotNull(com.example.booking_app.core.schedule.BookingSearchWindow.parse(date, startTime, endTime)) {
                "AssistantAction window requires valid date and times"
            }
            require(window.start.minutes < window.end.minutes) {
                "AssistantAction startTime must be before endTime"
            }
        }
    }
}
