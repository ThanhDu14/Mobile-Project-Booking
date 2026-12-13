package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind

class GuideAssistantUseCase(private val catalog: AssistantGuideCatalog) {
    fun forText(text: String): AssistantPresentation? = catalog.match(text)?.let(::render)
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
