package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.schedule.BookingWindow
import com.example.booking_app.feature.booking_management.domain.*
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

internal data class AssistantReport(
    val rows: List<BookingRangeRow>, val complete: Boolean, val checkedAt: Long,
    val range: BookingRange, val source: String = "Lịch đặt 060"
)

internal object MyBookingsAssistantUseCase {
    fun range(period: String?, now: Long): BookingRange {
        val zone = BookingWindow.ZONE
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        fun start(day: LocalDate) = day.atStartOfDay(zone).toInstant().toEpochMilli()
        fun days(first: LocalDate, count: Long) = BookingRange(start(first), start(first.plusDays(count)))
        return when (period?.removeSuffix("_MORNING")?.removeSuffix("_AFTERNOON")?.removeSuffix("_EVENING")) {
            "TODAY" -> days(today, 1)
            "YESTERDAY" -> days(today.minusDays(1), 1)
            "TOMORROW" -> days(today.plusDays(1), 1)
            "THIS_WEEK" -> days(monday, 7)
            "LAST_WEEK" -> days(monday.minusWeeks(1), 7)
            "NEXT_WEEK" -> days(monday.plusDays(7), 7)
            "THIS_WEEKEND" -> days(monday.plusDays(5), 2)
            "THIS_MONTH" -> BookingRange(start(today.withDayOfMonth(1)), start(today.withDayOfMonth(1).plusMonths(1)))
            "LAST_MONTH" -> BookingRange(start(today.withDayOfMonth(1).minusMonths(1)), start(today.withDayOfMonth(1)))
            "UPCOMING" -> BookingRange(now, now + 366L * 86400000)
            "RECENT", "CONFIRMED", "PENDING", "CANCELLED", "COMPLETED", "REJECTED" -> days(today.minusDays(335), 366)
            null, "LAST_30_DAYS" -> BookingRange(now - 30L * 86400000, now)
            else -> {
                val parts = requireNotNull(period).split('/')
                require(parts.size <= 2)
                BookingRange(start(LocalDate.parse(parts.first())), start(LocalDate.parse(parts.last()).plusDays(1)))
            }
        }
    }

    fun period(text: String): String? {
        val n = AssistantSearchHints.normalize(text)
        val report = Regex("""\b(bao cao|thong ke|chi tieu|tong tien|da chi|da tra|da ton|ton bao nhieu tien|da dat san nao|bao nhieu buoi|bao nhieu don|lich dat|lich hom qua|lich thang truoc|lich tuan truoc|lich cua toi|lich cua minh|don cua toi|don cua minh|tien san da dat|don da huy|don huy|don da hoan thanh|bi tu choi|tu choi)\b""")
        if (n in setOf("tuan nay toi co lich gi", "tuan nay minh co lich gi", "lich cua toi tuan nay")) return "THIS_WEEK"
        if (!report.containsMatchIn(n)) return null
        if (" tu " in n && (" den " in n || " toi " in n.substringAfter(" tu "))) {
            val match = Regex("""tu (\d{1,2}) (\d{1,2}) (\d{4}) (?:den|toi) (\d{1,2}) (\d{1,2}) (\d{4})""").find(n)
                ?: return "INVALID"
            val g = match.groupValues
            fun date(i: Int) = "${g[i+2]}-${g[i+1].padStart(2,'0')}-${g[i].padStart(2,'0')}"
            return date(1) + "/" + date(4)
        }
        return when {
            "don da huy" in n && "don da hoan thanh" in n -> "RECENT"
            "bi tu choi" in n || ("don" in n && "tu choi" in n) -> "REJECTED"
            "hom qua" in n -> "YESTERDAY"
            "tuan truoc" in n -> "LAST_WEEK"
            "thang truoc" in n -> "LAST_MONTH"
            "tuan nay" in n -> "THIS_WEEK"
            "thang nay" in n -> "THIS_MONTH"
            "hom nay" in n -> "TODAY"
            "tuan sau" in n -> "NEXT_WEEK"
            "30 ngay" in n || "bao cao" in n || "thong ke" in n || "da chi" in n || "da ton" in n ||
                "ton bao nhieu tien" in n || "da dat san nao" in n || "bao nhieu don" in n ||
                "tong tien dat san" in n || "tong tien cac don" in n ||
                "bao nhieu buoi" in n || "tong tien da" in n -> "LAST_30_DAYS"
            else -> null
        }
    }
}
