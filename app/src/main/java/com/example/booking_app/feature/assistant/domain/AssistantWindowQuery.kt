package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.schedule.SlotMath
import com.example.booking_app.core.schedule.TimeOfDay
import java.time.LocalDate
import java.util.Locale
import java.time.ZoneId

/** An explicit, read-only availability question. Ambiguous hours stay in the clarification flow. */
object AssistantWindowQuery {
    fun shift(start: String?, end: String?, delta: Int): Pair<String, String>? {
        val from = TimeOfDay.parse(start)?.minutes ?: return null
        val until = TimeOfDay.parseEnd(end)?.minutes ?: return null
        if (delta !in setOf(-30, 30) || from + delta < 0 || until + delta > TimeOfDay.END_OF_DAY ||
            until - from !in 60..SlotMath.MAX_SINGLE_MINUTES || from % 30 != 0 || until % 30 != 0) return null
        return TimeOfDay(from + delta).toHhmm() to TimeOfDay(until + delta).toHhmm()
    }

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
        return if (parse(text) == null) "Chọn từ 60 phút đến 4 giờ liên tục, theo từng khung 30 phút." else null
    }

    fun parse(text: String): AssistantPatch? {
        val values = pattern.matchEntire(text.trim().replace(Regex("""\s+"""), " "))?.groupValues ?: return null
        val day = runCatching { LocalDate.of(values[5].toInt(), values[4].toInt(), values[3].toInt()) }.getOrNull() ?: return null
        val (start, end) = interval(values, 6) ?: return null
        return AssistantPatch(venueQuery = values[2], courtLabel = "Sân " + values[1],
            date = day.toString(), startTime = start, endTime = end)
    }

    private fun interval(values: List<String>, offset: Int): Pair<String, String>? {
        fun minutes(index: Int): Int? {
            val hour = values[index].toInt()
            val adjusted = when (AssistantSearchHints.normalize(values[index + 2])) {
                "sang" -> hour.takeIf { it in 0..11 }
                "toi", "chieu" -> when (hour) {
                    in 1..11 -> hour + 12
                    in 13..23 -> hour
                    else -> null
                }
                else -> hour.takeIf { it == 0 || it in 12..23 }
            } ?: return null
            val minute = values[index + 1].toIntOrNull() ?: 0
            if (minute != 0 && minute != 30) return null
            return adjusted * 60 + minute
        }
        val end = minutes(offset + 3) ?: return null
        val start = minutes(offset) ?: if (values[offset + 2].isEmpty() && values[offset + 5].isEmpty()) {
            val hour = values[offset].toInt()
            val minute = values[offset + 1].toIntOrNull() ?: 0
            val rawStart = hour * 60 + minute
            if ((minute == 0 || minute == 30) && end >= 12 * 60 && end - rawStart in 60..SlotMath.MAX_SINGLE_MINUTES) rawStart else null
        } else null
        if (start == null || end - start !in 60..SlotMath.MAX_SINGLE_MINUTES) return null
        fun hhmm(min: Int) = String.format(Locale.ROOT, "%02d%02d", min / 60, min % 60)
        return hhmm(start) to hhmm(end)
    }

    private const val relative = "(hôm nay|hom nay|nay|ngày mai|ngay mai|mai|ngày kia|ngay kia)"
    private const val time = """(\d{1,2})(?:h|:(?=\d))(\d{2})?(?: (sáng|sang|tối|toi|chiều|chieu))?"""
    private val shortWindow = Regex("""(?:$relative )?(?:từ |tu )?$time *(?:đến|den|-|–) *$time(?: $relative)?""", RegexOption.IGNORE_CASE)
    private val availableWindow = Regex(
        """(?:$relative )?(?:tìm|tim|kiếm|kiem|còn|con) (?:sân|san) (?:trống|trong|trốg|trog) (.+?)(?: không| khong| ko)?""",
        RegexOption.IGNORE_CASE,
    )
    private val slotRequest = Regex("""(?:check|kiểm tra|kiem tra) slot(?: sân| san)? (.+)""", RegexOption.IGNORE_CASE)

    fun availability(text: String, previous: AssistantPatch): AssistantPatch? {
        val clean = text.trim().trimEnd('.', '?', '!').replace(Regex("""\s+"""), " ")
        val input = slotRequest.matchEntire(clean)?.groupValues?.get(1)
            ?: availableWindow.matchEntire(clean)?.destructured?.let { (day, range) -> "$day $range".trim() }
            ?: return null
        if (!shortWindow.matches(input)) return null
        return continuation(input, previous)?.takeIf { it.startTime != null && it.endTime != null }
    }

    // This requires interpreting a duration. Only use the grammar as a fallback,
    // after the normal provider path, and only with an explicit day and end period.
    private val endingAt = Regex(
        """(hom nay|ngay mai|mai) (?:muon )?(?:danh|choi) cau(?: long)? (?:o |tai )?(?:quan |q ?)([1-9]|1[0-2]) """ +
            """(?:trong )?(mot|hai|ba|bon|[1-4]) (?:tieng|gio) (?:xong|ket thuc) (?:luc )?""" +
            """(sau|bay|tam|chin|muoi|muoi mot|[6-9]|10|11) (?:gio|h) toi"""
    )
    private val numbers = listOf("", "mot", "hai", "ba", "bon", "nam", "sau", "bay", "tam", "chin", "muoi", "muoi mot")

    fun endingFallback(text: String): AssistantSearchHints.FallbackSearch? {
        if (Regex("""[+−-]|\d[.,]\d""").containsMatchIn(text)) return null
        val (day, area, duration, hour) = endingAt.matchEntire(AssistantSearchHints.normalize(text))?.destructured ?: return null
        fun number(word: String) = word.toIntOrNull() ?: numbers.indexOf(word)
        val end = number(hour) + 12
        val start = end - number(duration)
        val patch = continuation("$day ${start}h-${end}h", AssistantPatch()) ?: return null
        if (patch.date == null || patch.startTime == null || patch.endTime == null) return null
        return AssistantSearchHints.FallbackSearch(area, patch)
    }

    private val dateOnly = Regex(relative, RegexOption.IGNORE_CASE)

    /** Parse only the entire reply. Preserve punctuation so that a time range cannot become a price. */
    private val partDay = Regex("""(sang|chieu|toi) (nay|mai)""")
    private val plainHours = Regex("""(\d{1,2})h? *(?:toi|den|-) *(\d{1,2})h?""")
    fun dayPart(text: String) = partDay.matchEntire(AssistantSearchHints.normalize(text))?.groupValues?.get(1)

    fun continuation(text: String, previous: AssistantPatch, hint: String? = null): AssistantPatch? {
        val n = AssistantSearchHints.normalize(text)
        val part = partDay.matchEntire(n)
        if (part != null) {
            val day = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(if (part.groupValues[2] == "mai") 1L else 0L)
            return previous.copy(date = day.toString(), startTime = null, endTime = null)
        }
        val simple = plainHours.matchEntire(text.trim().lowercase(Locale.ROOT).replace("tới", "toi").replace("đến", "den"))
        if (simple != null && hint != null && simple.groupValues.drop(1).all { it.toInt() in 1..11 }) {
            val (from, to) = simple.destructured
            return continuation("${from}h $hint đến ${to}h $hint", previous)
        }
        val input = text.trim().trimEnd('.', '?', '!').replace(",", " ").replace(Regex("""\s+"""), " ")
        val window = shortWindow.matchEntire(input)
        val day = if (window == null) dateOnly.matchEntire(input)?.value ?: return null else {
            val prefix = window.groupValues[1]
            val suffix = window.groupValues[8]
            if (prefix.isNotEmpty() && suffix.isNotEmpty()) return null
            prefix.ifEmpty { suffix }
        }
        val today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))
        val dated = previous.copy(date = when (AssistantSearchHints.normalize(day)) {
            "" -> previous.date
            "ngay mai", "mai" -> today.plusDays(1).toString()
            "ngay kia" -> today.plusDays(2).toString()
            else -> today.toString()
        })
        if (window == null) return dated
        val values = window.groupValues
        val times = interval(values, 2)
        return dated.copy(startTime = times?.first, endTime = times?.second)
    }
}
