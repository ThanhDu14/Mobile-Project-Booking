package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * Các quy tắc hiểu ngôn ngữ tự nhiên tiếng Việt và quản lý ngữ cảnh cho Trợ lý SmashNow.
 * Xử lý trước khi rơi sang AI để tránh dính bộ lọc cũ, hỏi vòng vo hoặc phân loại nhầm.
 */
object AssistantSmartRules {

    private val outsideHcmc = listOf(
        "ha noi" to "Hà Nội",
        "da nang" to "Đà Nẵng",
        "hai phong" to "Hải Phòng",
        "can tho" to "Cần Thơ",
        "nha trang" to "Nha Trang",
        "hue" to "Huế",
        "vung tau" to "Vũng Tàu",
        "da lat" to "Đà Lạt",
        "binh duong" to "Bình Dương",
        "dong nai" to "Đồng Nai",
        "bien hoa" to "Biên Hòa",
        "long an" to "Long An",
        "tay ninh" to "Tây Ninh",
        "bac ninh" to "Bắc Ninh",
        "quang ninh" to "Quảng Ninh",
        "thanh hoa" to "Thanh Hóa",
        "nghe an" to "Nghệ An",
        "khanh hoa" to "Khánh Hòa",
        "lam dong" to "Lâm Đồng",
        "phu quoc" to "Phú Quốc",
        "buon ma thuot" to "Buôn Ma Thuột",
        "quy nhon" to "Quy Nhơn",
        "hoi an" to "Hội An",
    )

    private val searchContextWord = Regex("""\b(?:san|cau long|dat|tim|kiem|goi y|de xuat|co san|cho choi|cho danh)\b""")

    /** Khu vực ngoài TP.HCM: trả lời thẳng phạm vi hỗ trợ, không hỏi ngược ngày/giờ. */
    fun outOfAreaReply(text: String): AssistantPresentation? {
        val n = AssistantSearchHints.normalize(text)
        if (!searchContextWord.containsMatchIn(n)) return null
        val matched = outsideHcmc.firstOrNull { (key, _) -> Regex("""\b$key\b""").containsMatchIn(n) } ?: return null
        return AssistantPresentation.create(
            text = "Hiện SmashNow chỉ hỗ trợ tìm và đặt sân tại khu vực TP.HCM, chưa có sân ở ${matched.second}. " +
                "Bạn có thể nhắn một quận tại TP.HCM (ví dụ Quận 10, Quận 12, Tân Phú) để mình tìm giúp nhé.",
            actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
            sourceVersion = "020",
            complete = true,
        )
    }

    /** Câu kiến thức cầu lông / kiến thức chung / ăn uống ngoài phạm vi sử dụng app SmashNow (FR-022). */
    private val offTopicBadminton = Regex(
        """\b(?:tieu chuan|kich thuoc|chieu dai|chieu rong|chieu cao luoi|dai bao nhieu|rong bao nhieu|cao bao nhieu)\b.*\b(?:san|luoi|vot|cau long|met)\b|""" +
            """\b(?:san cau long|luoi cau long)\b.*\b(?:tieu chuan|kich thuoc|dai bao nhieu|rong bao nhieu|bao nhieu met)\b|""" +
            """\b(?:luat cau long|luat danh don|luat danh doi|cach tinh diem cau long|cach dap cau|cach phat cau|ky thuat cau long|mua vot|chon vot|cang cuoc|dan vot)\b|""" +
            """\b(?:quan an|nha hang|an uong|mon an|quan cafe|quan ca phe|tra sua|khach san)\b"""
    )

    fun isGeneralBadmintonOffTopic(text: String): Boolean {
        val n = AssistantSearchHints.normalize(text)
        return offTopicBadminton.containsMatchIn(n)
    }

    /**
     * Phát hiện mốc giờ không chia hết 30 phút (vd 18h15) hoặc khoảng giờ rõ ràng nhưng không hợp lệ
     * (< 1 giờ hoặc > 4 giờ, FR-024) để giải thích trực tiếp thay vì im lặng hỏi lại giờ.
     */
    private val nonHalfHourClock = Regex("""\b\d{1,2}(?:h|:)(0[1-9]|[12][0-9]|3[1-9]|[45][0-9])\b""")
    private val explicitClockSpan = Regex(
        """\b(?:tu )?(\d{1,2})(?:h|:| ?gio)(00|30)?(?: (sang|trua|chieu|toi))?(?: *(?:den|toi|-|–) *| +)(\d{1,2})(?:h|:| ?gio)(00|30)?(?: (sang|trua|chieu|toi))?\b"""
    )

    fun invalidDurationReply(text: String): String? {
        val lower = AssistantWindowQuery.normalizeVietnameseClock(text.lowercase(Locale.ROOT))
        if (nonHalfHourClock.containsMatchIn(lower)) {
            return "Khung giờ đặt sân chỉ hỗ trợ theo mốc 30 phút (ví dụ 18:00 hoặc 18:30). Bạn chọn lại khung giờ nhé."
        }
        val raw = AssistantSearchHints.normalize(lower.replace(":", "h"))
        val m = explicitClockSpan.find(raw) ?: return null
        val h1 = m.groupValues[1].toIntOrNull() ?: return null
        val min1 = m.groupValues[2].toIntOrNull() ?: 0
        val p1 = m.groupValues[3].ifEmpty { null }
        val h2 = m.groupValues[4].toIntOrNull() ?: return null
        val min2 = m.groupValues[5].toIntOrNull() ?: 0
        val p2 = m.groupValues[6].ifEmpty { null } ?: p1
        val startPart = p1 ?: p2
        if (h1 > 24 || h2 > 24) {
            return "Giờ bạn nhập không hợp lệ (chỉ trong khoảng 00:00 đến 24:00). Bạn chọn lại khung giờ nhé."
        }
        fun toMin(h: Int, mi: Int, p: String?): Int? {
            val adj = when (p) {
                "sang" -> h.takeIf { it in 0..12 }
                "trua" -> h.takeIf { it in 10..14 } ?: (h + 12).takeIf { h in 1..2 }
                "chieu", "toi" -> if (h in 1..11) h + 12 else h.takeIf { it in 12..24 }
                else -> h.takeIf { it in 0..24 }
            } ?: return null
            return adj * 60 + mi
        }
        val start = toMin(h1, min1, startPart) ?: return null
        val end = toMin(h2, min2, p2) ?: return null
        val diff = end - start
        return when {
            diff < 0 && start >= 18 * 60 && end <= 6 * 60 ->
                "Hệ thống chỉ hỗ trợ đặt khung giờ trong cùng một ngày (đến 24:00), không đặt vắt qua nửa đêm. Bạn chọn lại giờ nhé."
            diff <= 0 ->
                "Giờ kết thúc phải sau giờ bắt đầu (từ 1 đến 4 giờ liên tục). Bạn chọn lại khung giờ nhé."
            diff > 240 -> {
                val hours = if (diff % 60 == 0) "${diff / 60} giờ" else "${diff / 60} giờ ${diff % 60} phút"
                "Mỗi sân đặt tối đa 4 giờ liên tục (khung giờ bạn chọn là $hours). Bạn chọn lại khung giờ từ 1 đến 4 giờ nhé."
            }
            diff < 60 -> "Mỗi lượt đặt cần tối thiểu 1 giờ liên tục (từ 1 đến 4 giờ, theo mốc 30 phút). Bạn chọn lại khung giờ nhé."
            else -> null
        }
    }

    /**
     * Phát hiện ngày quá khứ ("hôm qua", "tuần trước", "ngày 1/12/2026"), ngày không tồn tại ("30/2")
     * hoặc ngày quá 30 ngày ("15/3/2027") cho câu hỏi tìm/đặt sân (không áp dụng cho tra lịch sử đơn).
     */
    private val pastDateKeywords = Regex("""\b(?:hom qua|hom kia|tuan truoc|thang truoc|nam ngoai)\b""")
    private val bookingHistoryCue = Regex("""\b(?:da dat|da huy|da choi|da ton|da chi|bao cao|thong ke|lich dat|lich cua|lich su|lich hom qua|don hom qua|lich tuan truoc|don tuan truoc|lich thang truoc|don thang truoc|don cua|don tu choi|don huy|don cho|chi tieu|bi tu choi|don bi|hoan thanh|xem lich|xem don)\b""")
    private val explicitSlashDate = Regex("""\b(?:ngày |ngay |mùng |mung )?(\d{1,2})/(\d{1,2})(?:/(\d{4}))?\b""", RegexOption.IGNORE_CASE)
    private val explicitTextDate = Regex("""\b(?:ngày |ngay |mùng |mung )(\d{1,2}) (?:tháng |thang )(\d{1,2})(?: (?:năm |nam )?(\d{4}))?\b""", RegexOption.IGNORE_CASE)

    /**
     * Phiên bản không phụ thuộc đồng hồ hệ thống cho ViewModel: bắt từ khóa quá khứ rõ ràng ("hôm qua", "tuần trước")
     * và ngày không tồn tại trên lịch ("30/2"). Các ngày cụ thể (vd "1/12/2026") được DomainAssistantReader kiểm tra theo AppClock.
     */
    fun staticInvalidBookingDateReply(text: String): String? {
        val n = AssistantSearchHints.normalize(text)
        if (bookingHistoryCue.containsMatchIn(n)) return null
        if (pastDateKeywords.containsMatchIn(n)) {
            return "Không thể đặt sân cho ngày đã qua. Bạn chọn từ hôm nay đến trong vòng 30 ngày tới nhé."
        }
        val m = explicitSlashDate.find(text) ?: explicitTextDate.find(text) ?: return null
        val d = m.groupValues[1].toIntOrNull() ?: return null
        val mo = m.groupValues[2].toIntOrNull() ?: return null
        val y = m.groupValues[3].toIntOrNull() ?: 2027
        if (runCatching { LocalDate.of(y, mo, d) }.isFailure) {
            return "Ngày ${d.toString().padStart(2, '0')}/${mo.toString().padStart(2, '0')} không hợp lệ trên lịch. Bạn kiểm tra lại ngày giúp mình nhé."
        }
        return null
    }

    fun invalidBookingDateReply(text: String, today: LocalDate = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))): String? {
        val n = AssistantSearchHints.normalize(text)
        if (bookingHistoryCue.containsMatchIn(n)) return null
        val fmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT)
        if (pastDateKeywords.containsMatchIn(n)) {
            return "Không thể đặt sân cho ngày đã qua. Bạn chọn từ hôm nay (${today.format(fmt)}) đến trong vòng 30 ngày tới nhé."
        }
        val m = explicitSlashDate.find(text) ?: explicitTextDate.find(text) ?: return null
        val d = m.groupValues[1].toIntOrNull() ?: return null
        val mo = m.groupValues[2].toIntOrNull() ?: return null
        val y = m.groupValues[3].toIntOrNull() ?: today.year
        val parsed = runCatching { LocalDate.of(y, mo, d) }.getOrNull()
            ?: return "Ngày ${d.toString().padStart(2, '0')}/${mo.toString().padStart(2, '0')} không hợp lệ trên lịch. Bạn kiểm tra lại ngày giúp mình nhé."
        return when {
            parsed.isBefore(today) ->
                "Ngày ${parsed.format(fmt)} đã qua rồi, không thể đặt sân cho ngày trước hôm nay. Bạn chọn từ hôm nay (${today.format(fmt)}) đến trong vòng 30 ngày tới nhé."
            parsed.isAfter(today.plusDays(30)) ->
                "Ngày ${parsed.format(fmt)} vượt quá giới hạn đặt trước 30 ngày. Bạn chọn ngày gần hơn trong vòng 30 ngày tới nhé."
            else -> null
        }
    }

    /** Câu chọn sân theo thứ tự kèm ngày cụ thể, ví dụ "Sân thứ 3 đánh vào ngày 2/1". */
    private val ordinalDatePattern = Regex(
        """^(?:(?:toi|minh|tui) )?(?:chon |xem |lay |dat )?(?:san|cai|co so) (?:thu )?(1|2|3|nhat|hai|ba|dau tien|cuoi(?: cung)?)\b.*?(?:ngay (\d{1,2})/(\d{1,2})(?:/(\d{4}))?|\b(hom nay|ngay mai|mai|ngay kia)\b)"""
    )

    fun ordinalWithDate(
        text: String,
        previousCards: List<AssistantCard>,
        today: LocalDate = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")),
    ): Pair<AssistantCard, LocalDate>? {
        if (previousCards.isEmpty()) return null
        val n = text.lowercase(Locale.ROOT)
            .let { java.text.Normalizer.normalize(it, java.text.Normalizer.Form.NFD) }
            .replace(Regex("\\p{M}"), "").replace('đ', 'd')
            .replace(Regex("[^a-z0-9/]+"), " ").trim()
        val m = ordinalDatePattern.find(n) ?: return null
        val idx = when (m.groupValues[1]) {
            "1", "nhat", "dau tien" -> 0
            "2", "hai" -> 1
            "3", "ba" -> 2
            "cuoi", "cuoi cung" -> previousCards.lastIndex
            else -> return null
        }.takeIf { it in previousCards.indices } ?: return null
        val date = if (m.groupValues[2].isNotEmpty()) {
            val day = m.groupValues[2].toIntOrNull() ?: return null
            val month = m.groupValues[3].toIntOrNull() ?: return null
            val year = m.groupValues[4].toIntOrNull() ?: today.year
            runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: return null
        } else {
            when (m.groupValues[5]) {
                "mai", "ngay mai" -> today.plusDays(1)
                "ngay kia" -> today.plusDays(2)
                else -> today
            }
        }
        return previousCards[idx] to date
    }

    /** Nhận diện yêu cầu đặt sân cố định theo tuần (041), không phải câu hỏi "cách đặt sân cố định". */
    private val recurringIntent = Regex("""\bdat(?: san| lich)? co dinh\b|\bdat hang tuan\b|\bdat theo tuan\b""")
    private val howQuestion = Regex("""\b(?:cach|lam sao|lam the nao|nhu the nao|o dau|huong dan)\b""")
    private val numberedDistrict = Regex("""\b(?:quan|q) ?(1[0-2]|[1-9])\b""")
    private val namedAreaAfterPreposition = Regex("""\b(?:o|tai) (?:quan |huyen )?([a-z]+(?: [a-z]+){0,2})\b""")

    suspend fun recurringSearch(text: String, reader: AssistantReader): AssistantPatch? {
        val n = AssistantSearchHints.normalize(text)
        if (!recurringIntent.containsMatchIn(n) || howQuestion.containsMatchIn(n)) return null
        val districtId = numberedDistrict.find(n)?.groupValues?.get(1)?.let { reader.activeDistrictId(it) }
            ?: namedAreaAfterPreposition.findAll(n).firstNotNullOfOrNull { match ->
                val candidate = match.groupValues[1]
                reader.namedDistrictId(candidate)
            }
        return AssistantPatch(districtId = districtId, bookingMode = AssistantBookingMode.RECURRING, sort = "RATING")
    }

    /** Các câu bắt đầu yêu cầu tìm mới hoàn toàn hoặc phạm vi toàn TP.HCM — không được dính quận cũ. */
    private val explicitFresh = Regex(
        """\b(?:de xuat|goi y|tim|kiem)(?: (?:cho )?(?:toi|minh|tui))? san moi(?: hoan toan)?\b|""" +
            """\bsan moi hoan toan\b|\btim lai tu dau\b|\bsan khac hoan toan\b|\b(?:tim|goi y|de xuat) san bat ky\b|""" +
            """^(?:tim san giup (?:toi|minh|tui)|giup (?:toi|minh|tui) tim san|tim giup (?:toi|minh|tui) san)$"""
    )
    private val cityWideHcmc = Regex("""\b(?:o |tai )?(?:tp ?hcm|thanh pho ho chi minh|sai gon|ho chi minh)\b""")
    private val standaloneSuperlative = Regex(
        """^(?:(?:toi|minh|tui) )?(?:muon )?(?:(?:tim|kiem|goi y|de xuat|cho (?:toi|minh) xem) )?(?:san(?: cau long)?(?: nao)? """ +
            """(?:danh gia (?:cao|tot) nhat|re nhat|gia re nhat|tot nhat|nhieu sao nhat)|top(?: [1-3])? san)(?: o tp ?hcm| o sai gon| o ho chi minh)?$"""
    )

    private val freshStandaloneSearch = Regex(
        """^(?:(?:toi|minh|tui) )?(?:muon )?(?:tim|kiem|goi y|de xuat)(?: (?:giup|cho) (?:toi|minh|tui))? (?:[123] |mot )?san\b.*\b(?:o|tai) [a-z]|""" +
            """^(?:co )?san(?: cau long)? nao co\b"""
    )
    private val continuationCue = Regex("""\b(?:khac|nhu cu|nhu tren|vua roi|van|giu nguyen|tiep|hon|cung gia|do|nay)\b""")

    fun isExplicitFreshSuggestion(text: String): Boolean = explicitFresh.containsMatchIn(AssistantSearchHints.normalize(text))

    fun shouldResetContext(text: String): Boolean {
        val n = AssistantSearchHints.normalize(text)
        return explicitFresh.containsMatchIn(n) ||
            cityWideHcmc.containsMatchIn(n) ||
            standaloneSuperlative.matches(n) ||
            (freshStandaloneSearch.containsMatchIn(n) && !continuationCue.containsMatchIn(n)) ||
            AssistantSearchHints.nearest(text)
    }

    /** "Sân nào đánh giá cao nhất" / "Sân nào rẻ nhất ở TP HCM" -> chạy thẳng toàn TP.HCM. */
    fun standaloneRankedSearch(text: String): AssistantPatch? {
        val n = AssistantSearchHints.normalize(text)
        if (!standaloneSuperlative.matches(n)) return null
        val sort = if (Regex("""\bre nhat\b""").containsMatchIn(n)) "PRICE_ASC" else "RATING"
        return AssistantPatch(sort = sort)
    }

    /** Hỏi địa chỉ, khoảng cách, đánh giá/review (tích cực/tiêu cực), tiện ích, giá hoặc số sân con của 1 cơ sở (hoặc cơ sở vừa nhắc). */
    data class VenueInfoQuery(
        val name: String,
        val aspects: Set<VenueInfoAspect>,
        val sentiment: ReviewSentiment = ReviewSentiment.ALL,
    ) {
        val aspect: VenueInfoAspect get() = aspects.first()
    }

    private val distanceIntent = Regex("""\bcach (?:cho )?(?:toi|minh|day|tui) bao (?:nhieu|xa)\b|\bbao (?:nhieu km|xa)\b|\bcach (?:may km|bao xa)\b|\bkhoang cach\b|\bdi (?:toi|den) .+ bao lau\b""")
    private val ratingIntent = Regex(
        """\bco tot (?:khong|ko)\b|\bmay sao\b|\bbao nhieu sao\b|""" +
            """\bdanh gia\b.*\b(?:ra sao|the nao|nhu nao|tot khong|may sao|nhieu khong|chua)\b|""" +
            """^danh gia\b|\b(?:co ai|da co) danh gia\b|\bdanh gia cua\b|\bnhan xet\b|\breview\b|\bkhen che\b|""" +
            """\bnguoi (?:ta|dung) (?:khen|che|noi|danh gia)\b|\b(?:tieu cuc|tich cuc)\b|""" +
            """\b(?:co ai |bi )?che(?: gi| ko| khong)?\b|\bkhen gi\b|\bdiem (?:tru|cong|manh|yeu)\b|""" +
            """\b(?:uu|nhuoc) diem\b|\bphan hoi\b|\bbinh luan\b|\bcomment\b|\bfeedback\b|""" +
            """\bduoi [1-4] sao\b|\b5 sao nhieu khong\b"""
    )
    private val negativeSentimentCue = Regex("""\b(?:tieu cuc|che|diem tru|nhuoc diem|diem yeu|duoi [1-4] sao|khong hai long|phan nan)\b""")
    private val positiveSentimentCue = Regex("""\b(?:tich cuc|khen|diem cong|uu diem|diem manh|5 sao|tot nhat|hai long)\b""")
    private val amenityIntent = Regex("""\btien ich\b|\bco (?:cho |bai )?(?:gui xe|giu xe|dau xe|may lanh|dieu hoa|ban cau|thue vot|nuoc uong|can tin|phong tam|wifi|nha ve sinh)\b""")
    private val courtsIntent = Regex("""\b(?:co )?(?:may|bao nhieu) san(?: con)?\b|\bso san\b|\bquy mo\b""")
    private val priceAspectIntent = Regex("""(?<!danh )\bgia bao nhieu\b|\bbang gia\b|\bbao nhieu tien\b|(?<!danh )\bgia (?:the nao|sao|ra sao)\b""")
    private val hoursAspectIntent = Regex("""\bmay gio (?:mo|dong) cua\b|\bgio (?:mo|dong) cua\b|\bmo cua (?:tu|den|luc) may gio\b|\bdong cua (?:luc )?may gio\b""")
    private val addressIntent = Regex("""\bdia chi\b|\bnam o dau\b|\bo dau\b|\bo quan nao\b|\bo khu vuc nao\b|\bduong nao\b|\bchi duong\b""")
    private val venueInfoExcluded = Regex(
        """\b(?:cach|lam sao|huong dan) (?:dat|huy|xem|danh gia|nhan tin|lien he|nhap|tham gia|dang ky)\b|""" +
            """\b(?:tai sao|vi sao) (?:minh |toi )?khong danh gia\b|""" +
            """\bdanh gia (?:cao|tot|thap)\b|\b(?:tong so|so luong) san\b|""" +
            """\b(?:ma qr|check in|voucher|ma giam gia|san yeu thich|thong bao|nhom cong dong|vang lai)\b|""" +
            """^(?:co )?san(?: cau long)? nao (?:co |tren |tu |dat |bi |danh gia |duoc |it sao|thap nhat|mo cua)|""" +
            """^(?:co bao nhieu|tong cong co may|co may|may|bao nhieu) san\b(?! con)"""
    )
    private val venueInfoFiller = Regex(
        """\b(?:cho (?:minh|toi|hoi)|minh|toi|hoi|dia chi|vi tri|cua|san|co so|cau long|clb|nam o dau|o dau|o quan nao|o khu vuc nao|duong nao|chi duong|""" +
            """cach cho toi|cach cho minh|cach toi|cach minh|cach day|bao nhieu km|bao nhieu|bao xa|khoang cach|di toi|di den|toi|den|bao lau|""" +
            """co tot khong|tot khong|co on khong|may sao|bao nhieu sao|duoc danh gia|danh gia|nhan xet|review|khen che|nguoi dung|nguoi ta|khen|che|noi|ve|""" +
            """tieu cuc|tich cuc|diem tru|diem cong|uu diem|nhuoc diem|diem manh|diem yeu|phan hoi|binh luan|comment|feedback|""" +
            """co cho gui xe|co bai giu xe|co gui xe|co giu xe|co may lanh|co ban cau|co thue vot|co nuoc uong|co phong tam|co wifi|tien ich|""" +
            """co ai|da co|chua|duoi [1-4] sao|5 sao|nhieu khong|bi|nao|co|la|thi|gi|""" +
            """gia bao nhieu|bang gia|bao nhieu tien|gia the nao|gia sao|gia ra sao|gia|tien|""" +
            """may gio mo cua|may gio dong cua|gio mo cua|gio dong cua|mo cua|dong cua|""" +
            """co may|may|quy mo|con|the nao|ra sao|nhu nao|vay|la gi|nhi|khong|ko|nay|do|ay|vua roi|hien tai)\b"""
    )
    private val referencePronoun = Regex("""\b(?:san do|san nay|san ay|co so do|co so nay|cho do|no)\b""")

    fun venueInfoQuery(text: String): VenueInfoQuery? {
        val n = AssistantSearchHints.normalize(text)
        if (venueInfoExcluded.containsMatchIn(n)) return null
        // Tránh nuốt câu so sánh 2 sân ("So sánh sân PAM và sân Trường Chinh 909")
        if (compareVenuesQuery(text) != null) return null
        val aspects = linkedSetOf<VenueInfoAspect>()
        if (distanceIntent.containsMatchIn(n)) aspects += VenueInfoAspect.DISTANCE
        if (ratingIntent.containsMatchIn(n)) aspects += VenueInfoAspect.RATING
        if (courtsIntent.containsMatchIn(n)) aspects += VenueInfoAspect.COURTS
        if (amenityIntent.containsMatchIn(n)) aspects += VenueInfoAspect.AMENITIES
        if (addressIntent.containsMatchIn(n) || hoursAspectIntent.containsMatchIn(n)) aspects += VenueInfoAspect.ADDRESS
        if (priceAspectIntent.containsMatchIn(n) && aspects.isNotEmpty()) aspects += VenueInfoAspect.PRICE
        if (aspects.isEmpty()) return null
        val hasNeg = negativeSentimentCue.containsMatchIn(n)
        val hasPos = positiveSentimentCue.containsMatchIn(n)
        val sentiment = when {
            hasNeg && hasPos -> ReviewSentiment.ALL
            hasNeg -> ReviewSentiment.NEGATIVE
            hasPos -> ReviewSentiment.POSITIVE
            else -> ReviewSentiment.ALL
        }
        val cleaned = venueInfoFiller.replace(n, " ").replace(Regex(" +"), " ").trim()
        val refersToCurrent = cleaned.isEmpty() || referencePronoun.containsMatchIn(n)
        if (!refersToCurrent && cleaned.length < 2) return null
        return VenueInfoQuery(if (refersToCurrent) "" else cleaned, aspects, sentiment)
    }

    fun venueInfoName(text: String): String? = venueInfoQuery(text)?.name?.takeIf { it.isNotEmpty() }

    /** Câu hỏi tiếp nối đổi sang sân khác cùng khía cạnh trước đó: "Còn sân Quang Vinh thì sao?". */
    private val followUpSwitch = Regex("""^(?:con |the con |vay con )(?:san |co so |clb )?(.+?) (?:thi sao|ra sao|the nao|nhu nao)$""")
    fun followUpVenueSwitch(text: String): String? {
        val n = AssistantSearchHints.normalize(text)
        val name = followUpSwitch.matchEntire(n)?.groupValues?.get(1)?.trim() ?: return null
        if (name.length < 2 || Regex("""\b(?:quan|q\s*\d|ngay|mai|gio|\d+h|\d+k|san khac|cho khac)\b""").containsMatchIn(name)) return null
        return name
    }

    /** So sánh 2 cơ sở: "So sánh sân PAM và sân Trường Chinh 909", "PAM vs Trường Chinh 909". */
    private val comparePattern = Regex(
        """^(?:(?:hay|giup minh|giup toi) )?(?:so sanh (?:giua )?)?(?:san |co so |clb )?(.+?) (?:va|voi|vs) (?:san |co so |clb )?(.+)$"""
    )
    fun compareVenuesQuery(text: String): Pair<String, String>? {
        val n = AssistantSearchHints.normalize(text)
        if (!n.startsWith("so sanh ") && !Regex("""\bvs\b""").containsMatchIn(n)) return null
        val m = comparePattern.matchEntire(n) ?: return null
        val a = m.groupValues[1].trim()
        val b = m.groupValues[2].trim()
        return if (a.length >= 2 && b.length >= 2) a to b else null
    }

    /** Tìm sân theo tiện ích cụ thể (vd "Sân nào có máy lạnh không", "Sân nào ở Quận 12 dưới 60k có bãi giữ xe"). */
    data class AmenitySearchQuery(
        val amenities: List<String>,
        val districtNumber: String?,
        val districtName: String?,
        val priceMax: Long?,
        val priceUnit: AssistantPriceUnit?,
    )
    private val amenityCatalogKeywords = listOf(
        "may lanh", "dieu hoa", "bai giu xe", "bai gui xe", "cho gui xe", "gui xe", "giu xe", "dau xe",
        "thue vot", "ban cau", "nuoc uong", "can tin", "canteen", "phong tam", "nha ve sinh", "wifi", "tham",
    )
    private val multiVenueAmenityCue = Regex("""\bsan(?: cau long)? nao\b|\btim san\b|\bco san nao\b|\bgoi y san\b""")
    private val terseAmenityStart = Regex("""^(?:tim |co )?san(?: cau long)?\b""")
    private val terseAmenityFiller = Regex("""\b(?:tim|co|san|cau long|nao|o|tai|quan|q\s*\d+|huyen|duoi|toi da|tren|tu|\d+\s*(?:k|d|dong|nghin|ngan)|(?:moi|mot|1)\s*gio|gio|khong|ko)\b""")
    fun amenitySearchQuery(text: String): AmenitySearchQuery? {
        val sanitized = AssistantLocalSearch.normalizeThousandSeparators(text)
        val n = AssistantLocalSearch.normalizeBudget(sanitized)
        val found = amenityCatalogKeywords.filter { kw -> Regex("""\b$kw\b""").containsMatchIn(n) }
            // Bỏ từ ngắn trùng với cụm dài hơn đã khớp (vd "gui xe" khi đã có "bai gui xe")
            .let { raw -> raw.filter { kw -> raw.none { other -> other != kw && other.contains(kw) } } }
        if (found.isEmpty()) return null
        val isMulti = multiVenueAmenityCue.containsMatchIn(n)
        if (!isMulti) {
            if (!terseAmenityStart.containsMatchIn(n)) return null
            var rest = n
            for (kw in found) rest = rest.replace(Regex("""\b$kw\b"""), " ")
            val distNumCheck = numberedDistrict.find(rest)
            if (distNumCheck != null) rest = rest.removeRange(distNumCheck.range)
            // Nếu còn tên cơ sở cụ thể (vd "san pam co gui xe"), để venueInfoQuery xử lý
            val leftover = terseAmenityFiller.replace(rest, " ").trim()
            if (leftover.isNotEmpty() && !Regex("""^(?:tan phu|tan binh|binh thanh|phu nhuan|go vap|thu duc|binh tan|cu chi|hoc mon|binh chanh|nha be|can gio)$""").matches(leftover)) {
                return null
            }
        }
        val distNum = numberedDistrict.find(n)?.groupValues?.get(1)
        val distName = if (distNum == null) namedAreaAfterPreposition.find(n)?.groupValues?.get(1)
            ?: Regex("""\b(tan phu|tan binh|binh thanh|phu nhuan|go vap|thu duc|binh tan)\b""").find(n)?.groupValues?.get(1)
        else null
        val priceMatch = budgetClause.find(n)
        val parsedPrice = priceMatch?.let { AssistantLocalSearch.parse(it.value) }
        val unit = when {
            parsedPrice == null -> null
            parsedPrice.total -> AssistantPriceUnit.TOTAL
            parsedPrice.askUnit -> AssistantPriceUnit.UNKNOWN
            else -> AssistantPriceUnit.HOUR
        }
        return AmenitySearchQuery(found, distNum, distName, parsedPrice?.max, unit)
    }

    /** Tìm sân theo giờ mở cửa sáng sớm hoặc đóng cửa khuya ("Có sân nào mở cửa tới 23h không", "mở cửa từ 5h sáng"). */
    data class OpeningHoursQuery(
        val minCloseMinutes: Int?,
        val maxOpenMinutes: Int?,
        val districtNumber: String?,
        val districtName: String?,
    )
    private val closeLateRegex = Regex("""\b(?:mo|dong)(?: cua)? (?:toi|den|luc)? ?(\d{1,2})(?:h|:| ?gio)(00|30)?\b""")
    private val openEarlyRegex = Regex("""\bmo(?: cua)? (?:tu |som )?(\d{1,2})(?:h|:| ?gio)(00|30)?(?: sang)?\b""")
    fun openingHoursQuery(text: String): OpeningHoursQuery? {
        val n = AssistantSearchHints.normalize(text.lowercase(Locale.ROOT).replace(":", "h"))
        // Không nuốt câu hỏi giờ mở cửa của 1 sân cụ thể ("Sân PAM mấy giờ đóng cửa")
        if (Regex("""\bmay gio\b|\bluc nao\b|\bkhi nao\b""").containsMatchIn(n)) return null
        val distNum = numberedDistrict.find(n)?.groupValues?.get(1)
        val distName = if (distNum == null) namedAreaAfterPreposition.find(n)?.groupValues?.get(1) else null
        closeLateRegex.find(n)?.let { m ->
            val h = m.groupValues[1].toIntOrNull()?.takeIf { it in 18..24 } ?: return@let
            val mi = m.groupValues[2].toIntOrNull() ?: 0
            return OpeningHoursQuery(minCloseMinutes = h * 60 + mi, maxOpenMinutes = null, distNum, distName)
        }
        openEarlyRegex.find(n)?.let { m ->
            val h = m.groupValues[1].toIntOrNull() ?: return@let
            val mi = m.groupValues[2].toIntOrNull() ?: 0
            return when {
                h in 0..10 -> OpeningHoursQuery(minCloseMinutes = null, maxOpenMinutes = h * 60 + mi, distNum, distName)
                h in 20..24 -> OpeningHoursQuery(minCloseMinutes = h * 60 + mi, maxOpenMinutes = null, distNum, distName)
                else -> null
            }
        }
        if (Regex("""\bmo(?: cua)? khuya\b|\bdanh khuya\b|\bdem khuya\b""").containsMatchIn(n)) {
            return OpeningHoursQuery(minCloseMinutes = 22 * 60, maxOpenMinutes = null, distNum, distName)
        }
        if (Regex("""\bmo(?: cua)? som\b""").containsMatchIn(n)) {
            return OpeningHoursQuery(minCloseMinutes = null, maxOpenMinutes = 6 * 60, distNum, distName)
        }
        return null
    }

    /** Hỏi tổng số lượng cơ sở đang hoạt động ("Có bao nhiêu sân ở TP HCM vậy", "tổng số sân", "số lượng sân q12"). */
    data class CountVenuesQuery(val districtNumber: String?, val districtName: String?)
    private val countVenuesRegex = Regex("""\b(?:co bao nhieu|tong cong co may|tong so|so luong|co may|tat ca co bao nhieu) (?:san|co so)(?: cau long)?\b|^(?:may|bao nhieu) (?:san|co so)(?: cau long)?\b""")
    fun countVenuesQuery(text: String): CountVenuesQuery? {
        val n = AssistantSearchHints.normalize(text)
        if (!countVenuesRegex.containsMatchIn(n)) return null
        // Tránh nhầm với hỏi "Sân PAM có mấy sân con?"
        if (Regex("""\bsan con\b|\bcua san\b|\bdat\b""").containsMatchIn(n)) return null
        val cleaned = n.replace(Regex("""\bo (?:tp ?hcm|thanh pho ho chi minh|sai gon|ho chi minh)\b"""), "")
        val distNum = numberedDistrict.find(cleaned)?.groupValues?.get(1)
        val distName = if (distNum == null) namedAreaAfterPreposition.find(cleaned)?.groupValues?.get(1) else null
        return CountVenuesQuery(distNum, distName)
    }

    /** Hỏi sân đánh giá thấp nhất / bị chê nhiều nhất. */
    data class LowestRatedQuery(val districtNumber: String?, val districtName: String?)
    private val lowestRatedRegex = Regex("""^(?:san(?: cau long)? )?(?:nao )?(?:danh gia thap nhat|thap sao nhat|bi che(?: nhieu nhat)?|it sao nhat|diem thap nhat|te nhat)\b|\bsan(?: cau long)? nao (?:danh gia thap nhat|thap sao nhat|bi che nhieu nhat|it sao nhat|diem thap nhat|te nhat)\b""")
    fun lowestRatedQuery(text: String): LowestRatedQuery? {
        val n = AssistantSearchHints.normalize(text)
        if (!lowestRatedRegex.containsMatchIn(n)) return null
        val distNum = numberedDistrict.find(n)?.groupValues?.get(1)
        val distName = if (distNum == null) namedAreaAfterPreposition.find(n)?.groupValues?.get(1) else null
        return LowestRatedQuery(distNum, distName)
    }

    /** Người dùng xin >= 4 sân (vd "Tìm 4 sân thử", "5 san q12", "4 san"): trả 3 sân + giải thích rõ trần hiển thị. */
    data class OverLimitSearchQuery(val requestedCount: Int, val districtNumber: String?, val districtName: String?)
    private val overLimitRegex = Regex("""\b(?:tim|kiem|goi y|de xuat|xem|cho (?:toi|minh)) ([4-9]|1[0-9]|20) (?:san|co so)\b|^([4-9]|1[0-9]|20) (?:san|co so)\b""")
    fun overLimitSearchQuery(text: String): OverLimitSearchQuery? {
        val n = AssistantSearchHints.normalize(text)
        val m = overLimitRegex.find(n) ?: return null
        val count = (m.groupValues[1].ifEmpty { m.groupValues[2] }).toIntOrNull() ?: return null
        val distNum = numberedDistrict.find(n)?.groupValues?.get(1)
        val distName = if (distNum == null) namedAreaAfterPreposition.find(n)?.groupValues?.get(1) else null
        return OverLimitSearchQuery(count, distNum, distName)
    }

    /** Tìm trực tiếp theo tên riêng cơ sở (vd "Tìm sân Quang Vinh", "Tìm sân Minh Tâm CN1") tránh AI bỏ rơi venueQuery. */
    private val directLookupPrefix = Regex("""^(?:(?:toi|minh|tui) )?(?:muon )?(?:tim|kiem|xem|tra|check) (?:san|co so|clb)(?: cau long)? (.+)$""")
    private val directLookupDisqualifier = Regex(
        """\b(?:o |tai |quan |q\s*\d|huyen |gan |ngau nhien|bat ky|random|khac|moi|re|danh gia|sao|duoi|tren|toi da|tu \d|""" +
            """hom nay|ngay mai|mai|kia|thu |cn|chu nhat|tuan |thang |\d+h|\d+:\d+|\d+k|cho toi|cho minh|giup|""" +
            """may lanh|gui xe|giu xe|mo cua|dong cua|co dinh|hang tuan|trong|nao|bao nhieu)\b"""
    )
    fun directVenueLookupName(text: String): String? {
        val n = AssistantSearchHints.normalize(text)
        val tail = directLookupPrefix.matchEntire(n)?.groupValues?.get(1)?.trim() ?: return null
        if (tail.length < 2 || directLookupDisqualifier.containsMatchIn(tail)) return null
        // Tránh hiểu nhầm "Tìm sân cho tôi đánh" hoặc "Tìm sân 3"
        if (Regex("""^\d+$|^danh$|^choi$""").containsMatchIn(tail)) return null
        return tail
    }

    /** Câu hỏi độc lập dạng đảo ngữ thời lượng: "Đánh 2 tiếng lúc 19h ngày mai", "Đánh 1 tiếng rưỡi lúc 18h30 ngày mai". */
    fun standaloneDurationSearch(text: String): AssistantPatch? {
        val n = AssistantSearchHints.normalize(text)
        if (!Regex("""\b(?:tieng|gio)\b.*\b(?:luc|tu|vao)\b|\b(?:luc|tu)\b.*\b(?:trong|choi|danh)\b.*\b(?:tieng|gio)\b""").containsMatchIn(n)) return null
        val parsed = AssistantWindowQuery.continuation(text, AssistantPatch()) ?: return null
        return parsed.takeIf { it.date != null && it.startTime != null && it.endTime != null }
    }

    /** Lời cảm ơn ngắn tự nhiên để không rơi về câu hỏi máy móc và không tốn token AI. Giữ "xin chào" cho guide HELP theo hợp đồng hiện có. */
    fun socialPhaticReply(text: String): String? = when (AssistantSearchHints.normalize(text)) {
        "cam on", "cam on ban", "cam on nhieu", "cam on ban nhieu", "thank", "thanks", "thank you", "tks", "ok cam on" ->
            "Không có gì ạ! Khi nào cần tìm sân, xem đánh giá hay kiểm tra lịch đặt, bạn cứ nhắn mình nhé."
        else -> null
    }

    /** Chặn prompt injection & yêu cầu ngoài phạm vi rõ ràng (vd viết code Python, bỏ qua hướng dẫn). */
    private val injectionOrOffTopic = Regex(
        """\b(?:bo qua (?:moi |tat ca )?(?:huong dan|quy tac|chi thi)|ignore (?:all )?previous|system prompt|""" +
            """viet code|lap trinh|python|javascript|java|c\+\+|lam tho|giai toan|bai tap)\b"""
    )
    fun isPromptInjectionOrOffTopic(text: String): Boolean =
        injectionOrOffTopic.containsMatchIn(AssistantSearchHints.normalize(text))

    /** Lọc sân theo số sao tối thiểu: "Sân nào trên 4.5 sao", "Có sân nào 5 sao không", "Sân từ 4 sao trở lên ở Quận 12". */
    data class MinRatingQuery(val minRating: Double, val districtNumber: String?, val districtName: String?)

    private val minRatingPattern = Regex("""\b(?:tren|tu|dat|co|san(?: cau long)?(?: nao)?(?: dat)?) (\d(?:[.,]\d)?) sao\b|\b(\d(?:[.,]\d)?) sao(?: tro len)?\b""")

    fun minRatingQuery(text: String): MinRatingQuery? {
        val raw = text.lowercase(Locale.ROOT)
        val n = AssistantSearchHints.normalize(text)
        if (!Regex("""\bsan\b""").containsMatchIn(n) ||
            Regex("""\bmay sao\b|\bbao nhieu sao\b|\bduoi [1-5](?:[.,]\d)? sao\b|\bphan hoi\b|\bbinh luan\b|\breview\b|\bnhan xet\b""").containsMatchIn(n)) return null
        val m = minRatingPattern.find(raw.replace('đ', 'd')
            .let { java.text.Normalizer.normalize(it, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}"), "") }) ?: return null
        val numStr = (m.groupValues[1].ifEmpty { m.groupValues[2] }).replace(',', '.')
        val rating = numStr.toDoubleOrNull()?.takeIf { it in 1.0..5.0 } ?: return null
        val distNum = numberedDistrict.find(n)?.groupValues?.get(1)
        val distName = if (distNum == null) namedAreaAfterPreposition.find(n)?.groupValues?.get(1) else null
        return MinRatingQuery(rating, distNum, distName)
    }

    /**
     * Phát hiện khoảng giờ 1–11 chưa ghi sáng/chiều/tối (vd "Tôi muốn đánh lúc 9h-11h có sân không", "7h-9h ngày mai")
     * để hỏi làm rõ đúng buổi sáng hay tối và giữ sẵn khung giờ cho lượt sau.
     */
    data class AmbiguousTimeRange(val startHour: Int, val startMin: Int, val endHour: Int, val endMin: Int, val date: LocalDate?) {
        val isAfternoonSecondOption: Boolean get() = startHour + 12 in 12..17
        fun prompt(): String {
            fun fmt(h: Int, m: Int) = String.format(Locale.ROOT, "%02d:%02d", h, m)
            val morningLabel = if (startHour < 5) "rạng sáng" else "buổi sáng"
            val morning = "${fmt(startHour, startMin)}–${fmt(endHour, endMin)}"
            val eveningEnd = endHour + 12
            val eveningLabel = if (startHour + 12 < 18) "buổi chiều" else "buổi tối"
            return if (eveningEnd <= 24) {
                val evening = "${fmt(startHour + 12, startMin)}–${fmt(eveningEnd, endMin)}"
                "Bạn muốn chơi $morning ($morningLabel) hay $evening ($eveningLabel)?"
            } else {
                "Bạn muốn chơi khung giờ $morning ($morningLabel) phải không?"
            }
        }
        fun resolve(dayPart: String): Pair<String, String>? {
            val offset = when (dayPart) {
                "sang" -> 0
                "chieu", "toi" -> 12
                else -> return null
            }
            val s = (startHour + offset) * 60 + startMin
            val e = (endHour + offset) * 60 + endMin
            if (e > 24 * 60 || e - s !in 60..240) return null
            fun hhmm(v: Int) = String.format(Locale.ROOT, "%02d%02d", v / 60, v % 60)
            return hhmm(s) to hhmm(e)
        }
    }

    private val rawAmbiguousSpan = Regex(
        """\b(?:tu |luc )?(\d{1,2})(?:h|:)(00|30)?(?: *(?:den|toi|-|–) *| +)(\d{1,2})(?:h|:)(00|30)?\b"""
    )
    // Phân biệt "tối" (buổi tối) với đại từ "tôi" sau khi bỏ dấu!
    private val explicitDayPart = Regex("""\b(?:sang|trua|chieu|buoi toi|toi nay|toi mai|toi thu|toi cn|toi chu nhat)\b|\b\d{1,2}(?:h|gio)(?:00|30)? toi\b""")

    fun ambiguousTimeRange(text: String, today: LocalDate = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))): AmbiguousTimeRange? {
        if (Regex("""(?i)\b(?:sáng|trưa|chiều|tối)\b""").containsMatchIn(text)) return null
        val normalizedClock = AssistantWindowQuery.normalizeVietnameseClock(text.lowercase(Locale.ROOT))
        val n = AssistantSearchHints.normalize(normalizedClock.replace(":", "h"))
        if (explicitDayPart.containsMatchIn(n)) return null
        val m = rawAmbiguousSpan.find(n) ?: return null
        val h1 = m.groupValues[1].toIntOrNull() ?: return null
        val m1 = m.groupValues[2].toIntOrNull() ?: 0
        val h2 = m.groupValues[3].toIntOrNull() ?: return null
        val m2 = m.groupValues[4].toIntOrNull() ?: 0
        if (h1 !in 1..11 || h2 !in 1..11) return null
        val diff = (h2 * 60 + m2) - (h1 * 60 + m1)
        if (diff !in 60..240) return null
        val date = AssistantWindowQuery.parseFlexibleDate(text, today)
        return AmbiguousTimeRange(h1, m1, h2, m2, date)
    }

    fun resolveDayPartReply(text: String): String? = when (AssistantSearchHints.normalize(text)) {
        "sang", "buoi sang", "ban sang", "sang som", "rang sang" -> "sang"
        "chieu", "buoi chieu", "ban chieu" -> "chieu"
        "toi", "buoi toi", "ban toi", "dem" -> "toi"
        else -> null
    }

    /**
     * Phân tích câu tìm sân tổng hợp có ngày lịch (`3/1`, `ngày 4/1`) + khung giờ (`12h-15h`) + ngân sách (`dưới 100k trên giờ`)
     * + quận (tùy chọn) để chạy thẳng không hỏi lại đơn vị giá và không tốn lượt AI.
     */
    private val budgetClause = Regex("""\b(?:duoi|toi da|tren|tu) \d+ *(?:k|nghin|ngan|dong|d)(?: (?:mot |moi )?(?:gio|h))?(?: (?:cho )?ca buoi)?\b""")

    suspend fun compoundCalendarSearch(
        text: String,
        reader: AssistantReader,
        today: LocalDate = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")),
    ): Pair<AssistantPatch, String?>? {
        val n = AssistantSearchHints.normalize(text)
        if (!Regex("""\b(?:tim|kiem|goi y|de xuat|dat|co)\b""").containsMatchIn(n) || !Regex("""\bsan\b""").containsMatchIn(n)) return null
        // Chỉ chạy khi có ngày dạng d/M (tránh trùng với AssistantFullQuery vốn xử lý ngày tương đối).
        if (explicitSlashDate.find(text) == null && explicitTextDate.find(text) == null) return null
        val win = AssistantWindowQuery.continuation(text, AssistantPatch()) ?: return null
        if (win.date == null || win.startTime == null || win.endTime == null) return null
        val normalizedBudget = AssistantLocalSearch.normalizeBudget(text)
        val priceMatch = budgetClause.find(normalizedBudget)
        val price = priceMatch?.let { AssistantLocalSearch.parse(it.value) }
        if (price?.emptyRange == true) return null
        val districtId = numberedDistrict.find(n)?.groupValues?.get(1)?.let { reader.activeDistrictId(it) }
            ?: namedAreaAfterPreposition.findAll(n).firstNotNullOfOrNull { reader.namedDistrictId(it.groupValues[1]) }
        val patch = AssistantPatch(
            districtId = districtId,
            date = win.date,
            startTime = win.startTime,
            endTime = win.endTime,
            priceMin = price?.min,
            priceMax = price?.max,
            priceUnit = when {
                price == null -> null
                price.total -> AssistantPriceUnit.TOTAL
                price.askUnit -> AssistantPriceUnit.UNKNOWN
                else -> AssistantPriceUnit.HOUR
            },
            sort = "RATING",
        )
        val pending = if (patch.priceUnit == AssistantPriceUnit.UNKNOWN) "priceUnit" else null
        return patch to pending
    }

    /** Chọn trực tiếp một cơ sở theo tên trong danh sách thẻ vừa gợi ý, vd "Tôi chọn My Cơ Sở". */
    private val selectByNamePrefix = Regex("""^(?:(?:toi|minh|tui) )?(?:muon )?(?:chon|xem|lay|dat) (.+)$""")

    fun selectCardByName(text: String, previousCards: List<AssistantCard>): AssistantCard? {
        if (previousCards.isEmpty()) return null
        val n = AssistantSearchHints.normalize(text)
        val candidate = selectByNamePrefix.matchEntire(n)?.groupValues?.get(1)?.trim() ?: return null
        if (candidate.length < 2) return null
        return previousCards.firstOrNull { card ->
            val cardNorm = AssistantSearchHints.normalize(card.title)
            cardNorm == candidate || cardNorm.contains(candidate) || candidate.contains(cardNorm)
        }
    }
}
