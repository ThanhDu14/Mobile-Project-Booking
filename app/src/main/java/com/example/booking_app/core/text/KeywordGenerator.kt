package com.example.booking_app.core.text

object KeywordGenerator {
    const val PREFIX_LIMIT = 15
    // Cannot occur in normalized words ([a-z0-9]). Keep the Firestore Rules cap.
    const val OVERFLOW = "~"
    private const val KEY_LIMIT = 60

    fun generate(name: String): List<String> =
        VietnameseNormalizer.normalize(name).split(' ').flatMap { word ->
            if (word.length == 1) listOf(word)
            else (2..minOf(PREFIX_LIMIT, word.length)).map(word::take)
        }.toSortedSet().let { keys ->
            if (keys.size > KEY_LIMIT) keys.take(KEY_LIMIT - 1) + OVERFLOW else keys.toList()
        }
}
