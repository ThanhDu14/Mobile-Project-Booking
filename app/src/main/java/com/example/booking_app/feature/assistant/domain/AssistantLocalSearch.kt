package com.example.booking_app.feature.assistant.domain

/** Only fully understood queries can skip the model. A trailing condition must never be dropped. */
data class AssistantLocalSearch(
    val district: String?,
    val min: Long? = null,
    val max: Long? = null,
    val askUnit: Boolean = false,
) {
    companion object {
        private val query = Regex(
            """(?:tim|kiem|goi y|de xuat|co)?\s*(?:giup (?:minh|toi) )?(?:1 |mot )?san(?: cau long)?(?: nao)?""" +
                """(?: (?:o |tai )?(?:quan|q)\s*([1-9]|1[0-2]))?""" +
                """(?: (duoi|toi da|tren|tu) (\d{1,10})\s*(k|nghin|ngan|d|dong)?(?: (?:mot |moi )?(gio|h))?)?(?: khong)?"""
        )

        fun parse(text: String): AssistantLocalSearch? {
            // Avoid silently turning 100.500 or 100,5 into two unrelated numbers.
            if (Regex("""\d[.,]\d|[-−+]\s*\d""").containsMatchIn(text)) return null
            val normalized = AssistantSearchHints.normalize(text)
            val match = query.matchEntire(normalized)
                ?: query.matchEntire("san $normalized")?.takeIf { it.groupValues[2].isNotEmpty() && it.groupValues[1].isEmpty() }
                ?: return null
            val (district, op, digits, scale, unit) = match.destructured
            val area = district.ifEmpty { null }
            if (digits.isEmpty()) return area?.let { AssistantLocalSearch(it) }
            val price = digits.toLong() * if (scale in setOf("k", "nghin", "ngan")) 1000L else 1L
            if (price !in 0L..1_000_000_000L || (price == 0L && op == "duoi")) return null
            val lower = op == "tren" || op == "tu"
            return AssistantLocalSearch(
                district = area,
                min = if (lower) price + if (op == "tren") 1 else 0 else null,
                max = if (!lower) price - if (op == "duoi") 1 else 0 else null,
                askUnit = unit.isEmpty(),
            )
        }
    }
}
