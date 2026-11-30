package com.example.booking_app.feature.owner.domain.model

import com.google.firebase.firestore.GeoPoint
import com.google.firebase.Timestamp

data class OwnerVenue(
    val id: String,
    val ownerId: String,
    val name: String,
    val address: String,
    val districtId: String,
    val location: GeoPoint?,
    val openTime: String,
    val closeTime: String,
    val phone: String,
    val amenityIds: List<String>,
    val photoPaths: List<String>,
    val courtCount: Int,
    val acceptsRecurring: Boolean,
    val status: String,
    /** Tài khoản nhận tiền (chuyển khoản giả lập); `null` khi chưa thiết lập. */
    val payoutAccount: com.example.booking_app.feature.payment.domain.model.PayoutAccount? = null,
    /** Giá thấp nhất trong bảng giá (server tự tính); 0 khi chưa có bảng giá. */
    val minPricePerHour: Long = 0,
    /** Số sân khai trong hồ sơ đăng ký; phải tạo đủ mới mở được cơ sở. */
    val declaredCourtCount: Int = 1,
) {
    /** Cơ sở mới được duyệt: chưa hiển thị với người chơi cho tới khi chủ sân hoàn tất thiết lập. */
    val inSetup: Boolean get() = status == STATUS_SETUP
    val requiredCourtCount: Int get() = declaredCourtCount.coerceAtLeast(1)
    val hasCourts: Boolean get() = courtCount >= requiredCourtCount
    val hasPrices: Boolean get() = minPricePerHour > 0
    val hasPayout: Boolean get() = payoutAccount != null
    val readyToPublish: Boolean get() = hasCourts && hasPrices && hasPayout

    companion object { const val STATUS_SETUP = "SETUP" }
}

data class VenueEditableFields(
    val name: String,
    val address: String,
    val districtId: String,
    val location: GeoPoint?,
    val openTime: String,
    val closeTime: String,
    val phone: String,
    val amenityIds: List<String>,
    val photoPaths: List<String>,
    val courtCount: Int,
    val acceptsRecurring: Boolean,
    val status: String
)

data class OwnerCourt(
    val id: String,
    val name: String,
    val surfaceType: String,
    val isActive: Boolean,
    val sortOrder: Int
)

data class CourtFields(
    val name: String,
    val surfaceType: String,
    val isActive: Boolean,
    val sortOrder: Int
)

data class OwnerPriceRule(
    val id: String,
    val daysOfWeek: List<Int>,
    val startTime: String,
    val endTime: String,
    val pricePerHour: Long,
    val label: String
)

data class OwnerSlot(
    val id: String,
    val venueId: String,
    val courtId: String,
    val date: String,
    val startAt: Timestamp?,
    val endAt: Timestamp?,
    val status: String,
    val blockReason: String?,
    val bookingId: String?,
    val holdBy: String?
)
