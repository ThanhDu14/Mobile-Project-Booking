package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind

class GuideAssistantUseCase(private val catalog: AssistantGuideCatalog) {
    fun forText(text: String): AssistantPresentation? = catalog.match(text)?.let(::render)
    fun topic(topic: String): AssistantPresentation? = catalog.get(topic)?.let(::render)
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
