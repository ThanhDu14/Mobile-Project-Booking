package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.schedule.SlotMath
import com.example.booking_app.core.schedule.TimeOfDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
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
        val rawPart1 = AssistantSearchHints.normalize(values[offset + 2])
        val rawPart2 = AssistantSearchHints.normalize(values[offset + 5])
        // Kế thừa buổi (sáng/chiều/tối) giữa đầu và cuối: vd "1h-5h sáng", "7h-9h tối", "2h-4h chiều".
        val part1 = rawPart1.ifEmpty { rawPart2 }
        val part2 = rawPart2.ifEmpty { rawPart1 }
        fun minutes(index: Int, part: String): Int? {
            val hour = values[index].toInt()
            val adjusted = when (part) {
                "sang" -> hour.takeIf { it in 0..12 }
                "trua" -> hour.takeIf { it in 10..14 } ?: (hour + 12).takeIf { hour in 1..2 }
                "toi", "chieu" -> when (hour) {
                    in 1..11 -> hour + 12
                    in 12..24 -> hour
                    else -> null
                }
                else -> hour.takeIf { it == 0 || it in 12..24 }
            } ?: return null
            val minute = values[index + 1].toIntOrNull() ?: 0
            if (minute != 0 && minute != 30) return null
            return adjusted * 60 + minute
        }
        val end = minutes(offset + 3, part2) ?: return null
        val start = minutes(offset, part1) ?: if (part1.isEmpty() && part2.isEmpty()) {
            val hour = values[offset].toInt()
            val minute = values[offset + 1].toIntOrNull() ?: 0
            val rawStart = hour * 60 + minute
            if ((minute == 0 || minute == 30) && end >= 12 * 60 && end - rawStart in 60..SlotMath.MAX_SINGLE_MINUTES) rawStart else null
        } else null
        if (start == null || end - start !in 60..SlotMath.MAX_SINGLE_MINUTES || end > 24 * 60) return null
        fun hhmm(min: Int) = String.format(Locale.ROOT, "%02d%02d", min / 60, min % 60)
        return hhmm(start) to hhmm(end)
    }

    private const val relative = "(hôm nay|hom nay|nay|ngày mai|ngay mai|mai|ngày kia|ngay kia|mốt|mot)"
    private const val calendarDateExpr = """(?:ngày |ngay |mùng |mung )?(\d{1,2})[/\-](\d{1,2})(?:[/\-](\d{4}))?"""
    private const val calendarTextExpr = """(?:ngày |ngay |mùng |mung )(\d{1,2}) (?:tháng |thang )(\d{1,2})(?: (?:năm |nam )?(\d{4}))?"""
    private const val time = """(\d{1,2})(?:h|:(?=\d)| ?giờ| ?gio)(\d{2})?(?: (sáng|sang|trưa|trua|tối|toi|chiều|chieu))?"""
    private val shortWindow = Regex("""(?:$relative )?(?:từ |tu )?$time *(?:đến|den|tới|toi|-|–) *$time(?: $relative)?""", RegexOption.IGNORE_CASE)
    private val embeddedWindow = Regex("""(?:từ |tu |lúc |luc )?$time *(?:đến|den|tới|toi|-|–) *$time""", RegexOption.IGNORE_CASE)
    private val durationWindow = Regex("""(?:từ |tu |lúc |luc )?(\d{1,2})(?:h|:(?=\d)| ?giờ| ?gio)(\d{2})?(?: (sáng|sang|trưa|trua|tối|toi|chiều|chieu))? *(?:trong |chơi |choi |đánh |danh )?([1-4]) *(?:tiếng|tieng|giờ|gio|h)(?: *(rưỡi|ruoi))?\b""", RegexOption.IGNORE_CASE)
    private val durationFirstWindow = Regex(
        """(?:đánh|danh|chơi|choi|đặt|dat|tìm|tim)?\s*(?:trong )?([1-4])\s*(?:tiếng|tieng|giờ|gio|h)(?:\s*(rưỡi|ruoi))?\s*(?:lúc|luc|từ|tu|vào|vao)\s*(\d{1,2})(?:h|:(?=\d)| ?giờ| ?gio)(\d{2})?(?: (sáng|sang|trưa|trua|tối|toi|chiều|chieu))?\b""",
        RegexOption.IGNORE_CASE,
    )

    /** Chuẩn hóa cách nói giờ tiếng Việt: "7 rưỡi" / "7h rưỡi" -> "7h30" (tránh nhầm "2 giờ rưỡi" thời lượng). */
    internal fun normalizeVietnameseClock(text: String): String = text
        .replace(Regex("""(?i)(?<!trong )(?<!chơi )(?<!choi )(?<!đánh )(?<!danh )\b(\d{1,2})\s*(?:h|giờ|gio)?\s*(?:rưỡi|ruoi)\b"""), "$1h30")
    private val calendarDateRegex = Regex("""\b$calendarDateExpr\b""", RegexOption.IGNORE_CASE)
    private val calendarTextRegex = Regex("""\b$calendarTextExpr\b""", RegexOption.IGNORE_CASE)
    private val weekdayOnlyRegex = Regex("""^(?:(?:sang|trua|chieu|toi) )?(?:ngay )?(?:thu (hai|ba|tu|nam|sau|bay|[2-7])|t([2-7])|(chu nhat|cn))(?: (nay|tuan nay|tuan sau))?$""")
    private val weekdayInTextRegex = Regex("""\b(?:ngay )?(?:thu (hai|ba|tu|nam|sau|bay|[2-7])|t([2-7])|(chu nhat|cn))\b(?: (nay|tuan nay|tuan sau)\b)?""")

    /** Đọc ngày lịch (`ngày 4/1`, `4/1/2027`, `ngày 4 tháng 1`), thứ (`thứ 7`, `chủ nhật`) hoặc ngày tương đối (`hôm nay`, `mai`, `mốt`). */
    fun parseFlexibleDate(text: String, today: LocalDate = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))): LocalDate? {
        val trimmed = text.trim()
        // Tránh nhầm khoảng giờ 11h-13h với ngày 4-1
        val withoutTimes = embeddedWindow.replace(trimmed, " ")
        (calendarDateRegex.find(withoutTimes) ?: calendarTextRegex.find(withoutTimes))?.let { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return null
            val mo = m.groupValues[2].toIntOrNull() ?: return null
            val y = m.groupValues[3].toIntOrNull() ?: today.year
            return runCatching { LocalDate.of(y, mo, d) }.getOrNull()
        }
        val n = AssistantSearchHints.normalize(withoutTimes)
        weekdayInTextRegex.find(n)?.let { m ->
            val name = m.groupValues.subList(1, 4).first { it.isNotEmpty() }
            val day = when (name) {
                "hai", "2" -> DayOfWeek.MONDAY; "ba", "3" -> DayOfWeek.TUESDAY; "tu", "4" -> DayOfWeek.WEDNESDAY
                "nam", "5" -> DayOfWeek.THURSDAY; "sau", "6" -> DayOfWeek.FRIDAY; "bay", "7" -> DayOfWeek.SATURDAY
                else -> DayOfWeek.SUNDAY
            }
            return if (m.groupValues[4] == "tuan sau")
                today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).with(TemporalAdjusters.nextOrSame(day))
            else today.with(TemporalAdjusters.nextOrSame(day))
        }
        return when {
            Regex("""\b(?:ngay mai|mai)\b""").containsMatchIn(n) -> today.plusDays(1)
            Regex("""\b(?:ngay kia|mot)\b""").containsMatchIn(n) -> today.plusDays(2)
            Regex("""\b(?:hom nay|hnay|bua nay)\b""").containsMatchIn(n) -> today
            else -> null
        }
    }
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
        val today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))
        val n = AssistantSearchHints.normalize(text)
        val part = partDay.matchEntire(n)
        if (part != null) {
            val day = today.plusDays(if (part.groupValues[2] == "mai") 1L else 0L)
            return previous.copy(date = day.toString(), startTime = null, endTime = null)
        }
        val simple = plainHours.matchEntire(text.trim().lowercase(Locale.ROOT).replace("tới", "toi").replace("đến", "den"))
        if (simple != null && hint != null && simple.groupValues.drop(1).all { it.toInt() in 1..11 }) {
            val (from, to) = simple.destructured
            return continuation("${from}h $hint đến ${to}h $hint", previous)
        }
        val input = normalizeVietnameseClock(text.trim().trimEnd('.', '?', '!')).replace(",", " ").replace(Regex("""\s+"""), " ")
        val strippedSuffix = input.replace(Regex("""(?i)(?:\s+(?:đi|di|nhé|nhe|nha|nhứ|nhu|ạ|a|nhỉ|nhi))+$"""), "").trim()
        val window = shortWindow.matchEntire(strippedSuffix)
        if (window != null) {
            val prefix = window.groupValues[1]
            val suffix = window.groupValues[8]
            if (prefix.isNotEmpty() && suffix.isNotEmpty()) return null
            val day = prefix.ifEmpty { suffix }
            val dated = previous.copy(date = when (AssistantSearchHints.normalize(day)) {
                "" -> previous.date
                "ngay mai", "mai" -> today.plusDays(1).toString()
                "ngay kia", "mot" -> today.plusDays(2).toString()
                else -> today.toString()
            })
            val times = interval(window.groupValues, 2)
            return dated.copy(startTime = times?.first, endTime = times?.second)
        }
        // Trả lời chỉ ngày lịch hoặc thứ (vd "Ngày 4/1 đi", "4/1", "Thứ 7 tuần này") khi đang ở ngữ cảnh tìm sân
        val dateOnlyClean = strippedSuffix.replace(Regex("""(?i)^(?:vào |vao )?"""), "")
        if (dateOnly.matches(dateOnlyClean) || calendarDateRegex.matches(dateOnlyClean) ||
            calendarTextRegex.matches(dateOnlyClean) || weekdayOnlyRegex.matches(AssistantSearchHints.normalize(dateOnlyClean))) {
            val parsedDate = parseFlexibleDate(dateOnlyClean, today) ?: return null
            return previous.copy(date = parsedDate.toString())
        }
        // Khoảng giờ kèm ngày lịch/thứ hoặc nằm trong câu tự nhiên (vd "11h-13h ngày 4/1", "Tôi muốn đánh lúc 18h-20h ngày 4/1 có sân không")
        // Không nuốt câu có lựa chọn "hoặc/hay" (vd "mai 18h-20h hoặc 21h").
        if (Regex("""\b(?:hoac|hay|or)\b""").containsMatchIn(n)) return null
        val embedded = embeddedWindow.find(strippedSuffix)
        if (embedded != null) {
            val times = interval(embedded.groupValues, 1)
            val parsedDate = parseFlexibleDate(strippedSuffix, today)
            if (times != null) {
                return previous.copy(
                    date = parsedDate?.toString() ?: previous.date,
                    startTime = times.first,
                    endTime = times.second,
                )
            }
        }
        // Dạng đảo ngữ thời lượng trước: "Đánh 2 tiếng lúc 19h ngày mai" / "Đánh 1 tiếng rưỡi lúc 18h30 ngày mai"
        val durFirst = durationFirstWindow.find(strippedSuffix)
        if (durFirst != null) {
            val hours = durFirst.groupValues[1].toIntOrNull() ?: return null
            val half = if (durFirst.groupValues[2].isNotEmpty()) 30 else 0
            val h = durFirst.groupValues[3].toIntOrNull() ?: return null
            val mi = durFirst.groupValues[4].toIntOrNull() ?: 0
            val p = AssistantSearchHints.normalize(durFirst.groupValues[5])
            if (mi != 0 && mi != 30) return null
            val startHour = when (p) {
                "sang" -> h.takeIf { it in 0..11 }
                "trua" -> h.takeIf { it in 10..14 } ?: (h + 12).takeIf { h in 1..2 }
                "toi", "chieu" -> if (h in 1..11) h + 12 else h.takeIf { it in 12..23 }
                else -> h.takeIf { it in 12..23 }
            } ?: return null
            val startMin = startHour * 60 + mi
            val durationMin = hours * 60 + half
            val endMin = startMin + durationMin
            if (durationMin !in 60..SlotMath.MAX_SINGLE_MINUTES || endMin > 24 * 60) return null
            val parsedDate = parseFlexibleDate(strippedSuffix, today)
            fun hhmm(v: Int) = String.format(Locale.ROOT, "%02d%02d", v / 60, v % 60)
            return previous.copy(
                date = parsedDate?.toString() ?: previous.date,
                startTime = hhmm(startMin),
                endTime = hhmm(endMin),
            )
        }
        // Dạng "18h chơi 2 tiếng" / "19h trong 1 tiếng rưỡi"
        val dur = durationWindow.find(strippedSuffix)
        if (dur != null) {
            val h = dur.groupValues[1].toIntOrNull() ?: return null
            val mi = dur.groupValues[2].toIntOrNull() ?: 0
            val p = AssistantSearchHints.normalize(dur.groupValues[3])
            val hours = dur.groupValues[4].toIntOrNull() ?: return null
            val half = if (dur.groupValues[5].isNotEmpty()) 30 else 0
            if (mi != 0 && mi != 30) return null
            val startHour = when (p) {
                "sang" -> h.takeIf { it in 0..11 }
                "trua" -> h.takeIf { it in 10..14 } ?: (h + 12).takeIf { h in 1..2 }
                "toi", "chieu" -> if (h in 1..11) h + 12 else h.takeIf { it in 12..23 }
                else -> h.takeIf { it in 12..23 }
            } ?: return null
            val startMin = startHour * 60 + mi
            val durationMin = hours * 60 + half
            val endMin = startMin + durationMin
            if (durationMin !in 60..SlotMath.MAX_SINGLE_MINUTES || endMin > 24 * 60) return null
            val parsedDate = parseFlexibleDate(strippedSuffix, today)
            fun hhmm(v: Int) = String.format(Locale.ROOT, "%02d%02d", v / 60, v % 60)
            return previous.copy(
                date = parsedDate?.toString() ?: previous.date,
                startTime = hhmm(startMin),
                endTime = hhmm(endMin),
            )
        }
        return null
    }
}
