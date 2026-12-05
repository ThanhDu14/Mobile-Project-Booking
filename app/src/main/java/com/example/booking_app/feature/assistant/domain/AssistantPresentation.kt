package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.assistant.AssistantAction
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** App-owned actions/domain data and server-validated RAG prose. Model output never supplies navigation destinations. */
class AssistantPresentation private constructor(
    val text: String, val cards: List<AssistantCard>, val actions: List<AssistantAction>,
    val checkedAtMillis: Long?, val sourceVersion: String, val complete: Boolean,
) {
    companion object {
        fun create(text: String, cards: List<AssistantCard> = emptyList(), actions: List<AssistantAction> = emptyList(),
                   checkedAtMillis: Long? = null, sourceVersion: String, complete: Boolean = false) = AssistantPresentation(
            AssistantInput.truncate(AssistantInput.redactContacts(text), 600),
            cards.take(5).map { it.copy(title = AssistantInput.truncate(AssistantInput.redactContacts(it.title), 120), detail = AssistantInput.truncate(AssistantInput.redactContacts(it.detail), 600)) },
            actions.take(3), checkedAtMillis, sourceVersion, complete,
        )
    }
}
object AssistantDisplay {
    fun money(value: Long): String = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")).format(value) + " đ"
    fun time(millis: Long): String = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("vi-VN"))
        .withZone(ZoneId.of("Asia/Ho_Chi_Minh")).format(Instant.ofEpochMilli(millis))
}

data class AssistantGuide(val topic: String, val text: String, val examples: List<String>, val actionKinds: List<String>, val sources: List<String>)
interface AssistantGuideCatalog {
    val version: String
    fun get(topic: String): AssistantGuide?
    fun match(text: String): AssistantGuide?
}
