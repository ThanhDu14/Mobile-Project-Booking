package com.example.booking_app.feature.assistant.data

import com.example.booking_app.core.assistant.AssistantMode
import com.example.booking_app.feature.assistant.domain.AssistantMessage
import kotlinx.serialization.Serializable
import java.security.MessageDigest

internal fun accountHash(uid: String): String = MessageDigest.getInstance("SHA-256")
    .digest(uid.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

// Player keeps the file/key identity used by earlier installs.
internal fun historyIdentity(uid: String, mode: AssistantMode) =
    if (mode == AssistantMode.PLAYER) uid else "${mode.name}\u0000$uid"

@Serializable
internal data class AssistantHistoryEnvelope(
    val schemaVersion: Int = 1,
    val ownerUidHash: String,
    val messages: List<AssistantMessage>,
)

/** Leaf IO port. Callers must hold the shared account operation gate. */
interface AssistantHistoryDisk {
    suspend fun read(uid: String, mode: AssistantMode = AssistantMode.PLAYER): String?
    suspend fun write(uid: String, text: String, mode: AssistantMode = AssistantMode.PLAYER)
    suspend fun delete(uid: String, mode: AssistantMode = AssistantMode.PLAYER)
}
