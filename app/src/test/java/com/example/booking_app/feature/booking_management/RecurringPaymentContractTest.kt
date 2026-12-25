package com.example.booking_app.feature.booking_management

import com.example.booking_app.feature.booking_management.data.BookingManagementMapper
import com.example.booking_app.feature.booking_management.data.resumeCheckout
import com.example.booking_app.feature.booking_management.domain.PaymentStatus
import com.example.booking_app.feature.booking_management.domain.RefundPolicy
import com.google.firebase.Timestamp
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.Date

/** Cùng hai bản ghi sau webhook với booking-payment-transfer/recurring.test.ts. */
class RecurringPaymentContractTest {
    private val snapshots = Json.parseToJsonElement(
        requireNotNull(javaClass.getResourceAsStream("/recurring-payment-sessions.json"))
            .bufferedReader().use { it.readText() }
    ).jsonObject

    private fun decode(key: String, value: JsonElement): Any? = when (value) {
        JsonNull -> null
        is JsonObject -> value.mapValues { decode(it.key, it.value) }
        is JsonArray -> value.map { decode(key, it) }
        is JsonPrimitive -> when {
            key.endsWith("At") || key == "approvalDeadline" -> Timestamp(Date.from(Instant.parse(value.content)))
            value.isString -> value.content
            else -> value.long
        }
    }

    private fun verify(method: String, paid: Long, status: PaymentStatus) {
        val data = snapshots.getValue(method).jsonObject.mapValues { decode(it.key, it.value) }
        val detail = BookingManagementMapper.map("20261127", data, "p1")
        assertEquals(data["recurringGroupId"], detail.recurringGroupId)
        assertEquals(listOf(60_000L, 60_000L), detail.items.map { it.price })
        assertEquals(method, detail.finance.paymentMethod.name)
        assertEquals(status, detail.finance.paymentStatus)
        assertEquals(120_000L, detail.finance.total)
        assertEquals(paid, detail.finance.paidAmount)
        assertEquals(120_000L - paid, detail.finance.remainingAmount)
    }

    @Test fun full() = verify("TRANSFER_FULL", 120_000L, PaymentStatus.PAID)
    @Test fun deposit() = verify("TRANSFER_DEPOSIT", 36_000L, PaymentStatus.DEPOSITED)

    @Test fun resumeUsesEntireGroupOrFailsClosed() {
        for (method in listOf("TRANSFER_FULL", "TRANSFER_DEPOSIT")) {
            val data = snapshots.getValue(method).jsonObject.mapValues { decode(it.key, it.value) }
            val row = BookingManagementMapper.map("session", data, "p1")
            val held = List(4) { index ->
                row.copy(
                    bookingId = "b$index", status = RefundPolicy.Status.HOLD,
                    holdExpiresAtMillis = 50_000L, startAtMillis = row.startAtMillis + index * 604_800_000L,
                    items = row.items.map { it.copy(slotId = "$index-${it.slotId}") },
                    finance = row.finance.copy(paymentStatus = PaymentStatus.AWAITING_TRANSFER, paidAmount = 0, remainingAmount = 120_000)
                )
            }
            val group = mapOf(
                "userId" to "p1", "venueId" to "v1", "paymentMethod" to method,
                "status" to "HOLD", "paymentStatus" to "AWAITING_TRANSFER",
                "holdExpiresAt" to Timestamp(Date(50_000L)), "subtotal" to 480_000L, "total" to 480_000L, "discount" to 0L,
                "amountDue" to row.finance.paidAmount * 4,
                "depositAmount" to row.finance.depositAmount * 4, "paymentSessionIds" to held.map { it.bookingId }
            )
            val checkout = resumeCheckout(held[2], group, held.reversed(), 1L)
            assertEquals(row.recurringGroupId, checkout.args.bookingId)
            assertEquals(480_000L, checkout.args.subtotalAmount)
            assertEquals(8, checkout.args.slotIds.size)
            assertEquals(4, checkout.args.totalSessions)
            assertEquals(method, checkout.option.name)
            assertTrue(runCatching { resumeCheckout(held[2], group, held.drop(1), 1L) }.isFailure)
            assertTrue(runCatching { resumeCheckout(held[2], group, held, 50_000L) }.isFailure)
            assertTrue(runCatching { resumeCheckout(held[2], group + ("userId" to "other"), held, 1L) }.isFailure)
        }
    }
}
