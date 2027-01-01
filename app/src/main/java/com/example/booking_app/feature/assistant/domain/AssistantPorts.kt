package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.assistant.AssistantAction

interface AssistantApi {
    suspend fun parse(request: AssistantRequest): AssistantReply
    suspend fun poll(correlation: AssistantCorrelation): AssistantReply = throw AssistantFailure("SERVICE_UNAVAILABLE")
    suspend fun usage(requestId: String? = null): AssistantUsage
}
interface AssistantHistory {
    suspend fun load(uid: String): List<AssistantMessage>
    suspend fun append(correlation: AssistantCorrelation, message: AssistantMessage): Boolean
    suspend fun clear(uid: String)
}
interface AssistantReader {
    suspend fun namedDistrictId(name: String): String? = null
    suspend fun activeDistrictId(number: String): String? = null
    suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions = AssistantSearchOptions()): AssistantPresentation
    /** Bảng giá và giờ mở cửa của đúng một cơ sở; `null` khi không xác định được cơ sở. */
    suspend fun venuePrices(name: String): AssistantPresentation? = null
    /** Thông tin chi tiết (địa chỉ, đánh giá, giờ mở cửa, giá tham khảo) của đúng một cơ sở. */
    suspend fun venueInfo(name: String): AssistantPresentation? = null
    suspend fun myBookings(period: String?): AssistantPresentation
    suspend fun quote(bookingId: String): AssistantPresentation = throw UnsupportedOperationException("Quote unavailable")
    suspend fun validateAction(action: AssistantAction): Boolean
}

fun interface AssistantGuideProvider { suspend fun catalog(): AssistantGuideCatalog }
