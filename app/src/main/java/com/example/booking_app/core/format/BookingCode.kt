package com.example.booking_app.core.format

/** Keep this format aligned with short-code lookup in checkin-booking. */
fun bookingShortCode(bookingId: String): String {
    val suffix = bookingId.replace("-", "").replace("_", "").takeLast(4).uppercase().ifEmpty { "0000" }
    return "SN$suffix"
}

fun bookingGroupCode(groupId: String): String = groupId.replace("-", "").uppercase()
