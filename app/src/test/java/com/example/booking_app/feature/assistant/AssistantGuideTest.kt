package com.example.booking_app.feature.assistant

import com.example.booking_app.feature.assistant.data.JsonAssistantGuideCatalog
import com.example.booking_app.feature.assistant.domain.GuideAssistantUseCase
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class AssistantGuideTest {
    @Test fun `thirty reviewed examples use fixed versioned guides and unknown is not invented`() {
        val file = File("src/main/assets/assistant/guides.vi.json")
        val catalog = JsonAssistantGuideCatalog(file.readText())
        val useCase = GuideAssistantUseCase(catalog)
        assertEquals(30, catalog.examples.size)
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
