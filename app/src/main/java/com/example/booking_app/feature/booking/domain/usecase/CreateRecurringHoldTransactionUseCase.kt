package com.example.booking_app.feature.booking.domain.usecase

import com.example.booking_app.feature.booking.domain.model.RecurringConfig
import com.example.booking_app.feature.booking.domain.model.RecurringHoldResult
import com.example.booking_app.feature.booking.domain.model.RecurringSession
import com.example.booking_app.feature.booking.domain.repository.RecurringBookingRepository
import javax.inject.Inject

class CreateRecurringHoldTransactionUseCase @Inject constructor(
    private val repository: RecurringBookingRepository
) {
    companion object {
        const val MAX_TRANSACTION_OPERATIONS = 500
    }

    suspend operator fun invoke(
        venueId: String,
        config: RecurringConfig,
        sessions: List<RecurringSession>,
        userId: String,
        requestId: String
    ): Result<RecurringHoldResult> {
        val validSessions = sessions.filter(RecurringSession::isIncluded)
        if (validSessions.size < 4) {
            return Result.failure(
                IllegalArgumentException("Cần tối thiểu 4 buổi hợp lệ để thực hiện giữ chỗ cố định")
            )
        }

        // 041/T021 tính cả lượt đọc nhóm, cơ sở và từng slot trước khi ghi.
        val slots = validSessions.flatMap { it.slotIds }
        val reads = 2 + slots.size
        val writes = 1 + validSessions.size + slots.size
        if (reads + writes >= MAX_TRANSACTION_OPERATIONS) {
            return Result.failure(
                IllegalArgumentException("Số khung giờ đặt vượt quá giới hạn 500 của hệ thống, vui lòng giảm số tuần hoặc số thứ")
            )
        }

        if (validSessions.any { it.slotIds.isEmpty() } || slots.distinct().size != slots.size) {
            return Result.failure(IllegalArgumentException("Buổi đặt thiếu hoặc trùng khung giờ"))
        }

        return repository.holdRecurringBookingTransaction(
            venueId = venueId,
            config = config,
            sessions = validSessions,
            userId = userId,
            requestId = requestId
        )
    }
}
