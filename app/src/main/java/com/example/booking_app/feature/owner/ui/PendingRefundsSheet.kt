package com.example.booking_app.feature.owner.ui

import android.os.Bundle
import android.view.View
import android.widget.TextView
import com.example.booking_app.R
import androidx.lifecycle.lifecycleScope
import com.example.booking_app.core.format.MoneyFormat
import com.example.booking_app.databinding.SheetBookingActionsBinding
import com.example.booking_app.feature.owner.domain.OwnerRefundRepository
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PendingRefundsSheet : BottomSheetDialogFragment(R.layout.sheet_booking_actions) {
    @Inject lateinit var refunds: OwnerRefundRepository

    private var confirmation: androidx.appcompat.app.AlertDialog? = null

    override fun onDestroyView() {
        confirmation?.dismiss()
        confirmation = null
        super.onDestroyView()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ui = SheetBookingActionsBinding.bind(view)
        ui.title.setText(R.string.pending_refunds)
        refresh(ui)
    }

    private fun refresh(ui: SheetBookingActionsBinding, markId: String? = null) {
        val venueId = requireNotNull(requireArguments().getString("venueId"))
        ui.actions.removeAllViews()
        ui.message.text = "Đang đối chiếu khoản hoàn…"
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                if (markId != null) refunds.mark(markId)
                val rows = refunds.pending(venueId)
                ui.message.text = if (rows.isEmpty()) "Không còn khoản cần hoàn."
                    else "Chỉ xác nhận sau khi đã chuyển trả. Nút xác nhận không chuyển tiền."
                for (row in rows) {
                    val reason = when (row.reason) {
                        "APPROVAL_TIMEOUT" -> "Quá hạn duyệt"
                        "CANCELLED" -> "Hủy đơn"
                        "REJECTED" -> "Từ chối đơn"
                        "LATE_TRANSFER" -> "Chuyển khoản muộn"
                        "AMOUNT_MISMATCH" -> "Sai số tiền"
                        else -> row.reason
                    }
                    val summary = "${MoneyFormat.vnd(row.amount)} · $reason\nNgười chơi ${row.userId}\nMã hoàn ${row.id}"
                    ui.actions.addView(TextView(requireContext()).apply { text = summary })
                    ui.actions.addView(MaterialButton(requireContext()).apply {
                        text = "Đã hoàn tiền"
                        setOnClickListener {
                            confirmation = MaterialAlertDialogBuilder(context).setTitle("Đã chuyển trả khoản này?")
                                .setMessage(summary).setNegativeButton("Quay lại", null)
                                .setPositiveButton("Đã chuyển trả") { _, _ -> refresh(ui, row.id) }.show()
                        }
                    })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ui.message.text = "Chưa đối chiếu được. Tải lại trước khi xử lý, tránh chuyển tiền hai lần."
                ui.actions.addView(MaterialButton(requireContext()).apply {
                    text = "Tải lại"
                    setOnClickListener { refresh(ui) }
                })
            }
        }
    }
}
