package com.example.booking_app.feature.admin.domain.model

/** Khoảng thời gian thống kê trên trang Tổng quan, tính theo giờ Việt Nam. */
enum class AdminStatsRange(val days: Long) { TODAY(1), WEEK(7), MONTH(30) }

/** Số liệu đếm trực tiếp từ Firestore (không phụ thuộc cron systemStats). */
data class AdminLiveStats(
    val range: AdminStatsRange,
    val totalUsers: Long,
    val newUsers: Long,
    val bookings: Long,
    /** Tiền người chơi đã trả cho các đơn tạo trong kỳ, trừ phần đã hoàn. */
    val collected: Long,
    val venuesActive: Long,
    val venuesSetup: Long,
    val venuesHidden: Long,
    val venuesLocked: Long,
    val computedAtMillis: Long,
)
