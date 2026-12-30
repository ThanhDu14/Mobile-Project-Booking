package com.example.booking_app.core.text

class KeywordQuery private constructor(val tokens: List<String>) {
    val serverToken = tokens.maxByOrNull { it.length }?.takeIf { it.length >= 2 }
        ?.take(KeywordGenerator.PREFIX_LIMIT)

    fun matches(nameWords: List<String>) = tokens.all { token -> nameWords.any { it.startsWith(token) } }

    companion object {
        fun parse(input: String): KeywordQuery? {
            val words = VietnameseNormalizer.normalize(input).split(' ').filter(String::isNotEmpty)
            return if (words.sumOf { it.length } < 2) null else KeywordQuery(words)
        }
    }
}
