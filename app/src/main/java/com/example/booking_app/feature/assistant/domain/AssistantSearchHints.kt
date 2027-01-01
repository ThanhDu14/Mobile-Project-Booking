package com.example.booking_app.feature.assistant.domain

import java.text.Normalizer
import java.util.Locale

/** Presentation hints stay on-device; venue IDs are never included in the model context. */
data class AssistantSearchOptions(val limit: Int = 3, val excludeVenueIds: Set<String> = emptySet(), val randomPick: Boolean = false) {
    init { require(limit in 1..3 && excludeVenueIds.size <= 150) }
}
object AssistantSearchHints {
    internal fun normalize(text: String) = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "").replace('đ', 'd').replace(Regex("[^a-z0-9]+"), " ").trim()
        .replace(Regex("(?: (?:di|nhe|nha|nhu|nhi|voi|a|ban|oi|nhe ban|nha ban|ban oi))+$"), "")
    // Only discard complete onboarding sentences. Unknown clauses and filters stay intact.
    private val introduction = Regex(
        """^(?:minh|toi|tui) (?:moi (?:dung|su dung|cai)|lan dau (?:dung|su dung)) (?:smashnow|app|ung dung)(?: lan dau)?""" +
            """(?: va chua quen (?:cach )?thao tac(?: tren dien thoai)?)? """ +
            """(?:(?:(?:minh|toi) da (?:thu )?xem qua vai man hinh nhung )?(?:van )?(?:can ban )?giai thich(?: ngan gon)?(?: bang tieng viet)? )?""" +
            """(?:(?:neu co the thi )?huong dan tung buoc(?: giup (?:minh|toi))? )?"""
    )
    internal fun withoutIntroduction(normalized: String) = normalized.replaceFirst(introduction, "")

    private val generic = setOf("de xuat 1 san cho toi danh", "de xuat mot san cho toi danh", "kiem giup minh 1 san", "goi y cho minh mot san",
        "goi y giup minh mot san cau long", "chon cho toi mot san", "co san nao phu hop khong",
        "nen danh o san nao", "goi y vai san cho minh", "co cho nao danh cau long khong")
    // An explicit new district search must not inherit a previous venue, budget or time slot.
    private val searchStart = Regex("""^(?:(?:minh|toi) )?(?:muon (?:danh|choi) cau(?: long)?|(?:tim|kiem|goi y|de xuat)(?: cho (?:toi|minh))?(?: mot| [123])? san)\b""")
    private val numberedDistrict = Regex("""\b(?:quan|q)\s*\d{1,2}\b""")
    private val continuation = Regex("""\b(?:khac|nhu cu|nhu tren|vua roi|van|giu nguyen|tiep|hon|cung gia|do|nay)\b""")
    fun startsDistrictSearch(text: String): Boolean {
        val n = normalize(text)
        return searchStart.containsMatchIn(n) && numberedDistrict.containsMatchIn(n) && !continuation.containsMatchIn(n)
    }
    private val near = Regex("""(?:(?:toi|minh) )?(?:muon )?(?:(?:tim|kiem|chon|goi y|co) )?(?:(?:san|cho)(?: cau long)?(?: nao)? )?(?:(?:o )?(?:gan day|gan toi|gan minh|gan cho toi|gan nhat|gan day nhat|quanh day))(?: khong)?""")
    private val random = Regex(
        """\b(?:ngau nhien|bat ky|random|chon dai|boc dai|lay dai|san nao cung duoc|danh dau cung duoc|choi dau cung duoc|o dau cung duoc)\b"""
    )
    private val randomDisqualifier = Regex("""\b(?:quan|q\s*\d|duoi|toi da|tren|tu \d|hom nay|ngay mai|mai|\d+h|\d+:\d+|thang|tuan|co dinh|re nhat|gan|danh gia|sao|may lanh|gui xe|giu xe)\b""")
    private val district = Regex("""(?:(?:toi|minh) )?(?:muon )?(?:tim|kiem|chon|goi y|de xuat) (?:mot |1 )?san(?: cau long)? (?:o |tai )?(?:quan |huyen )?([a-z]+(?: [a-z]+){0,3})""")
    fun nearest(text: String) = near.matches(normalize(text))
    fun randomPick(text: String): Boolean {
        val n = normalize(text)
        if (!random.containsMatchIn(n)) return false
        return !randomDisqualifier.containsMatchIn(n)
    }
    private val shortDistrict = Regex("""san (?:o |tai )?(?:quan |huyen |thanh pho |tp )?([a-z]+(?: [a-z]+){0,2})""")
    fun districtCandidate(text: String): String? {
        val n = normalize(text)
        return (district.matchEntire(n) ?: shortDistrict.matchEntire(n))?.groupValues?.get(1)
    }
    private val simplePick = Regex("""(?:(?:toi|minh) )?(?:muon )?(?:goi y|de xuat|chon|kiem|tim|recommend|chot)(?: (?:giup|ho|cho))?(?: (?:minh|toi|tui))? (?:mot|hai|ba|[123]) san(?: cau long)?(?: cho (?:minh|toi|tui)(?: danh)?)?""")
    private val followUpCount = Regex("""(?:(?:con )?(?:2|3|hai|ba) san(?: thi sao)?|(?:goi y|de xuat|tim) (?:2|3|hai|ba) san(?: cau long)?)""")
    fun isGenericSuggestion(text: String) = normalize(text).let { it in generic || simplePick.matches(it) }
    fun isFollowUpCountSuggestion(text: String) = followUpCount.matches(normalize(text))
    private val otherSuggestion = Regex(
        """(?:(?:cho (?:minh|toi|tui)|goi y|de xuat|xem|(?:(?:toi|minh|tui) )?(?:muon )?(?:danh|choi|tim|doi|chon)) )?(?:con |co )?(?:san|cho|co so)(?: nao)? khac(?: khong| hong| ko)?|""" +
            """(?:tuc la )?(?:san|cho|co so) khac(?: voi .+)?(?: luon)?|doi san|them san|xem them san"""
    )
    private val otherComplaintCue = Regex("""\b(?:doi |tim |goi y |de xuat |xem |co |con )?(?:san|cho|co so)(?: nao)? khac\b""")
    private val otherFilterDisqualifier = Regex("""\b(?:quan|q\s*\d|duoi|toi da|tren|tu \d|hom nay|ngay mai|mai|\d+h|\d+:\d+|may lanh|gui xe|giu xe|tai |tieu chi)\b""")
    fun isOtherSuggestion(text: String): Boolean {
        val n = normalize(text)
        if (otherSuggestion.matches(n)) return true
        if (Regex("""\b(?:re hon|dat hon|gan hon|tot hon)\b""").containsMatchIn(n)) return false
        return otherComplaintCue.containsMatchIn(n) && !otherFilterDisqualifier.containsMatchIn(n)
    }
    fun opensSearchScreen(text: String) = normalize(text) == "mo tim san"
    private const val order = "dau tien|thu nhat|thu hai|thu ba|cuoi|cuoi cung|thu [123]|so [123]"
    private val ordinalSelection = Regex(
        """(?:(?:ok|o|u|vay|the|thoi|duoc|duoc do|duoc day|uh) )*(?:(?:toi|minh|tui) )?(?:(?:chon|xem|lay|chot|thu|dat|choi|danh)(?: luon)? )?(?:cai san|san|cai|so|co so) ($order|[123])(?: ay| do| luon| thu| giup| giup minh| giup toi)?|(?:chot|chon|lay) ([123])"""
    )
    private const val rating = "(?:duoc khen nhieu|danh gia (?:cao|tot)|nhieu sao)"
    private val rated = Regex("""\b$rating\b""")
    private val negatedRating = Regex("""\b(?:khong|ko|dung|bo qua)(?: can| phai| muon| uu tien| chon| tim)?(?: cho| san| noi)?(?: duoc)? $rating\b""")
    private val otherPriority = Regex("""\b(?:re|tiet kiem|it ton tien|gia (?:thap|mem)|gan (?:toi|minh|day|nhat)|quanh day|khoang cach)\b""")

    // Keep ranking independent from budget and location filters, including cached replies.
    fun rejectsRating(text: String) = negatedRating.containsMatchIn(normalize(text))
    fun prefersRating(text: String): Boolean {
        val n = normalize(text)
        return rated.containsMatchIn(n) && !negatedRating.containsMatchIn(n) && !otherPriority.containsMatchIn(n)
    }

    // Fallback is deliberately a whole-turn grammar. Unknown constraints must
    // never disappear just because Gemini was unavailable.
    data class FallbackSearch(val districtNumber: String?, val patch: AssistantPatch)
    private val sameArea = Regex(
        """(?:van o|giu nguyen) (?:khu|khu vuc|quan) (?:do|cu)(?: nhung)? (?:chon|tim|uu tien) (?:noi|san|cho) (?:duoc )?$rating hon"""
    )
    private val rankedSearch = Regex(
        """(?:(hom nay|nay) )?(?:(?:minh |toi )?muon )?(?:tim san|kiem san|goi y san|san|danh cau(?: long)?|danh dau(?: cho vui)?)""" +
            """(?: (?:o |tai )?(?:quan |q ?)([1-9]|1[0-2]))?(?: uu tien)?(?: (?:cho|san)(?: nao)?)?(?: duoc)? $rating(?: nhi| khong)?"""
    )
    fun rankedFallback(text: String, base: AssistantPatch = AssistantPatch()): FallbackSearch? {
        val n = normalize(text)
        if (sameArea.matches(n)) {
            // "Khu đó" cannot identify an area without a previous district.
            if (base.districtId == null || base.venueQuery != null || base.courtLabel != null) return null
            return FallbackSearch(null, base.copy(sort = "RATING"))
        }
        val match = rankedSearch.matchEntire(n) ?: return null
        val area = match.groupValues[2].ifEmpty { null }
        val patch = when {
            match.groupValues[1].isNotEmpty() -> AssistantPatch(
                date = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toString())
            area != null -> AssistantPatch()
            else -> base
        }
        return FallbackSearch(area, patch.copy(sort = "RATING"))
    }

    private val availability = Regex("""\b(?:con (?:san|cho|trong)|san (?:nao )?trong(?! nha| khu| quan)|gio trong|kiem tra lich trong|slot|available|availability)\b""")
    fun asksAvailability(text: String) = availability.containsMatchIn(normalize(text))
    private val availabilitySuffix = Regex(""" con (?:trong|cho)(?: khong| hong| ko)?$""")
    fun asksOrdinalAvailability(text: String) = availabilitySuffix.containsMatchIn(normalize(text)) && isOrdinalSelection(text)
    private fun ordinalMatch(text: String) = ordinalSelection.matchEntire(normalize(text).replace(availabilitySuffix, ""))
    fun isOrdinalSelection(text: String) = ordinalMatch(text) != null
    fun ordinalCardIndex(text: String, count: Int): Int? {
        if (count <= 0) return null
        val m = ordinalMatch(text) ?: return null
        val token = m.groupValues[1].ifEmpty { m.groupValues[2] }
        return when (token) {
            "dau tien", "thu nhat", "thu 1", "so 1", "1" -> 0
            "thu hai", "thu 2", "so 2", "2" -> 1
            "thu ba", "thu 3", "so 3", "3" -> 2
            "cuoi", "cuoi cung" -> count - 1
            else -> null
        }?.takeIf { it in 0 until count }
    }
    fun options(text: String, previousVenueIds: Set<String> = emptySet()): AssistantSearchOptions {
        val n = normalize(text)
        val count = Regex("\\b(1|mot|2|hai|3|ba) (?:san|co so|cho)\\b").find(n)?.groupValues?.get(1)
        val limit = when (count) { "1", "mot" -> 1; "2", "hai" -> 2; else -> 3 }
        val other = isOtherSuggestion(text) || Regex("\\b(?:san|co so|cho) khac\\b").containsMatchIn(n)
        return AssistantSearchOptions(limit, if (other) previousVenueIds.take(150).toSet() else emptySet())
    }
}
