package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.assistant.AssistantActionKind
import java.text.Normalizer

/** Only exact, reviewed navigation phrases. No extraction of venue/order IDs or business facts. */
object AssistantLocalCommands {
    fun action(text: String): AssistantActionKind? {
        val n = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
            .replace('đ', 'd').replace(Regex("[^a-z0-9]+"), " ").trim()
        return when (n) {
            "tim san", "mo tim san", "toi muon tim san" -> AssistantActionKind.OPEN_SEARCH
            "toi da dat nhung san nao", "toi da dat san nao", "toi dat san nao", "minh da dat san nao", "minh dat san nao", "minh da dat nhung san nao", "toi da dat bao nhieu san", "xem don cua minh", "lich dat", "lich dat cua toi", "xem lich dat", "xem don da dat", "toi da dat san nao roi", "toi dat san nao roi", "mo lich dat san cua toi", "mo lich dat" -> AssistantActionKind.OPEN_MY_BOOKINGS
            else -> null
        }
    }

    fun isBookingConfirmationRequest(text: String): Boolean {
        val n = AssistantSearchHints.normalize(text)
        return Regex(
            """^(?:(?:toi|minh|tui) )?(?:muon )?(?:dat|chot)(?: giup| ho)? (?:(?:san|cho|keo) (?:nay|do)(?: (?:cho|giup|ho) (?:toi|minh|tui))?|(?:cho|giup|ho) (?:toi|minh|tui)|(?:san|cho) (?:cho|giup|ho) (?:toi|minh|tui))$|^(?:dat|chot|thanh toan) (?:luon|ngay|ho toi|cho toi|giup toi)$"""
        ).matches(n)
    }
}
