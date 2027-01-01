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
enum class VenueInfoAspect { ALL, ADDRESS, DISTANCE, RATING, AMENITIES, COURTS, PRICE }
enum class ReviewSentiment { ALL, POSITIVE, NEGATIVE }

interface AssistantReader {
    suspend fun namedDistrictId(name: String): String? = null
    suspend fun activeDistrictId(number: String): String? = null
    suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions = AssistantSearchOptions()): AssistantPresentation
    /** Bảng giá và giờ mở cửa của đúng một cơ sở; `null` khi không xác định được cơ sở. */
    suspend fun venuePrices(name: String): AssistantPresentation? = null
    /** Bảng giá theo phạm vi ngày (vd "SAT", "SUN", "WEEKEND", "WEEKDAY"). */
    suspend fun venuePricesForScope(name: String, dayFilter: String? = null): AssistantPresentation? = venuePrices(name)
    /** Thông tin chi tiết (địa chỉ, khoảng cách, đánh giá/review, tiện ích, số sân con) của một cơ sở. */
    suspend fun venueInfo(name: String, aspect: VenueInfoAspect = VenueInfoAspect.ALL): AssistantPresentation? = null
    /** Thông tin nhiều khía cạnh của 1 cơ sở kèm phân loại cảm xúc đánh giá. */
    suspend fun venueInfo(
        name: String,
        aspects: Set<VenueInfoAspect>,
        sentiment: ReviewSentiment = ReviewSentiment.ALL,
    ): AssistantPresentation? = venueInfo(name, aspects.firstOrNull() ?: VenueInfoAspect.ALL)
    /** Tìm trực tiếp cơ sở theo tên riêng (báo trung thực nếu không tồn tại). */
    suspend fun resolveVenueByName(name: String): AssistantPresentation? = null
    /** So sánh 2 cơ sở về giá, sao, địa chỉ, số sân con, giờ mở cửa, tiện ích. */
    suspend fun compareVenues(nameA: String, nameB: String): AssistantPresentation? = null
    /** Tìm các sân đạt điểm đánh giá tối thiểu (vd >= 4.5 hoặc 5.0 sao). */
    suspend fun searchByMinRating(minRating: Double, districtId: String? = null, limit: Int = 3): AssistantPresentation? = null
    /** Tìm các sân có tiện ích cụ thể; tuyệt đối không âm thầm bỏ lọc khi chưa có dữ liệu. */
    suspend fun searchByAmenity(
        amenityKeywords: List<String>,
        districtId: String? = null,
        priceMax: Long? = null,
        priceUnit: AssistantPriceUnit? = null,
        limit: Int = 3,
    ): AssistantPresentation? = null
    /** Tìm các sân theo khung giờ mở/đóng cửa (phút trong ngày). */
    suspend fun searchByOpeningHours(
        minCloseMinutes: Int? = null,
        maxOpenMinutes: Int? = null,
        districtId: String? = null,
        limit: Int = 3,
    ): AssistantPresentation? = null
    /** Đếm tổng số cơ sở đang hoạt động (toàn TP.HCM hoặc theo quận). */
    suspend fun countVenues(districtId: String? = null): AssistantPresentation? = null
    /** Tìm các sân được đánh giá thấp nhất (chỉ xét sân có lượt đánh giá). */
    suspend fun searchLowestRated(districtId: String? = null, limit: Int = 3): AssistantPresentation? = null
    suspend fun myBookings(period: String?): AssistantPresentation
    suspend fun quote(bookingId: String): AssistantPresentation = throw UnsupportedOperationException("Quote unavailable")
    suspend fun validateAction(action: AssistantAction): Boolean
}

fun interface AssistantGuideProvider { suspend fun catalog(): AssistantGuideCatalog }
