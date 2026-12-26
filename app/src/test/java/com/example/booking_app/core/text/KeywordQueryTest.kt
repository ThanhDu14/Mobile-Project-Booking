package com.example.booking_app.core.text

import java.io.File
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Test

internal fun vectors(group: String) =
    Json.parseToJsonElement(File("../supabase/functions/_shared/search-keywords.vectors.json").readText())
        .jsonObject.getValue(group).jsonArray.map { it.jsonObject }

class KeywordQueryTest {
    @Test fun sharedMatches() {
        for (row in vectors("match")) {
            val query = KeywordQuery.parse(row.getValue("query").jsonPrimitive.content)
            val words = VietnameseNormalizer.normalize(row.getValue("name").jsonPrimitive.content).split(' ')
            assertEquals(row.getValue("matches").jsonPrimitive.booleanOrNull, query?.matches(words))
            assertEquals(row.getValue("serverToken").jsonPrimitive.contentOrNull, query?.serverToken)
        }
    }
}
