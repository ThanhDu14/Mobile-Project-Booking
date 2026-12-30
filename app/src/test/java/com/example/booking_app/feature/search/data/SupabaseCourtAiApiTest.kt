package com.example.booking_app.feature.search.data

import com.example.booking_app.core.network.*
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class SupabaseCourtAiApiTest {
    private val errors = FunctionErrors(mockk<IdTokenProvider>(), AccountLockedBus(), AccountDeletedBus())

    @Test fun readsUsageParsesCachedAndGeneratedResults() = runTest {
        val usage = """{"used":3,"attempts":4,"limit":10}"""
        var cached = false
        val api = SupabaseCourtAiApi({ request ->
            if (request.action == "USAGE") """{"usage":$usage}"""
            else {
                assertEquals("PARSE", request.action)
                assertEquals("mai [phone]", request.query)
                """{"usage":$usage,"cached":$cached,"result":{"intent":"search","filter":{
                  "districtId":"q10","date":"20261006","start":"1800","end":"2000",
                  "priceMax":95000,"amenityIds":["parking"],"sort":"RATING"}}}"""
            }
        }, errors)
        assertEquals(6, api.usage().remaining)
        val response = api.parse("mai 0912345678")
        cached = true
        assertEquals(response, api.parse("mai 0912345678"))
        assertEquals("q10", response.result.filter?.districtId)
        assertEquals(95000L, response.result.filter?.priceMax)
        assertEquals(listOf("parking"), response.result.filter?.amenityIds)
        val unknown = SupabaseCourtAiApi({ """{"usage":$usage,"result":{"intent":"other"}}""" }, errors)
        assertEquals("unclear", unknown.parse("test").result.intent)
    }

    @Test fun errorsAndDeadline() = runTest {
        for (status in listOf(403, 502, 504)) {
            val api = SupabaseCourtAiApi({ throw FunctionHttpException(status,
                """{"error":{"code":"ACCOUNT_LOCKED"}}""") }, errors)
            val thrown = runCatching { api.parse("test") }.exceptionOrNull()
            if (status == 403) assertSame(AppError.Locked, thrown)
            else assertEquals(status, ((thrown as AppError.Unknown).cause as FunctionHttpException).status)
        }
        val api = SupabaseCourtAiApi({ delay(11000); "{}" }, errors)
        assertEquals(AppError.Timeout, runCatching { api.parse("test") }.exceptionOrNull())
    }
}
