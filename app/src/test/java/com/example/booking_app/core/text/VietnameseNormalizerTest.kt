package com.example.booking_app.core.text

import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Test

class VietnameseNormalizerTest {
    @Test fun sharedVectors() {
        for (row in vectors("normalize")) {
            val input = row.getValue("input").jsonPrimitive.content
            assertEquals(input, row.getValue("expected").jsonPrimitive.content, VietnameseNormalizer.normalize(input))
        }
    }
}
