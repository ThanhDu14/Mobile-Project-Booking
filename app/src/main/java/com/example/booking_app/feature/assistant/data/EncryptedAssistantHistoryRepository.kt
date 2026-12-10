package com.example.booking_app.feature.assistant.data

import com.example.booking_app.core.assistant.AssistantMode
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.feature.assistant.domain.*
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

@Singleton
class EncryptedAssistantHistoryRepository @Inject constructor(
    private val disk: AssistantHistoryDisk,
    private val operations: AssistantHistoryOperationCoordinator,
    private val session: SessionManager,
) : AssistantHistory {
    private val json = Json { encodeDefaults = true }

    private suspend fun read(uid: String, mode: AssistantMode): List<AssistantMessage> {
        val raw = disk.read(uid, mode) ?: return emptyList()
        return try {
            check(raw.length <= 2_000_000)
            val envelope = json.decodeFromString<AssistantHistoryEnvelope>(raw)
            check(envelope.schemaVersion == 1 && envelope.ownerUidHash == accountHash(historyIdentity(uid, mode)))
            check(envelope.messages.size <= 50)
            envelope.messages.map(::sanitize)
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { throw IOException("ASSISTANT_HISTORY_UNREADABLE") }
    }
    override suspend fun load(uid: String, mode: AssistantMode): List<AssistantMessage> = operations.load(uid, mode) {
        if (session.currentUid() != uid) emptyList() else read(uid, mode).takeIf { session.currentUid() == uid }.orEmpty()
    }.orEmpty()

    override suspend fun append(correlation: AssistantCorrelation, message: AssistantMessage): Boolean =
        operations.ifCurrent(correlation) {
            if (session.currentUid() != correlation.uid || message.conversationId != correlation.conversationId) return@ifCurrent false
            val saved = read(correlation.uid, correlation.mode)
            if (session.currentUid() != correlation.uid) return@ifCurrent false
            val messages = (saved.filterNot { it.id == message.id } + sanitize(message)).takeLast(50)
            val ownerHash = accountHash(historyIdentity(correlation.uid, correlation.mode))
            disk.write(correlation.uid, json.encodeToString(AssistantHistoryEnvelope(ownerUidHash = ownerHash, messages = messages)), correlation.mode)
            session.currentUid() == correlation.uid
        } == true

    override suspend fun clear(uid: String, mode: AssistantMode) = operations.clear(uid, mode) { disk.delete(uid, mode) }

    private fun sanitize(message: AssistantMessage) = message.copy(
        text = AssistantInput.truncate(if (message.fromUser) AssistantInput.redact(message.text) else AssistantInput.redactContacts(message.text), if (message.fromUser) 1000 else 600),
        cards = message.cards.take(5).map { it.copy(title = AssistantInput.truncate(AssistantInput.redactContacts(it.title), 120), detail = AssistantInput.truncate(AssistantInput.redactContacts(it.detail), 600)) },
        actions = message.actions.take(3),
    )
}
