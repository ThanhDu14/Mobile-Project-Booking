package com.example.booking_app.feature.assistant.domain

/** Recognise whole turns only. Never use a partial match to discard a time, place or budget. */
object AssistantFollowUp {
    private val change = Regex("""(?:doi sang|chuyen sang|doi qua|chuyen qua) (?:quan |huyen )?([a-z0-9 ]+)""")
    private val namedPrice = Regex("""(.+) ((?:duoi|tren|tu|toi da) \d+.*)""")
    private val amount = Regex("""(?:duoi|tren|tu|toi da) \d+.*""")
    private val day = Regex("""(hom nay|ngay mai|mai|tuan nay) (?:(?:toi|minh) )?(?:co lich(?: danh cau| dat san)?(?: khong)?|da dat san nao(?: roi)?|dat san nao|co don nao)""")

    fun bookingPeriod(text: String): String? {
        val n = AssistantSearchHints.normalize(text)
        return when (n) {
            "lich sap toi", "lich sap toi cua minh", "lich sap toi cua toi", "xem lich sap toi",
            "lich dat sap toi", "toi co lich nao sap toi khong", "don sap toi" -> "UPCOMING"
            "lich hom nay", "lich dat hom nay", "lich cua toi hom nay" -> "TODAY"
            "lich ngay mai", "lich dat ngay mai" -> "TOMORROW"
            "lich tuan nay", "lich dat tuan nay", "xem lich tuan nay" -> "THIS_WEEK"
            else -> when (day.matchEntire(n)?.groupValues?.get(1)) {
                "hom nay" -> "TODAY"
                "mai", "ngay mai" -> "TOMORROW"
                "tuan nay" -> "THIS_WEEK"
                else -> null
            }
        }
    }

    data class Filter(val patch: AssistantPatch, val needsUnit: Boolean = false, val invalidPrice: Boolean = false)

    suspend fun filters(text: String, context: AssistantContext, previous: AssistantPatch, reader: AssistantReader): Filter? {
        val n = AssistantSearchHints.normalize(text)
        val searching = context.intent in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING)
        if (searching && context.pendingField == "priceUnit" && (previous.priceMin != null || previous.priceMax != null)) {
            val unit = when (n) {
                "theo gio", "moi gio", "mot gio", "gia theo gio", "gio", "1 gio" -> AssistantPriceUnit.HOUR
                "tong", "ca buoi", "tong ca buoi", "theo buoi" -> AssistantPriceUnit.TOTAL
                else -> null
            }
            if (unit != null) return Filter(previous.copy(priceUnit = unit))
        }
        if (searching) {
            change.matchEntire(n)?.let {
                val name = it.groupValues[1]
                val id = if (name.all(Char::isDigit)) reader.activeDistrictId(name) else reader.namedDistrictId(name)
                if (id == null) return null
                return Filter(previous.copy(districtId = id, venueQuery = null, courtLabel = null),
                    needsUnit = context.pendingField == "priceUnit")
            }
        }
        val parsed = AssistantLocalSearch.parse(text)
        val district: String?
        val price: AssistantLocalSearch
        if (parsed == null) {
            if (Regex("""\d[.,]\d|[-−+]\s*\d""").containsMatchIn(text)) return null
            val (place, budget) = namedPrice.matchEntire(n)?.destructured ?: return null
            val name = AssistantSearchHints.districtCandidate(place) ?: return null
            price = AssistantLocalSearch.parse(budget) ?: return null
            district = reader.namedDistrictId(name) ?: return null
        } else {
            price = parsed
            district = parsed.district?.let { reader.activeDistrictId(it) ?: return null }
        }
        if (price.emptyRange) return Filter(AssistantPatch(), invalidPrice = true)
        val base = if (searching && amount.matches(n)) previous else AssistantPatch()
        val criteria = base.copy(districtId = district ?: base.districtId, priceMin = price.min, priceMax = price.max,
            priceUnit = when {
                price.askUnit -> AssistantPriceUnit.UNKNOWN
                price.min != null || price.max != null -> AssistantPriceUnit.HOUR
                else -> null
            }, sort = base.sort ?: "RATING")
        return Filter(criteria, needsUnit = price.askUnit)
    }
}
