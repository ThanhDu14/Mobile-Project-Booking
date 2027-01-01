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
            ownerOnboarding.containsMatchIn(n) -> AssistantPresentation.create(
                text = "Để đăng ký làm chủ sân, bạn mở Tài khoản → Hồ sơ chủ sân, điền thông tin cơ sở, tải ảnh sân/giấy tờ và gửi duyệt. " +
                    "Hồ sơ sẽ do Admin kiểm tra và duyệt thủ công; bạn theo dõi trạng thái ngay tại mục Hồ sơ chủ sân.",
                actions = emptyList(),
                sourceVersion = "${catalog.version}:OWNER_ONBOARDING",
                complete = true,
            )
            deleteAccount.containsMatchIn(n) -> AssistantPresentation.create(
                text = "Để xóa tài khoản, bạn mở mục Tài khoản, cuộn xuống phần Xóa tài khoản và xác nhận theo hướng dẫn. " +
                    "Thao tác này sẽ xóa dữ liệu cá nhân theo quy định và không thể hoàn tác.",
                actions = emptyList(),
                sourceVersion = "${catalog.version}:DELETE_ACCOUNT",
                complete = true,
            )
            authMethods.containsMatchIn(n) -> AssistantPresentation.create(
                text = "SmashNow hỗ trợ đăng nhập bằng Email/mật khẩu, tài khoản Google và OTP số điện thoại. " +
                    "Bạn mở mục Tài khoản để chọn phương thức phù hợp; không gửi mật khẩu hay mã OTP vào khung chat này.",
                actions = emptyList(),
                sourceVersion = "${catalog.version}:AUTH_METHODS",
                complete = true,
            )
            paymentOptions.containsMatchIn(n) -> AssistantPresentation.create(
                text = "Tùy cơ sở hỗ trợ, khi đặt sân bạn có thể chọn trả tại sân, đặt cọc 30% qua chuyển khoản VietQR, hoặc thanh toán đủ 100% qua chuyển khoản. " +
                    "Màn hình thanh toán sẽ hiển thị rõ các lựa chọn khả dụng của cơ sở đó.",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
                sourceVersion = "${catalog.version}:PAYMENT_OPTIONS",
                complete = true,
            )
            holdDuration.containsMatchIn(n) -> AssistantPresentation.create(
                text = "Khi bạn chọn khung giờ và chuyển sang bước thanh toán, hệ thống sẽ tạm giữ chỗ trong 5 phút để tránh trùng lịch. " +
                    "Nếu quá 5 phút chưa hoàn tất xác nhận, chỗ sẽ tự động được nhả lại.",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
                sourceVersion = "${catalog.version}:HOLD_DURATION",
                complete = true,
            )
            multiCourt.containsMatchIn(n) -> AssistantPresentation.create(
                text = "Có, bạn có thể chọn nhiều sân con hoặc nhiều khung giờ (mỗi sân con từ 1 đến 4 giờ liên tục) ngay trên lưới chọn giờ của cơ sở rồi xác nhận trong cùng một đơn.",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
                sourceVersion = "${catalog.version}:MULTI_COURT",
                complete = true,
            )
            favorites.containsMatchIn(n) -> AssistantPresentation.create(
                text = "Để xem danh sách sân yêu thích, bạn mở mục Yêu thích (hoặc bấm biểu tượng trái tim trên thẻ/chi tiết cơ sở để lưu sân lại).",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
                sourceVersion = "${catalog.version}:FAVORITE",
                complete = true,
            )
            community.containsMatchIn(n) -> AssistantPresentation.create(
                text = "Để tham gia các nhóm cầu lông, bạn mở tab Cộng đồng ở thanh điều hướng dưới cùng, chọn nhóm theo khu vực/trình độ rồi bấm Tham gia để trò chuyện cùng mọi người.",
                actions = emptyList(),
                sourceVersion = "${catalog.version}:COMMUNITY",
                complete = true,
            )
            notifications.containsMatchIn(n) -> AssistantPresentation.create(
                text = "Để bật hoặc tắt từng loại thông báo (nhắc lịch, cập nhật đơn, tin nhắn...), bạn mở mục Tài khoản → Cài đặt thông báo.",
                actions = emptyList(),
                sourceVersion = "${catalog.version}:NOTIFICATION",
                complete = true,
            )
            reschedule.containsMatchIn(n) -> AssistantPresentation.create(
                text = "SmashNow hiện chưa hỗ trợ đổi trực tiếp giờ của đơn đã đặt. Bạn mở Lịch đặt để xem chính sách hủy đơn cũ " +
                    "(hủy trước 4 giờ được hoàn 100%) rồi đặt lại khung giờ mới nhé.",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)),
                sourceVersion = "${catalog.version}:RESCHEDULE",
                complete = true,
            )
            dropIn.containsMatchIn(n) -> AssistantPresentation.create(
                text = "Để xem và đăng ký các buổi đánh vãng lai (ghép kèo), bạn mở tab Vãng lai trên thanh điều hướng dưới cùng. " +
                    "Nếu buổi đã đủ người, bạn vẫn có thể bấm Đăng ký hàng chờ để nhận suất tự động khi có người hủy.",
                actions = emptyList(),
                sourceVersion = "${catalog.version}:DROP_IN",
                complete = true,
            )
            englishBookingCancel.containsMatchIn(n) -> AssistantPresentation.create(
                text = "To book a court in SmashNow, open Tìm sân, pick a venue, select your date/court/time slot (1–4 hours), and confirm payment. " +
                    "To cancel, open Lịch đặt → select the booking → Hủy đặt sân (100% refund if cancelled at least 4 hours before play).",
                actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)),
                sourceVersion = "${catalog.version}:EN_HELP",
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
        val ownerOnboarding = Regex("""\b(?:dang ky lam chu san|muon lam chu san|duyet ho so chu san|tro thanh chu san)\b""")
        val deleteAccount = Regex("""\b(?:xoa tai khoan|huy tai khoan)\b""")
        val authMethods = Regex("""\bdang nhap\b.*\b(?:google|so dien thoai|otp)\b|\b(?:google|so dien thoai|otp)\b.*\bdang nhap\b""")
        val paymentOptions = Regex("""\b(?:phai dat coc|dat coc truoc|tra tai san duoc|thanh toan tai san|coc bao nhieu)\b""")
        val holdDuration = Regex("""\bgiu cho\b.*\b(?:bao nhieu phut|may phut|bao lau|bi huy)\b|\bhet han giu cho\b""")
        val multiCourt = Regex("""\bdat cung luc (?:nhieu|[2-9]|hai|ba) san\b|\bdat nhieu san con\b|\bdat 2 san con\b""")
        val favorites = Regex("""\b(?:san yeu thich|danh sach yeu thich|xem san da thich)\b""")
        val community = Regex("""\b(?:nhom cong dong|cong dong cau long|tham gia nhom)\b""")
        val notifications = Regex("""\b(?:tat thong bao|bat thong bao|cai dat thong bao|thong bao nhac lich)\b""")
        val englishBookingCancel = Regex("""\b(?:how to book|book a (?:badminton )?court|cancel booking)\b""")
        val cancellation = Regex("""(?:neu )?(?:(?:minh|toi|tui) )?huy(?: dat san| san| don| lich)?(?: truoc| duoi| som| tre| sat gio)?(?: \d{1,2} ?(?:tieng|gio|h))?(?: thi)?(?: co)? (?:duoc hoan tien|mat coc|mat tien coc|duoc hoan(?: lai)? (?:bao nhieu|may phan tram)(?: phan tram)?(?: tien)?(?: coc)?)(?: khong)?|""" +
            """(?:chinh sach|quy dinh) (?:huy|hoan tien|hoan coc|huy san|huy don|huy va hoan tien)(?: the nao| la gi| ra sao)?|phi huy(?: san| don)?(?: la)? bao nhieu""")
        val reschedule = Regex("""\b(?:doi|chuyen) (?:gio|lich|ngay) (?:san |don )?da dat\b|\bdoi (?:lich|gio) dat san\b""")
        val dropIn = Regex("""\b(?:vang lai|ghep keo|keo danh(?: vang lai)?|hang cho vang lai)\b""")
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
