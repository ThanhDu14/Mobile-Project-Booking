package com.example.booking_app.feature.admin.domain.model

data class AdminVenueItem(
    val venueId: String,
    val name: String,
    val address: String,
    val status: String,
    val ownerId: String,
    val courtCount: Int = 0,
    val minPricePerHour: Long = 0,
    val phone: String = "",
    val ownerName: String = "",
    val ownerEmail: String = "",
) {
    val isLocked: Boolean get() = status.equals("LOCKED", ignoreCase = true)
}

/** Bộ lọc màn Quản lý cơ sở; [status] null = tất cả. */
enum class AdminVenueFilter(val status: String?) {
    ALL(null), ACTIVE("ACTIVE"), SETUP("SETUP"), HIDDEN("HIDDEN"), LOCKED("LOCKED")
}
