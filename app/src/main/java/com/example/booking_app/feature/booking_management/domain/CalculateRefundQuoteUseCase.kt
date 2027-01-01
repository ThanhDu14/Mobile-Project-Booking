package com.example.booking_app.feature.booking_management.domain

/** Uses a supplied server-time estimate; only the server determines the final refund. */
class CalculateRefundQuoteUseCase {
    operator fun invoke(
        status: RefundPolicy.Status,
        paymentMethod: RefundPolicy.PaymentMethod,
        paidAmount: Long,
        serverNowEstimateMillis: Long,
        startMillis: Long,
        checkedIn: Boolean
    ): RefundPolicyQuote {
        val result = RefundPolicy.calculate(
            status, paymentMethod, paidAmount, serverNowEstimateMillis, startMillis, checkedIn
        )
        // Compute signed whole minutes without overflowing the millisecond subtraction.
        val remainder = startMillis % MINUTE_MILLIS - serverNowEstimateMillis % MINUTE_MILLIS
        val quotientDifference = startMillis / MINUTE_MILLIS - serverNowEstimateMillis / MINUTE_MILLIS + remainder / MINUTE_MILLIS
        val remainderDifference = remainder % MINUTE_MILLIS
        val minutes = when {
            quotientDifference > 0 && remainderDifference < 0 -> quotientDifference - 1
            quotientDifference < 0 && remainderDifference > 0 -> quotientDifference + 1
            else -> quotientDifference
        }
        val early = serverNowEstimateMillis <= Long.MAX_VALUE - EARLY_MILLIS &&
            startMillis >= serverNowEstimateMillis + EARLY_MILLIS
        val explanation = when {
            result == null -> "Không đủ điều kiện hủy theo giờ máy chủ ước tính."
            paidAmount == 0L -> "Bạn chưa trả tiền trước nên hủy đơn không phát sinh tiền hoàn."
            status == RefundPolicy.Status.PENDING ->
                "Đơn chờ duyệt dự kiến được hoàn toàn bộ tiền đã trả, chủ sân chuyển khoản lại cho bạn."
            early -> "Hủy trước giờ chơi từ 4 giờ dự kiến được hoàn toàn bộ tiền đã trả, chủ sân chuyển khoản lại cho bạn."
            paymentMethod == RefundPolicy.PaymentMethod.TRANSFER_DEPOSIT ->
                "Hủy khi còn dưới 4 giờ tới giờ chơi dự kiến mất toàn bộ tiền cọc."
            else ->
                "Hủy khi còn dưới 4 giờ tới giờ chơi dự kiến bị trừ phí 30% tiền đã trả (làm tròn xuống nghìn đồng), " +
                    "chủ sân chuyển khoản lại phần còn lại."
        } + " Máy chủ quyết định kết quả cuối cùng."
        return RefundPolicyQuote(
            isEligibleForCancel = result != null,
            isEarlyCancel = early,
            minutesUntilStart = minutes,
            paidAmount = paidAmount,
            penaltyAmount = result?.penaltyAmount ?: 0L,
            refundAmount = result?.refundAmount ?: 0L,
            policyExplanation = explanation
        )
    }

    private companion object {
        const val MINUTE_MILLIS = 60_000L
        const val EARLY_MILLIS = 240L * MINUTE_MILLIS
    }
}
