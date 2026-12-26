package com.example.booking_app.core.text

object KeywordGenerator {
    const val PREFIX_LIMIT = 15
    fun generate(name: String): List<String> =
        VietnameseNormalizer.normalize(name).split(' ').flatMap { word ->
            if (word.length == 1) listOf(word)
            else (2..minOf(PREFIX_LIMIT, word.length)).map(word::take)
        }.toSortedSet().take(60)
}
