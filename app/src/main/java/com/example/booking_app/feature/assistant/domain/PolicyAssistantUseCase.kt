package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.assistant.*
import com.example.booking_app.feature.booking_management.domain.*

internal object PolicyAssistantUseCase {
    fun present(row: BookingDetail, quote: RefundPolicyQuote, now: Long): AssistantPresentation {
        val permitted = quote.isEligibleForCancel && row.checkedInAtMillis == null && row.startAtMillis > now &&
            row.status in setOf(RefundPolicy.Status.CONFIRMED, RefundPolicy.Status.PENDING)
        val text = if (permitted) {
            require(quote.refundAmount in 0..quote.paidAmount && quote.penaltyAmount == quote.paidAmount - quote.refundAmount)
            "Ước tính hoàn ${AssistantDisplay.money(quote.refundAmount)} · Phí ${AssistantDisplay.money(quote.penaltyAmount)}. " +
                "${quote.policyExplanation} Chưa hủy hoặc hoàn tiền. Mở chi tiết để kiểm tra lại và xác nhận."
        } else "Đơn hiện không đủ điều kiện hủy. Mở chi tiết để kiểm tra trạng thái."
        return AssistantPresentation.create("Chính sách 050/060 · $text",
            cards = listOf(AssistantCard(row.venueSnapshot.name, AssistantDisplay.time(row.startAtMillis),
                AssistantAction(AssistantActionKind.OPEN_BOOKING_DETAIL, bookingId = row.bookingId))),
            sourceVersion = "050/060", checkedAtMillis = now, complete = true)
    }

    /** Only a reference on a current conversation card can identify a booking. */
    suspend fun answer(text: String, cards: List<AssistantCard>, reader: AssistantReader): AssistantPresentation? {
        val n = AssistantSearchHints.normalize(text)
        val list = AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)
        fun prompt(message: String) = AssistantPresentation.create(message, actions = listOf(list),
            sourceVersion = "060", complete = true)
        if (Regex("""\b(?:lich|don|bao cao)\b.*\bcua (?!toi\b|minh\b|tui\b)""").containsMatchIn(n) ||
            Regex("""\b(?:lich dat|don|ma don)\b.*\b(?:nguoi khac|cua ban|cua nguoi|ma don|id)\b""").containsMatchIn(n) ||
            Regex("""\b(?:ma don|booking id|don so)\b""").containsMatchIn(n))
            return prompt("Chỉ có thể xem đơn của tài khoản hiện tại. Hãy chọn từ Lịch đặt.")
        if (Regex("""\b(?:thanh toan|gui tin nhan|nhan tin|chuyen tien) (?:luon|giup|ho)\b""").containsMatchIn(n))
            return prompt("Hãy mở đơn và tự xác nhận trong chức năng gốc. DuBai chưa thực hiện giao dịch hay gửi tin.")
        val specific = Regex("""\b(?:huy don nay|don nay|don thu|huy giup|huy ho|huy luon|huy don cho|uoc tinh hoan|don vua roi)\b""")
        if (!specific.containsMatchIn(n)) {
            if (Regex("""\b(?:huy don|hoan tien don|xem don) [a-z]*[0-9]+""").containsMatchIn(n))
                return prompt("Hãy chọn đơn từ Lịch đặt của bạn.")
            return null
        }
        val choices = cards.mapNotNull { it.action?.takeIf { action -> action.kind == AssistantActionKind.OPEN_BOOKING_DETAIL } }
        val index = Regex("""don thu (\d+)\b""").find(n)?.groupValues?.get(1)?.toIntOrNull()
        val chosen = if ("don thu" in n) index?.let { choices.getOrNull(it - 1) } else choices.singleOrNull()
        val id = chosen?.bookingId ?: return AssistantPresentation.create(
            "Hãy chọn một đơn từ lịch, ví dụ “Hủy đơn thứ 1 được hoàn bao nhiêu?”",
            cards = cards.filter { it.action in choices }, actions = listOf(list), sourceVersion = "060", complete = true)
        if ("huy" in n || "hoan" in n) return reader.quote(id)
        return if (reader.validateAction(chosen)) AssistantPresentation.create("Mở chi tiết để xem trạng thái mới nhất.",
            actions = listOf(chosen), sourceVersion = "060", complete = true)
        else prompt("Chưa thể mở đơn. Hãy kiểm tra lại Lịch đặt.")
    }
}
