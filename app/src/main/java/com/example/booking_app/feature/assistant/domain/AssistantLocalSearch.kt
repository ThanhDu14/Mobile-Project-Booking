package com.example.booking_app.feature.assistant.domain

/** Only fully understood queries can skip the model. A trailing condition must never be dropped. */
data class AssistantLocalSearch(
    val district: String?,
    val min: Long? = null,
    val max: Long? = null,
    val emptyRange: Boolean = false,
    val askUnit: Boolean = false,
    val total: Boolean = false,
) {
    companion object {
        private val query = Regex(
            """(?:tim|kiem|goi y|de xuat|co)?\s*(?:giup (?:minh|toi) )?(?:1 |mot )?san(?: cau long)?(?: nao)?""" +
                """(?: (?:o |tai )?(?:quan|q)\s*([1-9]|1[0-2]))?""" +
                """(?: (duoi|toi da|tren|tu) (\d+)\s*(k|nghin|ngan|d|dong)?(?: (?:mot |moi )?(gio|h))?)?(?: khong)?"""
        )

        private val range = Regex(
            """(?:(?:(?:tim|kiem|co|goi y) )?san(?: cau long)?(?: (?:o |tai )?(?:quan|q)\s*([1-9]|1[0-2]))? )?""" +
                """tu (\d+) *(k|nghin|ngan|dong|d) (?:den|toi) (\d+) *(k|nghin|ngan|dong|d)(?: (?:mot |moi )?(gio|h))?""" +
                """(?: (?:o |tai )?(?:quan|q)\s*([1-9]|1[0-2]))?"""
        )

        private fun amount(digits: String, scale: String): Long? {
            val factor = if (scale in setOf("k", "nghin", "ngan")) 1000L else 1L
            return digits.toLongOrNull()?.takeIf { it <= 1_000_000_000L / factor }?.times(factor)
        }

        private val thousandGroup = Regex("""(?<![\d.,])(\d{1,3}(?:[.,]\d{3})+)(?![\d.,])""")
        private val slashHourlyUnit = Regex("""(?<=\d)\s*(d|dong|k|nghin|ngan)\s*/\s*(gio|h)\b""", RegexOption.IGNORE_CASE)

        /** Chuẩn hóa dấu phân cách hàng nghìn Việt Nam (100.000 -> 100000, 1,200,000 -> 1200000) mà vẫn giữ nguyên số thập phân như 100.5 hay 4.5. */
        internal fun normalizeThousandSeparators(text: String): String = text
            .let { thousandGroup.replace(it) { m -> m.groupValues[1].replace(".", "").replace(",", "") } }
            .let { slashHourlyUnit.replace(it) { m -> " ${m.groupValues[1]} moi ${m.groupValues[2]}" } }

        internal fun normalizeBudget(text: String): String = AssistantSearchHints.normalize(normalizeThousandSeparators(text))
            .replace(Regex("""\b(?:khong|ko) (?:qua|vuot qua|hon)\b"""), "toi da")
            .replace(Regex("""\btieng\b(?! viet)"""), "gio")
            // Chuẩn hóa các cách nói đơn vị theo giờ tự nhiên: "trên giờ", "1 giờ", "theo giờ", "cho mỗi giờ"
            .replace(Regex("""\b(?:tren|theo|cho moi|cho mot|cho 1|1) gio\b"""), "moi gio")
            .replace(Regex("""\b(\d+ *(?:k|nghin|ngan|dong|d)(?: (?:mot |moi )?(?:gio|h))?) (?:do lai|tro xuong)\b"""), "toi da $1")
            .replace(Regex("""\b(?:gia re|tam|khoang|co|ngan sach) (\d+ *(?:k|nghin|ngan|dong|d))\b"""), "toi da $1")
            .replace(Regex("""^(?:vay )?(\d+ *(?:k|nghin|ngan|dong|d) (?:mot |moi )?(?:gio|h))$"""), "toi da $1")
            .replace(Regex("""\bgia (?=tu |duoi |tren |toi da )"""), "")

        private val courtTypo = Regex("""\bsaan(?= (?:o |tai )?(?:quan|q) *\d)""")

        fun parse(text: String): AssistantLocalSearch? {
            val sanitized = normalizeThousandSeparators(text)
            // Avoid silently turning 100.500? (already normalized if valid thousand group) or 100.5 into two unrelated numbers.
            if (Regex("""\d[.,]\d|[-−+]\s*\d""").containsMatchIn(sanitized)) return null
            val budget = AssistantSearchHints.withoutIntroduction(normalizeBudget(sanitized)).replace(courtTypo, "san")
            val normalized = budget.replace(Regex(""" (?:cho )?ca buoi$"""), "")
                .replace(Regex("""\btong (?:tien )?(?=duoi |toi da |tu |tren )"""), "")
            val total = budget != normalized
            if (total && (!Regex("""\d *(?:k|ngan|nghin|d|dong)\b""").containsMatchIn(normalized) ||
                    Regex("""\b(?:gio|h)\b""").containsMatchIn(normalized))) return null
            range.matchEntire(normalized)?.let {
                val g = it.groupValues
                val area = g[1].ifEmpty { g[7] }.ifEmpty { null }
                val min = amount(g[2], g[3])
                val max = amount(g[4], g[5])
                val unit = g[6]
                if (min == null || max == null || min > max) return AssistantLocalSearch(area, emptyRange = true)
                return AssistantLocalSearch(area, min, max, askUnit = !total && unit.isEmpty(), total = total)
            }
            val match = query.matchEntire(normalized)
                ?: query.matchEntire("san $normalized")?.takeIf { it.groupValues[2].isNotEmpty() && it.groupValues[1].isEmpty() }
                ?: return null
            val (district, op, digits, scale, unit) = match.destructured
            val area = district.ifEmpty { null }
            if (digits.isEmpty()) return area?.let { AssistantLocalSearch(it) }
            if (op == "tu" && scale.isEmpty() && digits.length <= 2 && unit.isNotEmpty()) return null
            val price = amount(digits, scale) ?: return AssistantLocalSearch(area, emptyRange = true)
            if (price == 0L && op == "duoi" || price == 1_000_000_000L && op == "tren") {
                return AssistantLocalSearch(area, emptyRange = true)
            }
            val lower = op == "tren" || op == "tu"
            return AssistantLocalSearch(
                district = area,
                min = if (lower) price + if (op == "tren") 1 else 0 else null,
                max = if (!lower) price - if (op == "duoi") 1 else 0 else null,
                askUnit = !total && unit.isEmpty(), total = total,
            )
        }
    }
}
