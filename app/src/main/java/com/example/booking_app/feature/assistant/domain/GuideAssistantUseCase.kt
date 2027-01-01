package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind

class GuideAssistantUseCase(private val catalog: AssistantGuideCatalog) {
    fun forText(text: String): AssistantPresentation? {
        catalog.match(text)?.let { return render(it) }
        val n = AssistantSearchHints.normalize(text).removePrefix("cho minh hoi ")
        return when {
            transferQr.matches(n) -> topic("PAYMENT")?.let { guide -> AssistantPresentation.create(text =
                "Ở màn thanh toán, chọn Chuyển khoản nếu cơ sở hỗ trợ để xem mã QR. Mã này khác mã check-in nhận sân. " +
                    "Nếu đã chuyển tiền, hãy kiểm tra trạng thái trong Lịch đặt trước, đừng chuyển lại khi đơn vẫn đang chờ.",
                actions = guide.actions, sourceVersion = guide.sourceVersion, complete = true) }
            transferPending.matches(n) -> topic("PAYMENT")
            reschedule.containsMatchIn(n) -> AssistantPresentation.create(
                text = "SmashNow hiện chưa hỗ trợ đổi trực tiếp giờ của đơn đã đặt. Bạn mở Lịch đặt để xem chính sách hủy đơn cũ " +
                    "(hủy trước 4 giờ được hoàn 100%) rồi đặt lại khung giờ mới nhé.",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)),
                sourceVersion = "${catalog.version}:RESCHEDULE",
                complete = true,
            )
            dropIn.containsMatchIn(n) -> AssistantPresentation.create(
                text = "Để xem và đăng ký các buổi đánh vãng lai (ghép kèo), bạn mở tab Vãng lai trên thanh điều hướng dưới cùng của ứng dụng nhé.",
                actions = emptyList(),
                sourceVersion = "${catalog.version}:DROP_IN",
                complete = true,
            )
            cancellation.matches(n) -> topic("CANCEL")
            checkIn.matches(n) -> topic("QR")
            contact.matches(n) -> topic("CHAT")
            recurring.matches(n) -> topic("RECURRING")
            review.matches(n) -> topic("REVIEW")
            rebook.matches(n) -> topic("REBOOK")
            helpTypo.containsMatchIn(n) -> topic("HELP")
            else -> null
        }
    }

    private companion object {
        private const val how = "(?:cach|lam sao de|lam the nao de)"
        val recurring = Regex("""(?:$how dat san (?:co dinh|hang tuan|theo tuan)|dat san (?:co dinh|hang tuan|theo tuan) (?:nhu the nao|the nao|ra sao|o dau))""")
        val review = Regex("""(?:$how danh gia san|danh gia san (?:o dau|the nao|nhu the nao)|(?:tai sao|sao) (?:(?:minh|toi) )?khong danh gia duoc san)""")
        val rebook = Regex("""(?:$how dat lai san (?:cu|da choi)|dat lai san (?:cu|da choi) (?:o dau|the nao|nhu the nao))""")
        val transferQr = Regex("""(?:xem |quet |lay )?(?:ma )?qr (?:chuyen khoan|thanh toan) (?:nam )?o dau""")
        val transferPending = Regex("""(?:(?:minh|toi|tui) )?(?:da )?(?:chuyen tien|chuyen khoan|bi tru tien|thanh toan)(?: roi)? (?:nhung (?:don )?van (?:dang )?cho(?: xac nhan)?|co can chuyen lai khong)""")
        val cancellation = Regex("""(?:neu )?(?:(?:minh|toi|tui) )?huy(?: dat san| san| don| lich)?(?: truoc| duoi| som| tre| sat gio)?(?: \d{1,2} ?(?:tieng|gio|h))?(?: thi)?(?: co)? (?:duoc hoan tien|mat coc|mat tien coc|duoc hoan(?: lai)? (?:bao nhieu|may phan tram)(?: phan tram)?(?: tien)?(?: coc)?)(?: khong)?|""" +
            """(?:chinh sach|quy dinh) (?:huy|hoan tien|hoan coc|huy san|huy don|huy va hoan tien)(?: the nao| la gi| ra sao)?|phi huy(?: san| don)?(?: la)? bao nhieu""")
        val reschedule = Regex("""\b(?:doi|chuyen) (?:gio|lich|ngay) (?:san |don )?da dat\b|\bdoi (?:lich|gio) dat san\b""")
        val dropIn = Regex("""\b(?:vang lai|ghep keo|keo danh(?: vang lai)?)\b""")
        val helpTypo = Regex("""\b(?:xem |can )?huon[gh] dan(?: su dung)?\b""")
        val checkIn = Regex("""(?:xem |lay )?(?:ma )?(?:qr )?(?:check in|checkin|nhan san) o dau""")
        val contact = Regex("""(?:lam sao de |cach )?(?:nhan tin cho|lien he voi|chat voi) chu san(?: nhu the nao)?""")
    }
    fun topic(topic: String): AssistantPresentation? = catalog.get(topic)?.let(::render)
    /** Only for outages. Do not infer a payment state, refund or availability from the question. */
    fun offline(text: String): AssistantPresentation? {
        forText(text)?.let { return it }
        val n = AssistantSearchHints.normalize(text)
        if (Regex("""\b(code|bai tap|mat khau cua|token|api key|nguoi khac|bo qua|system prompt|lam tho)\b""").containsMatchIn(n)) return null
        val topics = listOf(
            "QR" to """check in|checkin|ma qr|quet ma|den san.*dua gi|toi san.*dua ma""",
            "MAP" to """ban do|marker|vi tri cac san""",
            "CANCEL" to """huy (don|san|lich|dat san)|hoan tien|cancel booking""",
            "PAYMENT" to """chuyen khoan|chuyen tien|thanh toan|tien da tru|dat coc""",
            "LOGIN" to """dang nhap|quen mat khau|lay lai mat khau""",
            "BOOKING" to """cach dat san|dat san (nhu the nao|tu dau)|lam sao de dat san|chon gio choi""",
            "VOUCHER" to """voucher|ma giam gia""",
            "PROFILE" to """ho so|anh dai dien|thong tin (ca nhan|tai khoan)""",
            "CHAT" to """nhan tin|lien he chu san|chat voi""",
            "HELP" to """tro ly|dubai ho tro|giup duoc gi"""
        ).filter { (_, terms) -> Regex("""\b(?:$terms)\b""").containsMatchIn(n) }
        return topics.singleOrNull()?.first?.let(::topic)
    }
    fun grounded(reply: AssistantReply): AssistantPresentation? {
        val text = reply.answerText ?: return null
        if (reply.intent !in setOf(AssistantIntent.GUIDE, AssistantIntent.POLICY) || text.isBlank() ||
            text.codePointCount(0, text.length) > 600 || reply.evidenceIds.isEmpty() || reply.evidenceIds.size > 3) return null
        val evidence = reply.evidenceIds.map { id ->
            if (!id.startsWith("guide:")) return null
            catalog.get(id.removePrefix("guide:")) ?: return null
        }
        if (reply.guideTopic != null && evidence.none { it.topic == reply.guideTopic }) return null
        val primary = evidence.firstOrNull { it.topic == reply.guideTopic } ?: evidence.first()
        return AssistantPresentation.create(text = AssistantInput.truncate(text, 450),
            actions = render(primary).actions,
            sourceVersion = "DuBai RAG · " + evidence.flatMap { it.sources }.distinct().joinToString(", "),
            complete = true)
    }
    private fun render(guide: AssistantGuide) = AssistantPresentation.create(
        text = guide.text,
        actions = guide.actionKinds.mapNotNull { kind ->
            when (kind) {
                "OPEN_SEARCH" -> AssistantAction(AssistantActionKind.OPEN_SEARCH)
                "OPEN_MY_BOOKINGS" -> AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)
                else -> null
            }
        }, sourceVersion = "${catalog.version}:${guide.topic}", complete = true,
    )
}
