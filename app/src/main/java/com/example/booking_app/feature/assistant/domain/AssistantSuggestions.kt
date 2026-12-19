package com.example.booking_app.feature.assistant.domain

/** Only offer replies that the local parser can handle in the current turn. */
object AssistantSuggestions {
    fun forResult(context: AssistantContext, result: AssistantPresentation): List<String> {
        if (context.intent !in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING)) return emptyList()
        return when (context.pendingField) {
            "priceUnit" -> listOf("Mỗi giờ", "Cả buổi")
            "date" -> listOf("Hôm nay", "Ngày mai", "Ngày kia")
            "time" -> when (context.dayPart) {
                "sang" -> listOf("6h sáng đến 8h sáng", "8h sáng đến 10h sáng")
                "chieu" -> listOf("14h–16h", "16h–18h")
                else -> listOf("18h–20h", "19h–21h")
            }
            null -> buildList {
                if (result.cards.isNotEmpty()) add("Sân khác")
                if (context.priceMin != null || context.priceMax != null) add("Bỏ lọc giá")
                if (context.districtId != null) add("Bỏ lọc quận")
                if (!context.amenityIds.isNullOrEmpty()) add("Bỏ lọc tiện ích")
                if (context.date != null) {
                    if (AssistantWindowQuery.shift(context.startTime, context.endTime, -30) != null) add("Sớm hơn 30 phút")
                    if (AssistantWindowQuery.shift(context.startTime, context.endTime, 30) != null) add("Muộn hơn 30 phút")
                }
                if (context.startTime != null) add("Bỏ lọc giờ")
                if (result.cards.isNotEmpty()) add(if (context.sort == "PRICE_ASC") "Ưu tiên đánh giá cao" else "Giá rẻ nhất")
            }
            else -> emptyList()
        }
    }
}
