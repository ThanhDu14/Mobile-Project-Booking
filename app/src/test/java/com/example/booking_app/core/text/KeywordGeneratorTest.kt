package com.example.booking_app.core.text

import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Test

class KeywordGeneratorTest {
    @Test fun sharedVectors() {
        for (row in vectors("generate")) {
            val input = row.getValue("input").jsonPrimitive.content
            assertEquals(input, row.getValue("expected").jsonArray.map { it.jsonPrimitive.content }, KeywordGenerator.generate(input))
        }
    }
}
