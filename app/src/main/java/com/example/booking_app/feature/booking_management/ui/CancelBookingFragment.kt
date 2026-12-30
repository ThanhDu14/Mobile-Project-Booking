package com.example.booking_app.feature.booking_management.ui

import com.example.booking_app.feature.booking_management.domain.RefundPolicy
import com.example.booking_app.core.format.MoneyFormat
import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.booking_app.R
import com.example.booking_app.core.format.bookingShortCode
import com.example.booking_app.core.ui.cancellationNotice
import com.example.booking_app.databinding.FragmentCancelBooking060Binding
import com.example.booking_app.feature.booking_management.domain.BookingDetail
import com.example.booking_app.feature.booking_management.domain.RefundPolicyQuote
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@AndroidEntryPoint
class CancelBookingFragment : Fragment(R.layout.fragment_cancel_booking_060) {

    private val viewModel: CancelBookingViewModel by viewModels()
    private var successDialog: androidx.appcompat.app.AlertDialog? = null
    private var successDialogShown = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentCancelBooking060Binding.bind(view)

        binding.buttonBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.buttonKeepBooking.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.groupCancelReasons.setOnCheckedChangeListener { _, checkedId ->
            val reasonKey = when (checkedId) {
                R.id.reasonBusy -> getString(R.string.my_bookings_060_reason_busy)
                R.id.reasonWeather -> getString(R.string.my_bookings_060_reason_weather)
                R.id.reasonPlayers -> getString(R.string.my_bookings_060_reason_players)
                R.id.reasonWrongBooking -> getString(R.string.my_bookings_060_reason_wrong)
                R.id.reasonOther -> "OTHER"
                else -> ""
            }
            binding.inputOtherReason.isVisible = (checkedId == R.id.reasonOther)
            viewModel.onReasonSelected(reasonKey)
        }

        binding.inputOtherReason.doAfterTextChanged { text ->
            viewModel.onOtherReasonTextChanged(text?.toString() ?: "")
        }

        binding.buttonConfirmCancel.setOnClickListener {
            if (!viewModel.uiState.value.isConfirmEnabled) {
                Snackbar.make(binding.root, R.string.my_bookings_060_cancel_reason_required, Snackbar.LENGTH_SHORT).show()
            } else {
                viewModel.confirmCancel()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding.buttonConfirmCancel.isEnabled = state.booking != null && !state.isLoading && !state.isSuccess
                    binding.buttonKeepBooking.isEnabled = !state.isLoading && !state.isSuccess
                    binding.buttonBack.isEnabled = !state.isLoading && !state.isSuccess
                    binding.buttonConfirmCancel.text = if (state.isLoading) {
                        getString(R.string.my_bookings_060_cancel_submitting)
                    } else {
                        getString(R.string.my_bookings_060_confirm_cancel)
                    }

                    if (state.booking != null) {
                        bindBooking(binding, state.booking, state.quote)
                    }

                    if (state.errorMessage != null) {
                        Snackbar.make(binding.root, state.errorMessage, Snackbar.LENGTH_LONG).show()
                    }

                    if (state.isSuccess && !successDialogShown && isAdded) {
                        successDialogShown = true
                        successDialog = cancellationNotice(requireContext(), R.string.my_bookings_060_cancel_success_title)
                            .setMessage(cancelledMessage(state.refundedAmount ?: 0L))
                            .setPositiveButton(R.string.my_bookings_060_close) { _, _ -> returnToBookings() }
                            .setOnCancelListener { returnToBookings() }
                            .create()
                        successDialog?.show()
                    }
                }
            }
        }
    }

    /** Chủ sân hoàn thủ công (spec 050) nên chỉ nói "sẽ hoàn", và chỉ khi có tiền để hoàn. */
    private fun cancelledMessage(refund: Long): String = if (refund > 0) {
        getString(R.string.my_bookings_060_cancel_success_refund, MoneyFormat.vnd(refund))
    } else {
        getString(R.string.my_bookings_060_cancel_success_message)
    }

    private fun returnToBookings() {
        val navController = findNavController()
        val popped = navController.popBackStack(R.id.myBookingsFragment, false)
        if (!popped && navController.currentDestination?.id != R.id.myBookingsFragment) {
            navController.navigate(R.id.myBookingsFragment)
        }
    }

    override fun onDestroyView() {
        successDialog?.setOnDismissListener(null)
        successDialog?.dismiss()
        successDialog = null
        super.onDestroyView()
    }

    private fun bindBooking(
        binding: FragmentCancelBooking060Binding,
        booking: BookingDetail,
        quote: RefundPolicyQuote?
    ) {
        val locale = Locale.forLanguageTag("vi-VN")
        val timeFormat = SimpleDateFormat("HH:mm", locale)
        val dateFormat = SimpleDateFormat("dd/MM", locale)

        val displayCode = bookingShortCode(booking.bookingId)
        binding.textBookingSubtitle.text = "$displayCode • ${booking.venueSnapshot.name}"

        val startCal = java.util.Calendar.getInstance().apply { timeInMillis = booking.startAtMillis }
        val nowCal = java.util.Calendar.getInstance()
        val isToday = startCal.get(java.util.Calendar.YEAR) == nowCal.get(java.util.Calendar.YEAR) &&
                startCal.get(java.util.Calendar.DAY_OF_YEAR) == nowCal.get(java.util.Calendar.DAY_OF_YEAR)

        val dayPrefix = if (isToday) {
            "Hôm nay"
        } else {
            val dow = when (startCal.get(java.util.Calendar.DAY_OF_WEEK)) {
                java.util.Calendar.SUNDAY -> "CN"
                java.util.Calendar.MONDAY -> "T2"
                java.util.Calendar.TUESDAY -> "T3"
                java.util.Calendar.WEDNESDAY -> "T4"
                java.util.Calendar.THURSDAY -> "T5"
                java.util.Calendar.FRIDAY -> "T6"
                java.util.Calendar.SATURDAY -> "T7"
                else -> ""
            }
            "$dow, ${dateFormat.format(Date(booking.startAtMillis))}"
        }
        val startStr = timeFormat.format(Date(booking.startAtMillis))
        val endStr = timeFormat.format(Date(booking.endAtMillis))
        binding.textCancelBookingTime.text = "$dayPrefix • $startStr – $endStr"

        val courtsStr = booking.items.map { it.courtName }.distinct().joinToString(", ").ifBlank { "Sân" }
        val paymentMethodStr = when (booking.finance.paymentMethod) {
            RefundPolicy.PaymentMethod.TRANSFER_DEPOSIT -> "Chuyển khoản cọc 30%"
            RefundPolicy.PaymentMethod.TRANSFER_FULL -> "Chuyển khoản trả đủ"
            RefundPolicy.PaymentMethod.AT_VENUE -> "Thanh toán tại sân"
        }
        binding.textCancelBookingSummary.text = "$courtsStr • $paymentMethodStr"

        binding.textCancelPolicy.text =
            BookingPresentation.cancellationPolicy(booking) { timeFormat.format(Date(it)) }

        if (quote != null) {
            binding.textRefundAmount.text = if (quote.refundAmount > 0) {
                getString(R.string.my_bookings_060_refund_amount, MoneyFormat.vnd(quote.refundAmount))
            } else {
                getString(R.string.my_bookings_060_refund_none)
            }
            val hoursLeft = quote.minutesUntilStart / 60
            val timeLeft = when {
                !quote.isEarlyCancel -> null
                hoursLeft >= 24 -> getString(R.string.my_bookings_060_days_left, hoursLeft / 24)
                else -> getString(R.string.my_bookings_060_hours_left, hoursLeft)
            }
            binding.textRefundExplanation.text = listOfNotNull(timeLeft, quote.policyExplanation).joinToString(" ")
        } else {
            binding.textRefundAmount.text = "Đang ước tính..."
            binding.textRefundExplanation.text = "Số tiền hoàn thực tế do máy chủ quyết định theo mốc giờ thực tế nhận yêu cầu."
        }
    }
}
