package com.example.booking_app.feature.booking_management.ui

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.booking_app.R
import com.example.booking_app.core.format.MoneyFormat
import com.example.booking_app.databinding.SheetBookingActionsBinding
import com.example.booking_app.feature.booking.data.time.ServerTimeOffsetProvider
import com.example.booking_app.feature.booking_management.domain.*
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class RecurringGroupSheet : BottomSheetDialogFragment(R.layout.sheet_booking_actions) {
    @Inject lateinit var observe: ObserveBookingGroupUseCase
    @Inject lateinit var cancel: CancelRemainingGroupUseCase
    @Inject lateinit var clock: ServerTimeOffsetProvider
    private var sending = false
    private var confirmation: androidx.appcompat.app.AlertDialog? = null
    private var receipt: String? = null
    private var requestId = UUID.randomUUID().toString()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ui = SheetBookingActionsBinding.bind(view)
        val id = requireNotNull(requireArguments().getString("groupId"))
        requestId = savedInstanceState?.getString("requestId") ?: requestId
        receipt = savedInstanceState?.getString("receipt")
        ui.title.text = "Lịch đặt theo tuần"
        ui.message.text = "Đang kiểm tra lịch…"
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                clock.ensureSynced()
                observe(id).catch {
                    ui.actions.removeAllViews()
                    ui.message.text = "Chưa xác minh được toàn bộ lịch. Hãy mở lại khi có mạng."
                }.collect { group ->
                    confirmation?.dismiss()
                    if (group != null) render(ui, group)
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("requestId", requestId)
        outState.putString("receipt", receipt)
    }

    override fun onDestroyView() {
        confirmation?.dismiss()
        confirmation = null
        super.onDestroyView()
    }

    private fun render(ui: SheetBookingActionsBinding, group: RecurringBookingGroup) {
        val now = clock.now()
        val format = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("Asia/Ho_Chi_Minh"))
        val quotes = mutableListOf<RefundPolicy.Result>()
        ui.actions.removeAllViews()
        for (row in group.sessions) {
            val quote = RefundPolicy.calculate(row.status, row.finance.paymentMethod, row.finance.paidAmount,
                now, row.startAtMillis, row.checkedInAtMillis != null)
            val badge = BookingPresentation.badge(BookingPresentation.phase(row, now))
            ui.actions.addView(TextView(requireContext()).apply {
                text = "${format.format(Instant.ofEpochMilli(row.startAtMillis))} · $badge\n" +
                    "${row.items.first().courtName} · Đã trả ${MoneyFormat.vnd(row.finance.paidAmount)}\n" +
                    (quote?.let { "Dự kiến hoàn ${MoneyFormat.vnd(it.refundAmount)}" } ?: "") + "\n"
            })
            if (quote != null) {
                quotes.add(quote)
                ui.actions.addView(MaterialButton(requireContext()).apply {
                    text = "Hủy buổi ${format.format(Instant.ofEpochMilli(row.startAtMillis))}"
                    setOnClickListener {
                        if (sending) return@setOnClickListener
                        requireParentFragment().findNavController().navigate(R.id.cancelBookingFragment,
                            bundleOf("bookingId" to row.bookingId))
                        dismiss()
                    }
                })
            }
        }
        ui.message.text = receipt ?: "${group.sessions.size} buổi · ${quotes.size} buổi có thể hủy"
        if (quotes.isEmpty()) return
        ui.actions.addView(MaterialButton(requireContext()).apply {
            text = "Hủy ${quotes.size} buổi còn lại"
            setOnClickListener {
                if (sending) return@setOnClickListener
                val reason = EditText(context).apply { hint = "Lý do hủy" }
                val dialog = MaterialAlertDialogBuilder(context)
                    .setTitle("Hủy ${quotes.size} buổi còn lại?")
                    .setMessage("Dự kiến hoàn ${MoneyFormat.vnd(quotes.sumOf { it.refundAmount })}, " +
                        "phạt ${MoneyFormat.vnd(quotes.sumOf { it.penaltyAmount })}. " +
                        "Máy chủ tính lại từng buổi khi nhận yêu cầu. Chủ sân chuyển trả tiền sau.")
                    .setView(reason).setNegativeButton("Giữ lịch", null).setPositiveButton("Xác nhận hủy", null).show()
                confirmation = dialog
                dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                    val value = reason.text.toString().trim()
                    if (value.length !in 1..250) {
                        reason.error = "Nhập từ 1 đến 250 ký tự"
                    } else {
                        dialog.dismiss()
                        submit(ui, CancelGroupRequest(group.recurringGroupId, value, requestId))
                    }
                }
            }
        })
    }

    private fun submit(ui: SheetBookingActionsBinding, request: CancelGroupRequest) {
        if (sending) return
        sending = true
        ui.message.text = "Đang gửi yêu cầu…"
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val result = cancel(request)
                ui.actions.removeAllViews()
                receipt = if (result.refundAmount > 0) "Đã hủy. Chờ chủ sân hoàn ${MoneyFormat.vnd(result.refundAmount)}."
                    else "Đã hủy. Không phát sinh tiền hoàn."
                ui.message.text = receipt
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ui.message.text = "Chưa xác nhận được kết quả. Kiểm tra lịch trước khi thử lại."
            } finally {
                sending = false
            }
        }
    }
}
