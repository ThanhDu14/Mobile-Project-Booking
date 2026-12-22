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
        try { supabase.functions.invoke("ai-search-parse", body = body, headers = io.ktor.http.headersOf("X-Assistant-Version", "2")).bodyAsText() }
        catch (e: RestException) {
            val raw = runCatching { e.response.bodyAsText() }.getOrNull()
            val failure = assistantFailure(raw) ?: AssistantFailure("SERVICE_UNAVAILABLE")
            val safe = buildJsonObject { putJsonObject("error") { put("code", failure.code) } }.toString()
            if (e.statusCode == 401 || e.statusCode == 403) throw FunctionHttpException(e.statusCode, safe)
            buildJsonObject {
                putJsonObject("error") {
                    put("code", failure.code)
                    failure.source?.let { put("source", it) }
                    failure.reason?.let { put("reason", it) }
                    failure.supportId?.let { put("supportId", it) }
                    failure.retryAfterSeconds?.let { put("retryAfterSeconds", it) }
                }
            }.toString()
        }
    }
}

private val errorCodes = setOf("INVALID_INPUT", "UNAUTHENTICATED", "ACCOUNT_LOCKED", "ACCOUNT_DELETING", "NOT_INITIALIZED",
    "REQUEST_CONFLICT", "OFF_TOPIC_LOCKED", "RATE_LIMITED", "DAILY_TURN_LIMIT", "TOKEN_BUDGET_LIMIT", "REQUEST_LEDGER_LIMIT",
    "MODEL_UNAVAILABLE", "SERVICE_BUDGET_LIMIT", "MODEL_TIMEOUT", "INVALID_MODEL_RESULT", "MODEL_CAPABILITY_CHANGED", "SERVICE_UNAVAILABLE")
private val reasons = setOf("AUTH_REQUIRED", "PERSONAL_LIMIT", "SERVICE_LIMIT", "BUSY", "UNAVAILABLE", "TIMEOUT", "UNKNOWN")
private val sources = setOf("GENERATED", "FIXED", "CACHE", "REPLAY")
private fun String?.safeId() = this?.takeIf { it.length == 36 && runCatching { java.util.UUID.fromString(it).let { uuid -> uuid.version() == 4 && uuid.variant() == 2 && uuid.toString() == it } }.getOrDefault(false) }
private fun assistantFailure(raw: String?): AssistantFailure? = runCatching {
    val error = Json.parseToJsonElement(raw ?: return null).jsonObject["error"]?.jsonObject ?: return null
    AssistantFailure(
        error["code"]?.jsonPrimitive?.content?.takeIf { it in errorCodes } ?: "SERVICE_UNAVAILABLE",
        error["reason"]?.jsonPrimitive?.content?.takeIf { it in reasons },
        error["supportId"]?.jsonPrimitive?.content.safeId(),
        (error["retryAfterSeconds"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull?.takeIf { it in 1..86400 },
        (error["source"] as? JsonPrimitive)?.content?.takeIf { it == "FAILED" || it == "REPLAY" },
    )
}.getOrElse { AssistantFailure("SERVICE_UNAVAILABLE") }

class SupabaseAssistantApi @Inject constructor(private val transport: AssistantTransport) : AssistantApi {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }
    private suspend fun call(body: JsonObject): AssistantReply {
        val raw = transport.exchange(body)
        assistantFailure(raw)?.let { throw it }
        return try {
            val reply = json.decodeFromString<AssistantReply>(raw)
            reply.copy(supportId = reply.supportId.safeId(), source = reply.source?.takeIf { it in sources })
        }
        catch (e: Exception) { if (com.example.booking_app.BuildConfig.DEBUG) android.util.Log.w("DuBai", "reply decoding: ${e.javaClass.simpleName}"); throw AssistantFailure("INVALID_MODEL_RESULT") }
    }
    override suspend fun parse(request: AssistantRequest): AssistantReply = withTimeout(9_000) {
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
    override suspend fun poll(correlation: AssistantCorrelation): AssistantReply = withTimeout(8_000) {
        val result = call(buildJsonObject {
            put("action", "ASSISTANT_USAGE")
            put("requestId", correlation.requestId)
        })
        if (result.requestId.isEmpty() && result.serverNow != null) throw AssistantFailure("REQUEST_NOT_FOUND")
        if (!correlation.accepts(result)) throw AssistantFailure("REQUEST_CONFLICT")
        result
    }
    override suspend fun usage(requestId: String?): AssistantUsage = withTimeout(9_000) {
        call(buildJsonObject { put("action", "ASSISTANT_USAGE"); requestId?.let { put("requestId", it) } }).usage
    }
    private fun checkCorrelation(request: AssistantRequest, reply: AssistantReply) {
        if (reply.requestId != request.requestId || reply.conversationId != request.conversationId || reply.contextRevision != request.contextRevision)
            throw AssistantFailure("REQUEST_CONFLICT")
    }
}
