package com.example.booking_app.core.text

import java.text.Normalizer
import java.util.Locale

object VietnameseNormalizer {
    private val marks = Regex("\\p{Mn}+")
    private val separators = Regex("[^a-z0-9]+")

    fun normalize(input: String): String =
        Normalizer.normalize(input.replace('đ', 'd').replace('Đ', 'd'), Normalizer.Form.NFD)
            .replace(marks, "").lowercase(Locale.ROOT).replace(separators, " ").trim()
}
