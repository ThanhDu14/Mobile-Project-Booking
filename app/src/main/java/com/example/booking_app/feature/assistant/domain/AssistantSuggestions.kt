package com.example.booking_app.feature.assistant.domain

/** Chỉ đưa lựa chọn khi trợ lý đang hỏi lại; câu đã có kết quả thì người dùng nhắn tiếp. */
object AssistantSuggestions {
    fun forResult(context: AssistantContext): List<String> {
        if (context.intent !in setOf(AssistantIntent.SEARCH, AssistantIntent.PREPARE_BOOKING)) return emptyList()
        return when (context.pendingField) {
            "priceUnit" -> listOf("Mỗi giờ", "Cả buổi")
            "dayPart" -> listOf("Buổi sáng", "Buổi tối")
            "dayPartAfternoon" -> listOf("Rạng sáng", "Buổi chiều")
            "date" -> listOf("Hôm nay", "Ngày mai", "Ngày kia")
            "time" -> when (context.dayPart) {
                "sang" -> listOf("6h sáng đến 8h sáng", "8h sáng đến 10h sáng")
                "chieu" -> listOf("14h–16h", "16h–18h")
                else -> listOf("18h–20h", "19h–21h")
            }
            else -> emptyList()
        }
    }
}
