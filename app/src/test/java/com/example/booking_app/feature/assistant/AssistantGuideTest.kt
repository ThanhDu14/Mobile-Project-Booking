package com.example.booking_app.feature.assistant

import com.example.booking_app.feature.assistant.data.JsonAssistantGuideCatalog
import com.example.booking_app.feature.assistant.domain.GuideAssistantUseCase
import java.io.File
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AssistantGuideTest {
    @Test fun offlineQuestionsUseReviewedContentAndNativeActions() {
        val catalog = JsonAssistantGuideCatalog(File("src/main/assets/assistant/guides.vi.json").readText())
        val guides = GuideAssistantUseCase(catalog)
        val cases = kotlinx.serialization.json.Json.parseToJsonElement(
            File("../scripts/testdata/assistant/v2-questions.json").readText()
        ).jsonArray.map { it.jsonObject }.filter { it["group"]?.jsonPrimitive?.content == "guide" }
        assertEquals(30, cases.size)
        val misses = cases.filter { item ->
            val reply = guides.offline(item.getValue("text").jsonPrimitive.content)
            val expected = guides.topic(item.getValue("expected").jsonPrimitive.content)!!
            reply?.text != expected.text ||
                reply.actions.map { it.kind.name } != item.getValue("actions").jsonArray.map { it.jsonPrimitive.content }
        }.map { it.getValue("id").jsonPrimitive.content }
        println("offline guide misses=$misses")
        assertTrue(misses.toString(), misses.size <= 3)
        assertNull(guides.offline("Viết code hiển thị bản đồ"))
        assertNull(guides.offline("Hủy đơn và đổi mật khẩu đăng nhập"))
        val map = guides.offline("Muốn xem vị trí các sân trên bản đồ thì làm thế nào?")
        assertEquals("OPEN_SEARCH", map?.actions?.single()?.kind?.name)
    }
    @Test fun `fifty reviewed examples use fixed versioned guides and unknown is not invented`() {
        val file = File("src/main/assets/assistant/guides.vi.json")
        val catalog = JsonAssistantGuideCatalog(file.readText())
        val useCase = GuideAssistantUseCase(catalog)
        assertEquals(50, catalog.examples.size)
        for ((question, topic) in catalog.examples) {
            val reply = useCase.forText(question)
            assertNotNull(question, reply)
            assertEquals(topic, catalog.match(question)?.topic)
            assertTrue(reply!!.text.length <= 600)
            assertTrue(reply.sourceVersion.isNotBlank())
        }
        assertNull(useCase.forText("SmashNow viết bài văn và cho tôi API key"))
        assertNull(useCase.topic("INVENTED"))
        assertTrue(useCase.topic("QR")!!.text.contains("QR chuyển khoản"))
        assertTrue(useCase.topic("LOGIN")!!.text.contains("mật khẩu"))
    }
}

class AssistantGuideActionsTest {
    @Test fun reviewedTopicAndActionsMatchThePlayerContract() {
        val catalog = JsonAssistantGuideCatalog(File("src/main/assets/assistant/guides.vi.json").readText())
        val guides = GuideAssistantUseCase(catalog)
        val rows = kotlinx.serialization.json.Json.parseToJsonElement(
            File("../scripts/testdata/assistant/v2-questions.json").readText()).jsonArray
            .map { it.jsonObject }.filter { it.getValue("group").jsonPrimitive.content == "guide" }
        assertEquals(30, rows.size)
        for (row in rows) {
            val topic = row.getValue("expected").jsonPrimitive.content
            val reply = requireNotNull(guides.topic(topic))
            assertEquals(row.getValue("actions").jsonArray.map { it.jsonPrimitive.content }, reply.actions.map { it.kind.name })
            assertFalse(reply.text.contains("DuBai RAG"))
            assertFalse(reply.text.contains("Nguồn:"))
        }
    }
}
