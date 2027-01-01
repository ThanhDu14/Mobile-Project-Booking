package com.example.booking_app.feature.assistant.domain

/** Recognise whole turns only. Never use a partial match to discard a time, place or budget. */
object AssistantFollowUp {
    private val change = Regex("""(?:doi sang|chuyen sang|doi qua|chuyen qua) (?:quan |huyen )?([a-z0-9 ]+)""")
    private val keepPlace = Regex("""giu (?:nguyen )?(?:location|khu vuc|quan|dia diem) ((?:duoi|tren|tu|toi da) \d+.*)""")
    private val namedPrice = Regex("""(.+) ((?:duoi|tren|tu|toi da) \d+.*)""")
    private const val day = "(hom qua|hom nay|hnay|bua nay|(?:sang|chieu|toi) (?:nay|mai)|ngay mai|mai|tuan truoc|thang truoc|tuan nay|tuan sau|cuoi tuan nay)"
    private const val owner = "(?:(?:toi|minh|tui) )?"
    private const val schedule = "(?:co dat san nao(?: chua)?|co keo nao|co lich(?: nao| danh cau| dat san)?|da dat san nao(?: roi)?|dat san nao|co don nao)"
    private val dayFirst = Regex("$day $owner$schedule(?: khong| hong| ko)?")
    private val dayLast = Regex("(?:$owner$schedule|(?:cho (?:toi|minh) )?xem cac don|(?:xem )?lich(?: dat san| dat| cua toi| cua minh)?) $day(?: cua (?:toi|minh|tui))?(?: khong| hong| ko)?")

    private val calendarDate = Regex("""(?:xem )?lich(?: dat san| dat| cua toi| cua minh)? ngay (\d{1,2}) (\d{1,2}) (\d{4})""")
    fun asksCalendarDate(text: String) = calendarDate.matches(AssistantSearchHints.normalize(text))

    private val upcoming = Regex(
        """(?:don(?: dat san)?|lich(?: dat san)?) nao(?: cua (?:toi|minh|tui))? sap (?:den|toi) gio(?: nhat)?"""
    )

    fun bookingPeriod(text: String): String? {
        val n = AssistantSearchHints.normalize(text)
        if (upcoming.matches(AssistantSearchHints.withoutIntroduction(n))) return "UPCOMING"
        val date = calendarDate.matchEntire(n)
        if (date != null) {
            val (dd, mm, yyyy) = date.destructured
            return runCatching { java.time.LocalDate.of(yyyy.toInt(), mm.toInt(), dd.toInt()).toString() }.getOrNull()
        }
        return when (n) {
            "lich sap toi", "lich sap toi cua minh", "lich sap toi cua toi", "xem lich sap toi",
            "sap toi toi co lich nao khong", "lich dat sap toi", "toi co lich nao sap toi khong", "don sap toi",
            "lich gan nhat cua toi", "lich gan nhat cua toi la gi", "lich dat gan nhat" -> "UPCOMING"
            "xem lai don dat san gan nhat", "don dat san gan nhat", "don gan nhat cua toi" -> "RECENT"
            "don da huy", "xem don da huy", "don da huy cua toi", "cac don da huy",
            "don huy", "cac don huy", "da huy" -> "CANCELLED"
            "don bi tu choi", "xem don bi tu choi", "xem cac don bi tu choi", "cac don bi tu choi", "toi co don nao bi tu choi khong",
            "don tu choi", "cac don tu choi", "don da tu choi", "bi tu choi" -> "REJECTED"
            "don cho xac nhan", "don dang cho xac nhan", "xem don cho xac nhan",
            "don cho duyet", "cho duyet", "cho xac nhan" -> "PENDING"
            "don da xac nhan", "xem don da xac nhan",
            "don xac nhan", "da xac nhan" -> "CONFIRMED"
            "don da hoan thanh", "xem don da hoan thanh",
            "don hoan thanh", "don da choi", "da hoan thanh" -> "COMPLETED"
            "lich hom qua", "don hom qua", "lich dat hom qua" -> "YESTERDAY"
            "lich tuan truoc", "don tuan truoc", "chi tieu tuan truoc" -> "LAST_WEEK"
            "lich thang truoc", "don thang truoc", "chi tieu thang truoc", "thong ke thang truoc" -> "LAST_MONTH"
            "lich thang nay", "don thang nay", "chi tieu thang nay", "thong ke thang nay" -> "THIS_MONTH"
            "lich hom nay", "don hom nay" -> "TODAY"
            "lich ngay mai", "don ngay mai", "lich mai", "don mai" -> "TOMORROW"
            "lich cuoi tuan", "don cuoi tuan" -> "THIS_WEEKEND"
            "lich tuan nay", "don tuan nay" -> "THIS_WEEK"
            "lich tuan sau", "don tuan sau" -> "NEXT_WEEK"
            "check lich dat san tuan nay cua minh" -> "THIS_WEEK"
            else -> when ((dayFirst.matchEntire(n) ?: dayLast.matchEntire(n))?.groupValues?.get(1)) {
                "hom qua" -> "YESTERDAY"
                "tuan truoc" -> "LAST_WEEK"
                "thang truoc" -> "LAST_MONTH"
                "hom nay", "hnay", "bua nay" -> "TODAY"
                "sang nay" -> "TODAY_MORNING"
                "chieu nay" -> "TODAY_AFTERNOON"
                "toi nay" -> "TODAY_EVENING"
                "sang mai" -> "TOMORROW_MORNING"
                "chieu mai" -> "TOMORROW_AFTERNOON"
                "toi mai" -> "TOMORROW_EVENING"
                "mai", "ngay mai" -> "TOMORROW"
                "tuan nay" -> "THIS_WEEK"
                "tuan sau" -> "NEXT_WEEK"
                "cuoi tuan nay" -> "THIS_WEEKEND"
                else -> null
            }
        }
    }

    // Recover closed VND bounds only from the original utterance, never from the model's rounded price.
    private val explicitPrice = Regex("""\b(duoi|toi da|tren|tu) \d+ *(?:nghin|ngan|dong|k|d)? *(?:moi |mot )?(?:gio|h)\b""")
    private val totalPrice = Regex("""\b(?:tong (?:tien )?(?:duoi|toi da|tren|tu) \d+ *(?:k|ngan|nghin|dong|d)|(?:duoi|toi da|tren|tu) \d+ *(?:k|ngan|nghin|dong|d) (?:cho )?ca buoi)\b""")
    private val unqualifiedPrice = Regex("""\b(?:duoi|toi da|tren|tu) \d+ *(?:nghin|ngan|dong|k|d)\b""")
    private val moneyAmount = Regex("""\d *(?:k|ngan|nghin|dong|d|trieu)\b""")
    // Only exempt a separator between two explicit clock readings. A signed amount is still invalid.
    private val clockRange = Regex("""(?i)\b\d{1,2}(?:h(?:00|30)?|:[03]0)\s*-\s*\d{1,2}(?:h(?:00|30)?|:[03]0)\b""")
    private val invalidNumber = Regex("""\d[.,]\d|[-−+]\s*\d""")

    fun verifiedMerge(base: AssistantPatch, update: AssistantPatch, text: String, lastHourly: Long?): AssistantPatch? {
        val sanitizedText = AssistantLocalSearch.normalizeThousandSeparators(text)
        val n = AssistantLocalSearch.normalizeBudget(sanitizedText)
        val changedArea = update.districtId != null && update.districtId != base.districtId
        val changedVenue = update.venueQuery != null && update.venueQuery != base.venueQuery
        val asksOther = AssistantSearchHints.isOtherSuggestion(text)
        val compatible = when {
            asksOther -> base.copy(venueQuery = null, courtLabel = null)
            changedArea -> base.copy(venueQuery = null, courtLabel = null)
            changedVenue -> base.copy(districtId = null, courtLabel = null)
            else -> base
        }
        val negated = Regex("""\b(?:khong(?: can| muon| phai| uu tien)?|dung (?:chon|tim|lay)|bo qua) (?:san |noi |cho )?(?:gia )?re hon\b""").containsMatchIn(n)
        val merged = compatible.merge(when {
            AssistantSearchHints.prefersRating(text) -> update.copy(sort = "RATING")
            negated && update.sort == "PRICE_ASC" -> update.copy(sort = null)
            else -> update
        }).let { criteria ->
            if (criteria.sort == "RATING" && AssistantSearchHints.rejectsRating(text)) criteria.copy(sort = null)
            else criteria
        }
        val cheaper = !negated && Regex("""\bre hon\b""").containsMatchIn(n)
        val matches = explicitPrice.findAll(n).filterNot {
            // "từ 18h đến 20h" is a time window, not a lower price bound.
            it.value.matches(Regex("""tu \d{1,2} *(?:gio|h)"""))
        }.toList()
        val total = totalPrice.find(n)
        val unspecified = unqualifiedPrice.find(n)
        val invalid = invalidNumber.containsMatchIn(clockRange.replace(sanitizedText, " "))
        val moneyCount = moneyAmount.findAll(n).count()
        val verified = if (total != null) {
            if (cheaper || matches.isNotEmpty() || invalid ||
                moneyCount != 1 ||
                Regex("""\b(?:gio|h)\b""").containsMatchIn(n.substring(total.range.last + 1).trim().substringBefore(" "))) return null
            val price = AssistantLocalSearch.parse(total.value) ?: return null
            if (!price.total || price.emptyRange) return null
            merged.copy(priceMin = price.min, priceMax = price.max, priceUnit = AssistantPriceUnit.TOTAL)
        } else if (matches.isNotEmpty()) {
            if (matches.size != 1 || invalid || moneyCount > 1 || Regex("""\b(?:ca buoi|tong)\b""").containsMatchIn(n)) return null
            val price = AssistantLocalSearch.parse(matches.single().value) ?: return null
            if (price.askUnit || price.emptyRange) return null
            merged.copy(priceMin = price.min, priceMax = price.max, priceUnit = AssistantPriceUnit.HOUR)
        } else if (unspecified != null) {
            if (invalid || cheaper || moneyCount != 1 || Regex("""\b(?:ca buoi|tong|moi gio)\b""").containsMatchIn(n)) return null
            val price = AssistantLocalSearch.parse(unspecified.value) ?: return null
            if (!price.askUnit || price.emptyRange) return null
            // Keep verified bounds while asking for units. No query may use UNKNOWN.
            merged.copy(priceMin = price.min, priceMax = price.max, priceUnit = AssistantPriceUnit.UNKNOWN)
        } else {
            if (Regex("""\b(?:duoi|tren|toi da|ngan sach) \d+|\b\d+ *(?:k|ngan|nghin|dong|trieu)\b""").containsMatchIn(n)) return null
            // An area-only edit must not round or introduce a price.
            merged.copy(priceMin = base.priceMin, priceMax = base.priceMax, priceUnit = base.priceUnit)
        }
        if (!cheaper) return verified
        if (lastHourly == null || lastHourly <= 0 || base.priceUnit in setOf(AssistantPriceUnit.TOTAL, AssistantPriceUnit.UNKNOWN)) return null
        val max = minOf(lastHourly - 1, base.priceMax ?: Long.MAX_VALUE, verified.priceMax ?: Long.MAX_VALUE)
        val min = listOfNotNull(base.priceMin, verified.priceMin).maxOrNull()
        if ((min ?: 0) > max) return null
        return verified.copy(priceUnit = AssistantPriceUnit.HOUR, priceMax = max, priceMin = min, sort = "PRICE_ASC")
    }

    data class Filter(val patch: AssistantPatch, val needsUnit: Boolean = false, val invalidPrice: Boolean = false)

    suspend fun filters(text: String, context: AssistantContext, previous: AssistantPatch, reader: AssistantReader): Filter? {
        val n = AssistantSearchHints.normalize(text)
        val searching = context.intent in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING)
        if (searching && context.pendingField == "priceUnit" && (previous.priceMin != null || previous.priceMax != null)) {
            val mentionsHour = Regex("""\b(?:theo gio|moi gio|mot gio|1 gio|tren gio|gia theo gio|gia gio|tinh theo gio|tinh gio|moi tieng|mot tieng|1 tieng|theo tieng|tren tieng)\b""").containsMatchIn(n) || n == "gio"
            val mentionsTotal = Regex("""\b(?:ca buoi|tong ca buoi|tong cong|theo buoi|cho ca buoi|tron buoi|tinh ca buoi)\b""").containsMatchIn(n) || n == "tong"
            val unit = when {
                mentionsHour && !mentionsTotal -> AssistantPriceUnit.HOUR
                mentionsTotal && !mentionsHour -> AssistantPriceUnit.TOTAL
                else -> null
            }
            if (unit != null) return Filter(previous.copy(priceUnit = unit))
        }
        if (searching) {
            when (n) {
                "khong can danh gia tot", "khong can danh gia cao", "khong can nhieu sao" ->
                    return Filter(previous.copy(sort = previous.sort?.takeUnless { it == "RATING" }),
                        needsUnit = context.pendingField == "priceUnit")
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
                "bo loc tien ich", "bo tat ca tien ich", "khong can tien ich" ->
                    return Filter(previous.copy(amenityIds = null), needsUnit = context.pendingField == "priceUnit")
                "bo loc gio", "bo khung gio", "khong gioi han gio" ->
                    return Filter(previous.copy(date = null, startTime = null, endTime = null), needsUnit = context.pendingField == "priceUnit")
                "bo loc quan", "tat ca cac quan" ->
                    return Filter(previous.copy(districtId = null, courtLabel = null, venueQuery = null))
                "gia re nhat", "uu tien gia re", "sap xep theo gia", "gia mem", "tiet kiem nhat",
                "re nhat", "it ton tien", "it ton tien nhat", "uu tien san phu hop tui tien" ->
                    return Filter(previous.copy(sort = "PRICE_ASC"), needsUnit = context.pendingField == "priceUnit")
            }
            val shortArea = if ((context.pendingField in setOf("location", "time", "date") || searching) &&
                !Regex("""[-+−]\s*\d""").containsMatchIn(text)) {
                Regex("""(?:(?:o|tai) )?(?:(?:quan|huyen) )?([a-z]+(?: [a-z]+){0,3}|(?:q\s*)?(?:[1-9]|1[0-2]))""")
                    .matchEntire(n)
            } else null
            (change.matchEntire(n) ?: shortArea)?.let {
                val name = it.groupValues[1].replace(Regex("""^q\s*(?=\d)"""), "")
                val id = if (name.all(Char::isDigit)) reader.activeDistrictId(name) else reader.namedDistrictId(name)
                if (id == null) return null
                return Filter(previous.copy(districtId = id, venueQuery = null, courtLabel = null),
                    needsUnit = context.pendingField == "priceUnit")
            }
        }
        val retainedBudget = keepPlace.matchEntire(AssistantLocalSearch.normalizeBudget(text))?.groupValues?.get(1)
        val sanitized = AssistantLocalSearch.normalizeThousandSeparators(text)
        if (retainedBudget != null && (!searching || previous.districtId == null && previous.venueQuery == null ||
                invalidNumber.containsMatchIn(sanitized))) return null
        val parsed = AssistantLocalSearch.parse(retainedBudget ?: sanitized)
        val district: String?
        val price: AssistantLocalSearch
        if (parsed == null) {
            if (retainedBudget != null) return null
            if (Regex("""\d[.,]\d|[-−+]\s*\d""").containsMatchIn(sanitized)) return null
            val (place, budget) = namedPrice.matchEntire(AssistantLocalSearch.normalizeBudget(sanitized))?.destructured ?: return null
            val name = AssistantSearchHints.districtCandidate(place) ?: return null
            price = AssistantLocalSearch.parse(budget) ?: return null
            district = reader.namedDistrictId(name) ?: return null
        } else {
            price = parsed
            district = parsed.district?.let { reader.activeDistrictId(it) ?: return null }
        }
        if (price.emptyRange) return Filter(AssistantPatch(), invalidPrice = true)
        val budgetOnly = retainedBudget != null || Regex("""(?:duoi|tren|tu|toi da) \d+.*""").matches(AssistantLocalSearch.normalizeBudget(text))
        val base = if (searching && (budgetOnly || (price.total && district == null))) previous else AssistantPatch()
        val criteria = base.copy(districtId = district ?: base.districtId, priceMin = price.min, priceMax = price.max,
            priceUnit = when {
                price.total -> AssistantPriceUnit.TOTAL
                price.askUnit -> AssistantPriceUnit.UNKNOWN
                price.min != null || price.max != null -> AssistantPriceUnit.HOUR
                else -> null
            }, sort = base.sort ?: "RATING")
        return Filter(criteria, needsUnit = price.askUnit)
    }
}
