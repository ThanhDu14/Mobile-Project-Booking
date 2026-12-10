package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantMode

interface AssistantApi {
    suspend fun parse(request: AssistantRequest): AssistantReply
    suspend fun usage(requestId: String? = null): AssistantUsage
    suspend fun lookup(request: AssistantOperationsRequest): AssistantOperationsReply
    suspend fun authorize(action: AssistantAction): Boolean
}
interface AssistantHistory {
    suspend fun load(uid: String, mode: AssistantMode = AssistantMode.PLAYER): List<AssistantMessage>
    suspend fun append(correlation: AssistantCorrelation, message: AssistantMessage): Boolean
    suspend fun clear(uid: String, mode: AssistantMode = AssistantMode.PLAYER)
}
interface AssistantReader {
    suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions = AssistantSearchOptions()): AssistantPresentation
    suspend fun myBookings(period: String?): AssistantPresentation
    suspend fun validateAction(action: AssistantAction): Boolean
}

fun interface AssistantGuideProvider { suspend fun catalog(): AssistantGuideCatalog }
