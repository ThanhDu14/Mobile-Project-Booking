package com.example.booking_app.feature.assistant

import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.util.AppClock
import com.example.booking_app.feature.assistant.data.DomainAssistantPolicyReader
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.booking_management.domain.*
import io.mockk.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class AssistantPolicyTest {
    private val repo = mockk<BookingManagementRepository>()
    private val session = mockk<SessionManager> { every { currentUid() } returns "player" }
    private val clock = mockk<AppClock> { every { now() } returns NOW }
    private val reader = DomainAssistantPolicyReader(repo, session, clock)
    private val quote = RefundPolicyQuote(true, false, 60, 30000, 30000, 0, "Trễ hạn")

    @Test fun estimateIsNotARefundAndMustBeReadAgain() = runTest {
        coEvery { repo.getBookingFromServer("one") } returns sampleOrder()
        coEvery { repo.estimateQuote("one") } returns quote andThen quote.copy(isEligibleForCancel = false)
        val result = reader.quote("one")
        assertEquals("050/060", result.sourceVersion)
        assertEquals(NOW, result.checkedAtMillis)
        assertTrue(result.text.contains("Ước tính") && result.text.contains("Chưa hủy"))
        assertTrue(reader.quote("one").text.contains("không đủ điều kiện"))
        coVerify(exactly = 2) { repo.estimateQuote("one") }
    }

    @Test fun changedOrForeignOrderAndNetworkErrorsNeverExposePrivateQuote() = runTest {
        coEvery { repo.getBookingFromServer("one") } returns sampleOrder().copy(userId = "someone")
        assertTrue(reader.quote("one").cards.isEmpty())
        coVerify(exactly = 0) { repo.estimateQuote(any()) }
        coEvery { repo.getBookingFromServer("one") } returns sampleOrder() andThen null
        coEvery { repo.estimateQuote("one") } returns quote
        assertTrue(reader.quote("one").cards.isEmpty())
        coEvery { repo.getBookingFromServer("one") } returns sampleOrder()
        coEvery { repo.estimateQuote("one") } throws java.io.IOException()
        assertTrue(reader.quote("one").text.contains("Chưa thể"))
    }

    @Test fun checkedInAndPastOrdersCannotBeCancelled() {
        for (order in listOf(sampleOrder().copy(checkedInAtMillis = NOW), sampleOrder().copy(startAtMillis = NOW))) {
            assertFalse(PolicyAssistantUseCase.present(order, quote, NOW).text.contains("Ước tính"))
        }
    }
}
