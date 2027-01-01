package com.example.booking_app.feature.assistant.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Câu tìm sân hiểu được trọn vẹn ngay trên máy (quận, ngày, giờ, giá), không cần gọi AI.
 * Còn sót một từ lạ thì trả `null` để AI xử lý: không bao giờ lặng lẽ bỏ điều kiện.
 */
object AssistantFullQuery {
    /** [place] là tên quận bằng chữ, chưa tra danh mục. */
    data class Result(
        val districtNumber: String?, val place: String?, val patch: AssistantPatch,
        val dayPart: String?, val criteria: Int, val mentionsCourt: Boolean,
    )

    private val filler = ("tim kiem san cau long o tai giup minh toi tui cho muon can choi danh dat xem check goi y co con trong " +
        "nao khong ko hong nha nhe a voi di vao luc ngay buoi khoang gia mot vai khu vuc gio tu them thi").split(" ").toSet()
    private val typos = listOf("sna" to "san", "saan" to "san", "cau log" to "cau long", "cau lon" to "cau long")
    private val rejected = Regex("""\b(?:khong|ko|dung) (?:can|phai|muon|lay|chon)\b|\b(?:san|cho|cai|co so) thu (?:hai|ba|[1-3])\b|\b(?:san|cho|don|co so|gio) (?:nay|do|kia)\b|\b(?:ca buoi|tong)\b""")
    private val district = Regex("""\b(?:quan|q) ?(1[0-2]|[1-9])\b""")
    private val price = Regex("""\b(?:duoi|toi da|tren|tu) \d+ ?(?:k|nghin|ngan|dong|d)\b(?: (?:mot |moi )?(?:gio|h)\b)?""")
    private const val part = "(sang|trua|chieu|toi)"
    private val relativeDay = Regex("""\b(?:(?:buoi )?$part )?(?:ngay )?(hom nay|nay|mai|kia)\b""")
    private val weekday = Regex("""\b(?:(?:buoi )?$part )?(?:ngay )?(?:thu (hai|ba|tu|nam|sau|bay|[2-7])|t([2-7])|(chu nhat|cn))\b(?: (nay|tuan nay|tuan sau)\b)?""")
    private const val clock = """(\d{1,2})(?:h|(?: ?gio))?(00|30)?(?: $part)?"""
    private val window = Regex("""\b(?:tu )?$clock (?:den|toi) (\d{1,2})(?:h| ?gio)(00|30)?(?: $part)?\b""")
    private val lonePart = Regex("""\b(?:buoi (sang|trua|chieu|toi)|(sang|trua|chieu))\b""")
    private val cheap = Regex("""\b(?:gia re(?: nhat)?|re nhat|re re|re|gia mem|gia thap(?: nhat)?|tiet kiem)\b""")
    private val rated = Regex("""\b(?:danh gia (?:cao|tot)(?: nhat)?|nhieu sao|duoc khen nhieu)\b""")

    fun parse(text: String, today: LocalDate = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))): Result? {
        val raw = text.lowercase(Locale.ROOT)
            .replace(Regex("""(\d{1,2}):(00|30)\b"""), "$1h$2")
            .replace(Regex("""(\d{1,2}h?(?:00|30)?)\s*[-–]\s*(?=\d{1,2}h)"""), "$1 đến ")
            .replace(Regex("""\b(\d{1,2}h(?:00|30)?)\s+(\d{1,2}h(?:00|30)?)\b"""), "$1 đến $2")
        if (Regex("""\d[.,/]\d|[-−+]\s*\d""").containsMatchIn(raw)) return null
        var rest = AssistantLocalSearch.normalizeBudget(raw)
        for ((wrong, right) in typos) rest = rest.replace(Regex("\\b$wrong\\b"), right)
        if (rejected.containsMatchIn(rest)) return null
        var count = 0
        fun take(pattern: Regex): MatchResult? = pattern.find(rest)?.also {
            rest = rest.removeRange(it.range).replace(Regex(" +"), " ").trim()
            count++
        }

        val number = take(district)?.groupValues?.get(1)
        // "T7 này" phải được đọc trước, không thì chữ "này" bị hiểu là hôm nay.
        val named = take(weekday)
        val near = if (named == null) take(relativeDay) else null
        val date = when {
            near != null -> today.plusDays(when (near.groupValues[2]) { "mai" -> 1L; "kia" -> 2L; else -> 0L })
            named != null -> weekdayDate(named, today)
            else -> null
        }
        var dayPart = (near ?: named)?.groupValues?.get(1)?.ifEmpty { null }
        val budget = take(price)?.let { AssistantLocalSearch.parse(it.value)?.takeUnless { p -> p.emptyRange } ?: return null }
        val times = take(window)
        if (dayPart == null) take(lonePart)?.let {
            dayPart = it.groupValues[1].ifEmpty { it.groupValues[2] }
            count--
        }
        val hours = if (times == null) null else interval(times, dayPart) ?: return null
        val sort = when {
            take(cheap) != null -> "PRICE_ASC"
            take(rated) != null -> "RATING"
            else -> null
        }
        val left = rest.split(" ").filter(String::isNotEmpty)
        // Phần còn lại chỉ được phép là một cụm liền nhau (tên quận); tra danh mục không có thì nhường AI.
        val unknown = left.withIndex().filter { it.value !in filler }
        val place = if (unknown.isEmpty()) null else {
            val from = unknown.first().index; val to = unknown.last().index
            if (number != null || to - from > 3) return null
            count++
            left.subList(from, to + 1).joinToString(" ").removePrefix("quan ").removePrefix("huyen ")
        }
        if (count == 0) return null
        return Result(number, place, AssistantPatch(date = date?.toString(), startTime = hours?.first, endTime = hours?.second,
            priceMin = budget?.min, priceMax = budget?.max,
            priceUnit = budget?.let { if (it.askUnit) AssistantPriceUnit.UNKNOWN else AssistantPriceUnit.HOUR }, sort = sort),
            dayPart, count, left.any { it in setOf("san", "choi", "danh") })
    }

    private fun weekdayDate(match: MatchResult, today: LocalDate): LocalDate {
        val name = match.groupValues.subList(2, 5).first { it.isNotEmpty() }
        val day = when (name) {
            "hai", "2" -> DayOfWeek.MONDAY; "ba", "3" -> DayOfWeek.TUESDAY; "tu", "4" -> DayOfWeek.WEDNESDAY
            "nam", "5" -> DayOfWeek.THURSDAY; "sau", "6" -> DayOfWeek.FRIDAY; "bay", "7" -> DayOfWeek.SATURDAY
            else -> DayOfWeek.SUNDAY
        }
        return if (match.groupValues[5] == "tuan sau")
            today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).with(TemporalAdjusters.nextOrSame(day))
        else today.with(TemporalAdjusters.nextOrSame(day))
    }

    /** Giờ 1–11 không rõ sáng hay tối thì không đoán. */
    private fun interval(match: MatchResult, dayPart: String?): Pair<String, String>? {
        val g = match.groupValues
        val endPart = g[6].ifEmpty { null } ?: dayPart
        val startPart = g[3].ifEmpty { null } ?: endPart
        fun minutes(hour: String, half: String, period: String?): Int? {
            val h = hour.toInt()
            val adjusted = when (period) {
                "sang" -> h.takeIf { it in 0..12 }
                "trua" -> h.takeIf { it in 10..14 } ?: (h + 12).takeIf { h in 1..2 }
                "chieu", "toi" -> if (h in 1..11) h + 12 else h.takeIf { it in 12..24 }
                else -> h.takeIf { it in 12..24 }
            } ?: return null
            return adjusted * 60 + (half.toIntOrNull() ?: 0)
        }
        val end = minutes(g[4], g[5], endPart) ?: return null
        val start = minutes(g[1], g[2], startPart)
            ?: if (startPart == null && endPart == null) {
                val h = g[1].toInt()
                val m = g[2].toIntOrNull() ?: 0
                val rawStart = h * 60 + m
                // Nếu giờ kết thúc đã rõ định dạng 24h (vd 15h) và chênh 1–4 tiếng (vd 11h đến 15h), hiểu theo 24h.
                if (end >= 12 * 60 && end - rawStart in 60..240) rawStart else null
            } else null
        if (start == null || end - start !in 60..240 || end > 24 * 60) return null
        fun hhmm(value: Int) = String.format(Locale.ROOT, "%02d%02d", value / 60, value % 60)
        return hhmm(start) to hhmm(end)
    }
}

/** "Giá sân PAM bao nhiêu một giờ": trả bảng giá của cơ sở, không bắt nhập ngày giờ. */
object AssistantPriceQuestion {
    private val asks = Regex("""\bbang gia\b|\bgia\b.*\b(?:bao nhieu|the nao|sao|nhieu)\b|\bbao nhieu (?:tien )?(?:mot |1 |moi )?(?:gio|tieng)\b|\bmo cua\b.*\b(?:may gio|luc nao|khi nao)\b|\bmấy giờ (?:mở|đóng) cửa\b|\bmay gio (?:mo|dong) cua\b""")
    private val tersePrice = Regex("""^(?:bang )?gia (?:san |co so |clb )?([a-z0-9 ]+)$""")
    private val terseExcluded = Regex("""\b(?:duoi|toi da|tren|tu|re|mem|thap|cao|tot|tiet kiem|nao|san nao|co dinh|huy|hoan|coc)\b""")
    private val scoped = Regex("""\b\d+ ?(?:k|h)\b|\b(?:hom nay|ngay mai|mai|toi nay|duoi|toi da|tren)\b|\d{1,2}h.*(?:den|-).*\d{1,2}h|\b(?:huy|hoan|coc)\b""")
    private val filler = Regex("""\b(?:cho (?:minh|toi|hoi)|minh|toi|hoi|bang gia|gia(?: thue| san| ca)?|bao nhieu|nhieu|the nao|tien|mot gio|1 gio|moi gio|mot tieng|1 tieng|moi tieng|tieng|gio|san|co so|cau long|o|tai|cua|la|thi|sao|vay|mo cua|may gio|tu may gio|luc nao|khi nao|dong cua|va|den|thue|nay|do|xem|cuoi tuan|ngay thuong|trong tuan|chu nhat|cn|thu (?:hai|ba|tu|nam|sau|bay|[2-7])|t[2-7]|sang|trua|chieu|toi)\b""")

    fun matches(text: String): Boolean {
        val n = AssistantSearchHints.normalize(text)
        val clean = n.replace(Regex("""\b1 (?:gio|tieng)\b"""), "moi gio")
        if (scoped.containsMatchIn(clean)) return false
        if (asks.containsMatchIn(n)) return true
        val m = tersePrice.matchEntire(n) ?: return false
        val tail = m.groupValues[1].trim()
        return tail.length >= 2 && !terseExcluded.containsMatchIn(tail) && venueName(text).length >= 2
    }

    fun dayFilter(text: String): String? {
        val n = AssistantSearchHints.normalize(text)
        return when {
            Regex("""\b(?:thu 7|thu bay|t7)\b""").containsMatchIn(n) -> "SAT"
            Regex("""\b(?:chu nhat|cn)\b""").containsMatchIn(n) -> "SUN"
            Regex("""\bcuoi tuan\b""").containsMatchIn(n) -> "WEEKEND"
            Regex("""\b(?:ngay thuong|trong tuan)\b""").containsMatchIn(n) -> "WEEKDAY"
            else -> null
        }
    }

    /** Tên cơ sở trong câu; chuỗi rỗng khi câu nói về sân vừa nhắc. */
    fun venueName(text: String): String = filler.replace(AssistantSearchHints.normalize(text), " ").replace(Regex(" +"), " ").trim()
}
