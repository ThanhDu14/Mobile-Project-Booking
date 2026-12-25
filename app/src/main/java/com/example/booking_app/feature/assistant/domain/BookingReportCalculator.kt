package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.feature.booking_management.domain.*

internal object BookingReportCalculator {
    fun payment(status: PaymentStatus) = when (status) {
        PaymentStatus.UNPAID -> "Chưa trả"
        PaymentStatus.AWAITING_TRANSFER -> "Chờ chuyển khoản"
        PaymentStatus.DEPOSITED -> "Đã cọc"
        PaymentStatus.PAID -> "Đã trả"
        PaymentStatus.REFUND_PENDING -> "Chờ hoàn"
        PaymentStatus.REFUNDED -> "Đã hoàn"
    }

    // Only session documents contribute. No group totals or inferred allocation.
    fun money(rows: List<BookingRangeRow>): String {
        val unique = rows.distinctBy { it.bookingId }
        fun sum(field: (BookingFinance) -> Long?): String {
            var amount = 0L
            for (row in unique) {
                val value = row.finance?.let(field) ?: return "chưa rõ"
                if (value < 0 || amount > Long.MAX_VALUE - value) return "chưa rõ"
                amount += value
            }
            return AssistantDisplay.money(amount)
        }
        val refunded = sum {
            when (it.paymentStatus) {
                PaymentStatus.REFUNDED -> it.refundAmount
                PaymentStatus.REFUND_PENDING -> null
                else -> if ((it.refundAmount ?: 0) > 0) null else 0L
            }
        }
        return "Giá sân ${sum { it.subtotal }} · Sau giảm ${sum { it.total }}\n" +
            "Đã trả ${sum { it.paidAmount }} · Còn lại ${sum { it.remainingAmount }} · Đã hoàn $refunded"
    }
}
