package com.example.booking_app.feature.assistant

import com.example.booking_app.feature.assistant.data.AssistantTransport
import com.example.booking_app.feature.assistant.data.SupabaseAssistantApi
import com.example.booking_app.feature.assistant.domain.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AssistantApiTest {
    @Test fun `request sends no uid transcript and preserves response correlation`() = runTest {
        val requests = mutableListOf<JsonObject>()
        val transport = AssistantTransport { body ->
            requests += body
            """{"status":"PARSED","requestId":"new","conversationId":"conversation","contextRevision":2,"intent":"SEARCH","patch":{},"usage":{"turnsUsed":1,"serviceAvailable":true}}"""
        }
        val api = SupabaseAssistantApi(transport)
        val request = AssistantRequest(requestId = "new", conversationId = "conversation", contextRevision = 2, text = "tìm sân", context = AssistantContext())
        val reply = api.parse(request)
        assertTrue(AssistantCorrelation("a", "conversation", 1, 2, "new").accepts(reply))
        assertEquals(1, requests.size)
        assertFalse(requests.single().containsKey("uid"))
        assertEquals(JsonArray(emptyList()), requests.single()["recentTaskMessages"])
    }
    @Test fun `timeout never automatically resends and pending status polls at most three times`() = runTest {
        var calls = 0
        val api = SupabaseAssistantApi(AssistantTransport { calls++; throw java.io.IOException("network") })
        val request = AssistantRequest(requestId = "new", conversationId = "conversation", contextRevision = 2, text = "tìm sân", context = AssistantContext())
        assertTrue(runCatching { api.parse(request) }.isFailure)
        assertEquals(1, calls)
        calls = 0
        val pending = SupabaseAssistantApi(AssistantTransport { calls++; """{"status":"PENDING","requestId":"new","conversationId":"conversation","contextRevision":2}""" })
        assertEquals("PENDING", pending.parse(request).status)
        assertEquals(4, calls) // initial parse plus three usage polls; never another parse
    }
    @Test fun `known server errors have typed bounded codes without provider prose`() = runTest {
        val api = SupabaseAssistantApi(AssistantTransport { """{"error":{"code":"TOKEN_BUDGET_LIMIT","message":"raw secret"}}""" })
        val result = runCatching { api.usage() }
        assertTrue(result.exceptionOrNull() is AssistantFailure)
        assertEquals("TOKEN_BUDGET_LIMIT", (result.exceptionOrNull() as AssistantFailure).code)
        assertFalse(result.exceptionOrNull().toString().contains("raw secret"))
    }
    @Test fun sanitizedDiagnostics() = runTest {
        val request = AssistantRequest(requestId = "new", conversationId = "chat", contextRevision = 2, text = "tìm sân", context = AssistantContext())
        val api = SupabaseAssistantApi(AssistantTransport {
            """{"error":{"code":"MODEL_UNAVAILABLE","reason":"BUSY","retryAfterSeconds":30,"supportId":"ac12ef50-5f40-4bdd-a02f-fbeaa9e20251","message":"secret"}}"""
        })
        val error = runCatching { api.parse(request) }.exceptionOrNull() as AssistantFailure
        assertEquals(30, error.retryAfterSeconds)
        assertEquals("BUSY", error.reason)
        assertEquals("ac12ef50-5f40-4bdd-a02f-fbeaa9e20251", error.supportId)
        assertFalse(error.toString().contains("secret"))
    }
    @Test fun `only recognized v2 sources and valid ids survive decoding`() = runTest {
        val id = "ac12ef50-5f40-4bdd-a02f-fbeaa9e20251"
        val request = AssistantRequest(requestId = "r", conversationId = "c", contextRevision = 1,
            text = "tìm sân", context = AssistantContext())
        for (source in listOf("GENERATED", "FIXED", "CACHE", "REPLAY", "raw provider text")) {
            val valid = source != "raw provider text"
            val api = SupabaseAssistantApi(AssistantTransport {
                """{"requestId":"r","conversationId":"c","contextRevision":1,"status":"PARSED","intent":"SEARCH","source":"$source","supportId":"${if (valid) id else "private"}"}"""
            })
            val reply = api.parse(request)
            assertEquals(if (valid) source else null, reply.source)
            assertEquals(if (valid) id else null, reply.supportId)
        }
    }

    @Test fun `unknown errors discard untrusted source id message and retry values`() = runTest {
        for (delay in listOf("-1", "0", "86401", "1.5", "null", "\"30\"")) {
            val api = SupabaseAssistantApi(AssistantTransport {
                """{"error":{"code":"private","reason":"private","message":"private","supportId":"private","retryAfterSeconds":$delay}}"""
            })
            val error = runCatching { api.usage() }.exceptionOrNull() as AssistantFailure
            assertEquals("SERVICE_UNAVAILABLE", error.code)
            assertNull(error.reason)
            assertNull(error.supportId)
            assertNull(error.retryAfterSeconds)
            assertFalse(error.toString().contains("private"))
        }
    }
    @Test fun pollUsesOnlyRequestIdAndRejectsStaleResults() = runTest {
        val c = AssistantCorrelation("player", "conversation", 1, 2, "id")
        val api = SupabaseAssistantApi(AssistantTransport { body ->
            assertEquals(setOf("action", "requestId"), body.keys)
            assertEquals("ASSISTANT_USAGE", body.getValue("action").jsonPrimitive.content)
            assertEquals("id", body.getValue("requestId").jsonPrimitive.content)
            """{"requestId":"id","conversationId":"conversation","contextRevision":2,"intent":"SEARCH","status":"PARSED"}"""
        })
        assertTrue(c.accepts(api.poll(c)))
        assertEquals("REQUEST_CONFLICT", (runCatching { api.poll(c.copy(contextRevision = 3)) }
            .exceptionOrNull() as AssistantFailure).code)
    }

    @Test fun pollDistinguishesMissingRequestFromStoredFailureAndTransientFailure() = runTest {
        val c = AssistantCorrelation("player", "conversation", 1, 2, "id")
        for ((raw, code, source) in listOf(
            Triple("""{"usage":{"turnsUsed":1},"serverNow":"2026-12-22T00:00:00Z"}""", "REQUEST_NOT_FOUND", null),
            Triple("""{"error":{"code":"MODEL_TIMEOUT","source":"REPLAY"}}""", "MODEL_TIMEOUT", "REPLAY"),
            Triple("""{"error":{"code":"MODEL_TIMEOUT","source":"FAILED"}}""", "MODEL_TIMEOUT", "FAILED")
        )) {
            val api = SupabaseAssistantApi(AssistantTransport { raw })
            val failure = runCatching { api.poll(c) }.exceptionOrNull() as AssistantFailure
            assertEquals(code, failure.code)
            assertEquals(source, failure.source)
        }
    }
}
