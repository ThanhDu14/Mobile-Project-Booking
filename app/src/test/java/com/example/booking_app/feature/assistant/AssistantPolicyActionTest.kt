package com.example.booking_app.feature.assistant

import com.example.booking_app.core.assistant.*
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.testing.MainDispatcherRule
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.assistant.data.DomainAssistantReader
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.booking_management.domain.*
import io.mockk.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantPolicyActionTest {
    @get:Rule val main = MainDispatcherRule()
    @Test fun commandsNeverWriteOrBypassRevocation() = runTest {
        val repo = mockk<BookingManagementRepository>()
        val session = mockk<SessionManager> { every { currentUid() } returns "player" }
        val clock = mockk<AppClock> { every { now() } returns NOW }
        val reader = DomainAssistantReader(mockk(), repo, mockk(), session, clock, mockk(), mockk())
        val (chat, api, _) = AssistantViewModelGuideTest().setup(reader = reader)
        runCurrent()
        for (command in listOf("Đặt luôn", "Hủy giúp tôi", "Thanh toán luôn", "Gửi tin nhắn giúp tôi", "Hủy đơn này được hoàn bao nhiêu?")) {
            assertTrue(chat.send(command))
            runCurrent()
            assertTrue(chat.uiState.value.messages.last().actions.all {
                it.kind in setOf(AssistantActionKind.OPEN_SEARCH, AssistantActionKind.OPEN_MY_BOOKINGS)
            })
        }
        assertTrue(api.calls.isEmpty())
        coEvery { repo.getBookingFromServer("one") } returns null
        val action = AssistantAction(AssistantActionKind.OPEN_BOOKING_DETAIL, bookingId = "one")
        chat.open(action)
        runCurrent()
        assertNotNull(chat.uiState.value.error)
        coVerify(exactly = 0) { repo.cancelBooking(any()); repo.cancelRemainingGroup(any()); repo.estimateQuote(any()) }
        coVerify(exactly = 1) { repo.getBookingFromServer("one") }
        confirmVerified(repo)
    }

    @Test fun assistantDoesNotDependOnHoldPaymentOrChatWriters() {
        val files = java.io.File("src/main/java/com/example/booking_app/feature/assistant")
            .walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue(files.isNotEmpty())
        val forbidden = Regex("""\b(BookingRepository|ChatRepository|PaymentRepository|holdSlotsAtomic|cancelBooking|cancelRemainingGroup|confirmAtVenue)\b""")
        files.forEach { file -> assertFalse(file.name, forbidden.containsMatchIn(file.readText())) }
    }

    @Test fun ambiguousReferencesRequireSelection() = runTest {
        val reader = mockk<AssistantReader>()
        val cards = listOf("a", "b").map { AssistantCard(it, "", AssistantAction(AssistantActionKind.OPEN_BOOKING_DETAIL, bookingId = it)) }
        val question = PolicyAssistantUseCase.answer("Hủy đơn này", cards, reader)
        assertTrue(question!!.text.contains("chọn"))
        coVerify(exactly = 0) { reader.quote(any()) }
        coEvery { reader.quote("b") } returns AssistantPresentation.create("estimate", sourceVersion = "060")
        assertEquals("estimate", PolicyAssistantUseCase.answer("Hủy đơn thứ 2", cards, reader)?.text)
    }
}
