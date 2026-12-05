package com.example.booking_app.feature.assistant.data

import com.example.booking_app.core.network.FunctionErrors
import com.example.booking_app.core.network.FunctionHttpException
import com.example.booking_app.feature.assistant.domain.*
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*

fun interface AssistantTransport { suspend fun exchange(body: JsonObject): String }

/** Auth refresh is the only transport retry; FunctionErrors receives a bounded error body. */
class SupabaseAssistantTransport @Inject constructor(
    private val supabase: SupabaseClient,
    private val errors: FunctionErrors,
) : AssistantTransport {
    override suspend fun exchange(body: JsonObject): String = errors.invokeWithAuthRetry {
        try { supabase.functions.invoke("ai-search-parse", body = body).bodyAsText() }
        catch (e: RestException) {
            val raw = runCatching { e.response.bodyAsText() }.getOrNull()
            val code = assistantErrorCode(raw) ?: "SERVICE_UNAVAILABLE"
            val safe = buildJsonObject { putJsonObject("error") { put("code", code) } }.toString()
            if (e.statusCode == 401 || e.statusCode == 403) throw FunctionHttpException(e.statusCode, safe)
            safe
        }
    }
}

private val errorCodes = setOf("INVALID_INPUT", "UNAUTHENTICATED", "ACCOUNT_LOCKED", "ACCOUNT_DELETING", "NOT_INITIALIZED",
    "REQUEST_CONFLICT", "OFF_TOPIC_LOCKED", "RATE_LIMITED", "DAILY_TURN_LIMIT", "TOKEN_BUDGET_LIMIT", "REQUEST_LEDGER_LIMIT",
    "MODEL_UNAVAILABLE", "SERVICE_BUDGET_LIMIT", "MODEL_TIMEOUT", "INVALID_MODEL_RESULT", "MODEL_CAPABILITY_CHANGED", "SERVICE_UNAVAILABLE")
private fun assistantErrorCode(raw: String?): String? = runCatching {
    val root = Json.parseToJsonElement(raw ?: return null).jsonObject
    if (root["error"] == null) return null
    root["error"]?.jsonObject?.get("code")?.jsonPrimitive?.content?.takeIf { it in errorCodes } ?: "SERVICE_UNAVAILABLE"
}.getOrDefault("SERVICE_UNAVAILABLE")

class SupabaseAssistantApi @Inject constructor(private val transport: AssistantTransport) : AssistantApi {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }
    private suspend fun call(body: JsonObject): AssistantReply {
        val raw = transport.exchange(body)
        assistantErrorCode(raw)?.let { if (com.example.booking_app.BuildConfig.DEBUG) android.util.Log.w("DuBai", "server result: $it"); throw AssistantFailure(it) }
        return try { json.decodeFromString<AssistantReply>(raw) }
        catch (e: Exception) { if (com.example.booking_app.BuildConfig.DEBUG) android.util.Log.w("DuBai", "reply decoding: ${e.javaClass.simpleName}"); throw AssistantFailure("INVALID_MODEL_RESULT") }
    }
    override suspend fun parse(request: AssistantRequest): AssistantReply = withTimeout(15_000) {
        require(AssistantInput.valid(request.text) && request.recentTaskMessages.isEmpty())
        var reply = call(json.encodeToJsonElement(request).jsonObject)
        checkCorrelation(request, reply)
        // A poll only checks the original request; it never resends text or dispatches generation.
        repeat(3) {
            if (reply.status != "PENDING") return@withTimeout reply
            delay(1_000)
            reply = call(buildJsonObject { put("action", "ASSISTANT_USAGE"); put("requestId", request.requestId) })
            checkCorrelation(request, reply)
        }
        reply
    }
    override suspend fun usage(requestId: String?): AssistantUsage = withTimeout(15_000) {
        call(buildJsonObject { put("action", "ASSISTANT_USAGE"); requestId?.let { put("requestId", it) } }).usage
    }
    private fun checkCorrelation(request: AssistantRequest, reply: AssistantReply) {
        if (reply.requestId != request.requestId || reply.conversationId != request.conversationId || reply.contextRevision != request.contextRevision)
            throw AssistantFailure("REQUEST_CONFLICT")
    }
}
