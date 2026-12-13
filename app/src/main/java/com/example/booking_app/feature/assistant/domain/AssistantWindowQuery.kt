package com.example.booking_app.feature.assistant.domain

import java.time.LocalDate
import java.util.Locale

/** An explicit, read-only availability question. Ambiguous hours stay in the clarification flow. */
object AssistantWindowQuery {
    private val pattern = Regex(
        """(?:sân|san) (\d{1,3}) (?:tại |tai |ở |o )?((?:cơ sở|co so|clb) [\p{L}\d .-]{1,60}?) (?:ngày|ngay) (\d{1,2})/(\d{1,2})/(\d{4}) (?:từ|tu) (\d{1,2})[h:](00|30)?(?: (sáng|sang|tối|toi|chiều|chieu))? (?:đến|den|-) (\d{1,2})[h:](00|30)?(?: (sáng|sang|tối|toi|chiều|chieu))? (?:còn trống không|con trong khong)\??""",
        RegexOption.IGNORE_CASE,
    )

    /** An invalid explicit date or ambiguous hour must never turn into a different booking. */
    fun clarification(text: String): String? {
        val values = pattern.matchEntire(text.trim().replace(Regex("""\s+"""), " "))?.groupValues ?: return null
        if (runCatching { LocalDate.of(values[5].toInt(), values[4].toInt(), values[3].toInt()) }.isFailure) {
            return "Ngày bạn nhập không hợp lệ. Bạn kiểm tra lại ngày, tháng và năm nhé."
        }
        if (listOf(6, 9).any { values[it].toInt() in 1..11 && values[it + 2].isEmpty() }) {
            return "Bạn muốn chơi buổi sáng hay buổi tối? Bạn có thể ghi rõ 6h sáng hoặc 18h."
        }
        return if (parse(text) == null) "Hãy chọn giờ kết thúc sau giờ bắt đầu ít nhất 60 phút, theo từng khung 30 phút." else null
    }

    fun parse(text: String): AssistantPatch? {
        val values = pattern.matchEntire(text.trim().replace(Regex("""\s+"""), " "))?.groupValues ?: return null
        val day = runCatching { LocalDate.of(values[5].toInt(), values[4].toInt(), values[3].toInt()) }.getOrNull() ?: return null
        fun minutes(index: Int): Int? {
            val hour = values[index].toInt()
            val adjusted = when (AssistantSearchHints.normalize(values[index + 2])) {
                "sang" -> hour.takeIf { it in 0..11 }
                "toi", "chieu" -> hour.takeIf { it in 1..11 }?.plus(12)
                else -> hour.takeIf { it == 0 || it in 12..23 }
            } ?: return null
            return adjusted * 60 + (values[index + 1].toIntOrNull() ?: 0)
        }
        val start = minutes(6) ?: return null
        val end = minutes(9) ?: return null
        if (end - start < 60) return null
        fun hhmm(min: Int) = String.format(Locale.ROOT, "%02d%02d", min / 60, min % 60)
        return AssistantPatch(venueQuery = values[2], courtLabel = "Sân " + values[1],
            date = day.toString(), startTime = hhmm(start), endTime = hhmm(end))
    }
}
