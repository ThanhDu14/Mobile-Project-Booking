package com.example.booking_app.feature.booking_management.data

import com.example.booking_app.core.navigation.HoldToPaymentArgs
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.feature.booking.data.time.ServerTimeOffsetProvider
import com.example.booking_app.feature.booking_management.domain.BookingDetail
import com.example.booking_app.feature.booking_management.domain.PaymentStatus
import com.example.booking_app.feature.booking_management.domain.RefundPolicy
import com.example.booking_app.feature.payment.domain.PaymentCalculator
import com.example.booking_app.feature.payment.domain.model.AppliedVoucher
import com.example.booking_app.feature.payment.domain.model.PaymentOption
import com.example.booking_app.feature.payment.domain.model.VoucherScope
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

internal data class RecurringCheckout(
    val args: HoldToPaymentArgs,
    val option: PaymentOption,
    val voucher: AppliedVoucher?
)

/** Đọc toàn bộ nhóm từ server kể cả khi 060 mới tải trang đầu hoặc người dùng bấm buổi giữa. */
class RecurringCheckoutReader @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val session: SessionManager,
    private val clock: ServerTimeOffsetProvider
) {
    internal suspend fun read(selected: BookingDetail): RecurringCheckout {
        val groupId = requireNotNull(selected.recurringGroupId)
        val uid = requireNotNull(session.currentUid())
        check(selected.userId == uid)
        clock.ensureSynced()
        val group = firestore.collection("recurringGroups").document(groupId).get(Source.SERVER).await()
        val rows = firestore.collection("bookings").whereEqualTo("userId", uid)
            .whereEqualTo("recurringGroupId", groupId).get(Source.SERVER).await()
        check(session.currentUid() == uid && !group.metadata.hasPendingWrites() && !rows.metadata.hasPendingWrites())
        val sessions = rows.documents.map { BookingManagementMapper.map(it.id, requireNotNull(it.data), uid) }
        return resumeCheckout(selected, requireNotNull(group.data), sessions, clock.now())
    }
}

internal fun resumeCheckout(
    selected: BookingDetail,
    group: Map<String, Any?>,
    sessions: List<BookingDetail>,
    now: Long
): RecurringCheckout {
    val id = requireNotNull(selected.recurringGroupId)
    val expiry = (group["holdExpiresAt"] as Timestamp).toDate().time
    val held = sessions.sortedWith(compareBy({ it.startAtMillis }, { it.bookingId }))
    check(group["userId"] == selected.userId && group["venueId"] == selected.venueId && expiry > now)
    check(group["status"] == "HOLD" && group["paymentStatus"] == "AWAITING_TRANSFER")
    check(held.any { it.bookingId == selected.bookingId } && held.map { it.bookingId } == group["paymentSessionIds"])
    check(held.all {
        it.userId == selected.userId && it.venueId == selected.venueId && it.recurringGroupId == id &&
            it.status == RefundPolicy.Status.HOLD && it.holdExpiresAtMillis == expiry &&
            it.finance.paymentStatus == PaymentStatus.AWAITING_TRANSFER &&
            it.finance.paymentMethod.name == group["paymentMethod"]
    })
    val subtotal = held.sumOf { it.finance.subtotal }
    val discount = held.sumOf { it.finance.discount }
    check(group["subtotal"] == subtotal && group["discount"] == discount && group["total"] == subtotal - discount)
    val voucher = (group["voucherCode"] as? String)?.let {
        AppliedVoucher(it, VoucherScope.valueOf(group["voucherScope"] as String), discount)
    }
    check(voucher != null || discount == 0L)
    val option = PaymentOption.valueOf(group["paymentMethod"] as String)
    check(option != PaymentOption.AT_VENUE)
    val due = PaymentCalculator.breakdown(subtotal, discount).amountDue(option)
    check(group["amountDue"] == due && group["depositAmount"] == held.sumOf { it.finance.depositAmount })
    return RecurringCheckout(
        HoldToPaymentArgs(
            bookingId = id, venueId = selected.venueId, venueName = held.first().venueSnapshot.name,
            venueAddress = held.first().venueSnapshot.address, isRecurring = true, totalSessions = held.size,
            subtotalAmount = subtotal, holdExpiresAtMillis = expiry, depositAmount = group["depositAmount"] as Long,
            slotIds = held.flatMap { it.items }.map { it.slotId }.toTypedArray()
        ),
        option, voucher
    )
}
