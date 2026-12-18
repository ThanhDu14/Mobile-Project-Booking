package com.example.booking_app.feature.assistant.domain

/** Recognise whole turns only. Never use a partial match to discard a time, place or budget. */
object AssistantFollowUp {
    private val change = Regex("""(?:doi sang|chuyen sang|doi qua|chuyen qua) (?:quan |huyen )?([a-z0-9 ]+)""")
    private val namedPrice = Regex("""(.+) ((?:duoi|tren|tu|toi da) \d+.*)""")
    private val amount = Regex("""(?:gia )?(?:duoi|tren|tu|toi da|khong qua|khong vuot qua) \d+.*""")
    private val day = Regex("""(hom nay|hnay|bua nay|toi nay|sang nay|chieu nay|ngay mai|mai|tuan nay) (?:(?:toi|minh|tui) )?(?:co keo nao (?:khong|hong)|co lich(?: danh cau| dat san)?(?: khong)?|da dat san nao(?: roi)?|dat san nao|co don nao)""")

    fun bookingPeriod(text: String): String? {
        val n = AssistantSearchHints.normalize(text)
        return when (n) {
            "lich sap toi", "lich sap toi cua minh", "lich sap toi cua toi", "xem lich sap toi",
            "sap toi toi co lich nao khong", "lich dat sap toi", "toi co lich nao sap toi khong", "don sap toi",
            "lich gan nhat cua toi", "lich gan nhat cua toi la gi", "lich dat gan nhat" -> "UPCOMING"
            "xem lai don dat san gan nhat", "don dat san gan nhat", "don gan nhat cua toi" -> "RECENT"
            "hnay minh co lich ko", "lich hom nay", "lich dat hom nay", "lich cua toi hom nay" -> "TODAY"
            "lich ngay mai", "lich dat ngay mai" -> "TOMORROW"
            "check lich dat san tuan nay cua minh", "lich cua toi tuan nay", "lich tuan nay", "lich dat tuan nay", "xem lich tuan nay" -> "THIS_WEEK"
            else -> when (day.matchEntire(n)?.groupValues?.get(1)) {
                "hom nay", "hnay", "bua nay", "toi nay", "sang nay", "chieu nay" -> "TODAY"
                "mai", "ngay mai" -> "TOMORROW"
                "tuan nay" -> "THIS_WEEK"
                else -> null
            }
        }
    }

    // Recover closed VND bounds only from the original utterance, never from the model's rounded price.
    private val explicitPrice = Regex("""\b(duoi|toi da|tren|tu) \d+ *(?:nghin|ngan|dong|k|d)? *(?:moi |mot )?(?:gio|h)\b""")
    fun verifiedMerge(base: AssistantPatch, update: AssistantPatch, text: String, lastHourly: Long?): AssistantPatch? {
        val n = AssistantSearchHints.normalize(text)
        val changedArea = update.districtId != null && update.districtId != base.districtId
        val changedVenue = update.venueQuery != null && update.venueQuery != base.venueQuery
        val compatible = when {
            changedArea -> base.copy(venueQuery = null, courtLabel = null)
            changedVenue -> base.copy(courtLabel = null)
            else -> base
        }
        val negated = Regex("""\b(?:khong(?: can| muon| phai| uu tien)?|dung (?:chon|tim|lay)|bo qua) (?:san |noi |cho )?(?:gia )?re hon\b""").containsMatchIn(n)
        val merged = compatible.merge(if (negated && update.sort == "PRICE_ASC") update.copy(sort = null) else update)
        if (!negated && Regex("""\bre hon\b""").containsMatchIn(n)) {
            if (lastHourly == null || lastHourly <= 0 || base.priceUnit == AssistantPriceUnit.TOTAL) return null
            val max = minOf(lastHourly - 1, base.priceMax ?: Long.MAX_VALUE)
            if ((base.priceMin ?: 0) > max) return null
            return merged.copy(priceUnit = AssistantPriceUnit.HOUR, priceMax = max, priceMin = base.priceMin, sort = "PRICE_ASC")
        }
        val matches = explicitPrice.findAll(n).filterNot {
            // "từ 18h đến 20h" is a time window, not a lower price bound.
            it.value.matches(Regex("""tu \d{1,2} *(?:gio|h)"""))
        }.toList()
        if (matches.isNotEmpty()) {
            if (matches.size != 1 || Regex("""\d[.,]\d|[-−+]\s*\d""").containsMatchIn(text) || Regex("""\b(?:ca buoi|tong)\b""").containsMatchIn(n)) return null
            val price = AssistantLocalSearch.parse(matches.single().value) ?: return null
            if (price.askUnit || price.emptyRange) return null
            return merged.copy(priceMin = price.min, priceMax = price.max, priceUnit = AssistantPriceUnit.HOUR)
        }
        if (Regex("""\b(?:duoi|tren|toi da|ngan sach) \d+|\b\d+ *(?:k|ngan|nghin|dong|trieu)\b""").containsMatchIn(n)) return null
        // A district-only edit must not round the existing price or introduce an invented one.
        return merged.copy(priceMin = base.priceMin, priceMax = base.priceMax, priceUnit = base.priceUnit)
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
            when (n) {
                "khong can re hon uu tien danh gia tot", "uu tien danh gia tot", "uu tien danh gia cao" ->
                    return Filter(previous.copy(sort = "RATING"), needsUnit = context.pendingField == "priceUnit")
                "giu nguyen gio nhung doi sang ngay mai", "giu nguyen gio doi sang ngay mai",
                "giu nguyen gio doi sang mai", "giu nguyen gio ngay mai" -> {
                    if (previous.startTime == null || previous.endTime == null) return null
                    val tomorrow = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1)
                    return Filter(previous.copy(date = tomorrow.toString()), needsUnit = context.pendingField == "priceUnit")
                }
                "bo loc gia", "bo gioi han gia", "khong gioi han gia" ->
                    return Filter(previous.copy(priceMin = null, priceMax = null, priceUnit = null))
                "bo loc quan", "tat ca cac quan" ->
                    return Filter(previous.copy(districtId = null, courtLabel = null, venueQuery = null))
                "gia re nhat", "uu tien gia re", "sap xep theo gia", "gia mem", "tiet kiem nhat",
                "re nhat", "it ton tien", "it ton tien nhat", "uu tien san phu hop tui tien" ->
                    return Filter(previous.copy(sort = "PRICE_ASC"), needsUnit = context.pendingField == "priceUnit")
            }
            change.matchEntire(n)?.let {
                val name = it.groupValues[1].replace(Regex("""^q\s*(?=\d)"""), "")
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
