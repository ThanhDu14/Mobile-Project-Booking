package com.example.booking_app.feature.booking.ui

import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.CountDownTimer
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.booking_app.R
import com.example.booking_app.core.navigation.HoldToPaymentArgs
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.databinding.FragmentBookingConfirmBinding
import com.example.booking_app.databinding.ItemConfirmCourtSlotsBinding
import com.example.booking_app.feature.booking.data.time.ServerTimeOffsetProvider
import com.example.booking_app.feature.booking.domain.usecase.ReleaseHoldUseCase
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DecimalFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class BookingConfirmFragment : Fragment() {

    private var _binding: FragmentBookingConfirmBinding? = null
    private val binding get() = _binding!!

    @Inject
    lateinit var sessionManager: SessionManager

    @Inject
    lateinit var releaseHoldUseCase: ReleaseHoldUseCase

    @Inject
    lateinit var serverTimeOffsetProvider: ServerTimeOffsetProvider

    private var countDownTimer: CountDownTimer? = null
    private var holdArgs: HoldToPaymentArgs? = null

    // Đang ghi đơn: chặn nhả chỗ (Back, hủy, hết giờ) để lệnh nhả không chạy sau khi slot đã BOOKED
    private var isConfirming = false
    private var timeoutWhileConfirming = false
    private val currencyFormatter = DecimalFormat("#,###", java.text.DecimalFormatSymbols(Locale.GERMANY))

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBookingConfirmBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        holdArgs = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            arguments?.getParcelable("args", HoldToPaymentArgs::class.java)
        } else {
            @Suppress("DEPRECATION")
            arguments?.getParcelable("args")
        }
        val args = holdArgs ?: run {
            Toast.makeText(requireContext(), "Thiếu thông tin giữ chỗ", Toast.LENGTH_SHORT).show()
            findNavController().popBackStack()
            return
        }

        setupUI(args)

        // Bắt sự kiện nút back hệ thống (nhả hold theo US3)
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handleCancelAndRelease()
                }
            }
        )
    }

    private fun setupUI(args: HoldToPaymentArgs) {
        // 1. Thẻ cơ sở
        binding.tvConfirmVenueName.text = args.venueName.ifEmpty { "Cơ sở ${args.venueId}" }
        binding.tvConfirmVenueAddress.text = args.venueAddress.ifEmpty {
            if (args.districtName.isNotEmpty()) "${args.districtName}, TP. Hồ Chí Minh" else "TP. Hồ Chí Minh"
        }

        // Tải ảnh cơ sở thật từ photoUrl (nếu có và bắt đầu bằng http)
        if (args.photoUrl.isNotEmpty() && args.photoUrl.startsWith("http")) {
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val bitmap = withContext(Dispatchers.IO) {
                        val connection = java.net.URL(args.photoUrl).openConnection()
                        connection.connectTimeout = 3000
                        connection.readTimeout = 3000
                        connection.getInputStream().use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }
                    if (bitmap != null) {
                        binding.ivVenueImagePlaceholder.setImageBitmap(bitmap)
                        binding.ivVenueImagePlaceholder.scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                } catch (_: Exception) {
                    // Giữ placeholder mặc định nếu lỗi tải ảnh
                }
            }
        }

        // 2. Hiển thị danh sách các slot đã chọn gom theo sân (2c: định dạng ngày chuẩn T4, 28/10, bỏ hậu tố giờ chơi)
        displaySelectedSlots(args)

        binding.btnChangeSlots.setOnClickListener { handleCancelAndRelease() }

        // 3–6. Cách thanh toán, voucher và chốt đơn chuyển sang màn thanh toán spec 050 (nav_payment, T034).
        // Màn này giữ vai trò xem lại: sân/slot, đồng hồ giữ chỗ, tạm tính. Ẩn các phần cũ (ví giả lập, chọn cách
        // trả, hàng voucher) để không có hai nơi chọn cách trả.
        binding.tvPaymentSectionTitle.visibility = View.GONE
        binding.cardPaymentMethods.visibility = View.GONE
        binding.layoutWalletBalance.visibility = View.GONE
        binding.layoutVoucherRow.visibility = View.GONE

        binding.tvBreakdownSlotsLabel.text = getString(R.string.booking_breakdown_subtotal_format, args.slotIds.size)
        binding.tvBreakdownSubtotal.text = "${currencyFormatter.format(args.subtotalAmount)} đ"
        binding.tvBreakdownDiscount.text = "0 đ"
        binding.tvBreakdownTotal.text = "${currencyFormatter.format(args.subtotalAmount)} đ"

        // 7. Bottom bar: tạm tính + nút sang màn thanh toán (không nhả giữ chỗ khi rời màn).
        binding.tvBottomPaymentLabel.text = getString(R.string.payment_subtotal)
        binding.tvBottomTotalPrice.text = "${currencyFormatter.format(args.subtotalAmount)} đ"
        binding.tvBottomPaymentSubtext.visibility = View.GONE
        binding.btnConfirmBooking.text = getString(R.string.booking_continue_to_payment)
        binding.btnConfirmBooking.setOnClickListener {
            val nav = findNavController()
            if (nav.currentDestination?.id == R.id.bookingConfirmFragment) {
                nav.navigate(R.id.action_bookingConfirm_to_payment, Bundle().apply { putParcelable("args", args) })
            }
        }

        // Mũi tên back trên top bar (US3: nhả slot khi rời màn hình)
        binding.btnConfirmBack.setOnClickListener {
            handleCancelAndRelease()
        }
    }

    private fun displaySelectedSlots(args: HoldToPaymentArgs) {
        val container = binding.layoutSelectedSlotsContainer
        container.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())

        if (args.courtDetails.isNotEmpty()) {
            for (detail in args.courtDetails) {
                // Format: "$courtBadge|$courtName|$surfaceType|$dateText|$timeRangeText|$subtotal"
                val parts = detail.split("|")
                val itemBinding = ItemConfirmCourtSlotsBinding.inflate(inflater, container, false)
                val badge = if (parts.isNotEmpty()) parts[0] else "S1"
                val name = if (parts.size > 1) parts[1] else "Sân"
                val surface = if (parts.size > 2) parts[2] else ""
                val dateText = if (parts.size > 3) parts[3] else ""
                val timeRange = if (parts.size > 4) parts[4] else ""
                val subtotal = if (parts.size > 5) parts[5].toLongOrNull() ?: 0L else 0L

                itemBinding.tvCourtBadge.text = badge
                itemBinding.tvCourtName.text = if (surface.isNotEmpty()) "$name · $surface" else name
                // 2. Format: "T4, 28/10 · 06:30 – 07:00", không có hậu tố giờ chơi
                itemBinding.tvSlotDetails.text = if (dateText.isNotEmpty()) {
                    "$dateText · $timeRange"
                } else {
                    timeRange
                }
                itemBinding.tvCourtSubtotal.text = "${currencyFormatter.format(subtotal)} đ"
                container.addView(itemBinding.root)
            }
        } else {
            // Fallback: Phân tích slotId: {courtId}_{yyyyMMdd hoặc yyyy-MM-dd}_{startTime}
            val courtGroups = args.slotIds.groupBy { slotId ->
                val parts = slotId.split("_")
                if (parts.isNotEmpty()) parts[0] else "court"
            }

            var courtIndex = 1
            for ((_, courtSlotIds) in courtGroups) {
                val itemBinding = ItemConfirmCourtSlotsBinding.inflate(inflater, container, false)
                itemBinding.tvCourtBadge.text = "S$courtIndex"
                itemBinding.tvCourtName.text = "Sân $courtIndex"

                var dateText = ""
                val times = courtSlotIds.mapNotNull { id ->
                    val parts = id.split("_")
                    if (parts.size >= 3) {
                        if (dateText.isEmpty()) {
                            dateText = formatDateString(parts[1])
                        }
                        parts[2]
                    } else null
                }.sorted()

                val timeRangeText = if (times.isNotEmpty()) {
                    val start = formatHhmm(times.first())
                    val endSlotStart = times.last()
                    val end = add30Minutes(endSlotStart)
                    if (dateText.isNotEmpty()) "$dateText · $start – $end" else "$start – $end"
                } else {
                    "${courtSlotIds.size} khung giờ"
                }

                itemBinding.tvSlotDetails.text = timeRangeText
                val courtSubtotal = if (args.slotIds.isNotEmpty()) {
                    args.subtotalAmount * courtSlotIds.size / args.slotIds.size
                } else 0L
                itemBinding.tvCourtSubtotal.text = "${currencyFormatter.format(courtSubtotal)} đ"

                container.addView(itemBinding.root)
                courtIndex++
            }
        }
    }

    private fun formatDateString(dateStr: String): String {
        return try {
            val localDate = if (dateStr.length == 8 && dateStr.all { it.isDigit() }) {
                val y = dateStr.substring(0, 4).toInt()
                val m = dateStr.substring(4, 6).toInt()
                val d = dateStr.substring(6, 8).toInt()
                LocalDate.of(y, m, d)
            } else {
                LocalDate.parse(dateStr)
            }
            val dow = when (localDate.dayOfWeek) {
                DayOfWeek.MONDAY -> "T2"
                DayOfWeek.TUESDAY -> "T3"
                DayOfWeek.WEDNESDAY -> "T4"
                DayOfWeek.THURSDAY -> "T5"
                DayOfWeek.FRIDAY -> "T6"
                DayOfWeek.SATURDAY -> "T7"
                DayOfWeek.SUNDAY -> "CN"
                else -> ""
            }
            val dayMonth = String.format(Locale.US, "%02d/%02d", localDate.dayOfMonth, localDate.monthValue)
            "$dow, $dayMonth"
        } catch (e: Exception) {
            dateStr
        }
    }

    private var timeoutDialog: androidx.appcompat.app.AlertDialog? = null

    override fun onResume() {
        super.onResume()
        val args = holdArgs ?: return
        if (timeoutDialog == null) startCountdown(args.holdExpiresAtMillis)
    }

    override fun onStop() {
        countDownTimer?.cancel()
        super.onStop()
    }

    private fun startCountdown(holdExpiresAtMillis: Long) {
        countDownTimer?.cancel()
        val remainingMillis = holdExpiresAtMillis - serverTimeOffsetProvider.now()

        if (remainingMillis <= 0) {
            onCountdownTimeout()
            return
        }

        countDownTimer = object : CountDownTimer(remainingMillis, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val totalSeconds = millisUntilFinished / 1000
                val minutes = totalSeconds / 60
                val seconds = totalSeconds % 60
                val formatted = String.format(Locale.US, "%02d:%02d", minutes, seconds)
                if (_binding != null) {
                    binding.tvCountdownText.text = "Đang giữ chỗ cho bạn. Hoàn tất trước khi hết giờ."
                    binding.tvCountdownDigits.text = formatted
                    binding.tvBottomCountdown.text = formatted
                }
            }

            override fun onFinish() {
                if (_binding != null) {
                    onCountdownTimeout()
                }
            }
        }.start()
    }

    private fun onCountdownTimeout() {
        countDownTimer?.cancel()
        if (!isAdded) return
        if (isConfirming) {
            timeoutWhileConfirming = true
            return
        }

        timeoutDialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.booking_confirm_timeout_title)
            .setMessage(R.string.booking_confirm_timeout_message)
            .setPositiveButton(R.string.booking_confirm_timeout_ok) { dialog, _ ->
                dialog.dismiss()
                releaseHoldSilently()
                findNavController().popBackStack()
            }
            .setCancelable(false)
            .show()
    }

    private fun handleCancelAndRelease() {
        if (isConfirming) {
            Toast.makeText(requireContext(), R.string.booking_confirm_in_progress, Toast.LENGTH_SHORT).show()
            return
        }
        countDownTimer?.cancel()
        releaseHoldSilently()
        findNavController().popBackStack()
    }

    private fun releaseHoldSilently() {
        val args = holdArgs ?: return
        val userId = sessionManager.currentUid() ?: return
        // Popping the fragment cancels its own scope before Firestore can finish.
        findNavController().previousBackStackEntry?.savedStateHandle?.set("holdReleased", true)
        val release = releaseHoldUseCase
        requireActivity().lifecycleScope.launch {
            release(args.venueId, args.slotIds.toList(), userId, args.bookingId)
        }
    }

    private fun formatHhmm(hhmm: String): String {
        if (hhmm.length < 4) return hhmm
        return "${hhmm.substring(0, 2)}:${hhmm.substring(2, 4)}"
    }

    private fun add30Minutes(hhmm: String): String {
        if (hhmm.length < 4) return hhmm
        val h = hhmm.substring(0, 2).toIntOrNull() ?: return hhmm
        val m = hhmm.substring(2, 4).toIntOrNull() ?: return hhmm
        val totalM = h * 60 + m + 30
        val newH = (totalM / 60) % 24
        val newM = totalM % 60
        return String.format(Locale.US, "%02d:%02d", newH, newM)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        countDownTimer?.cancel()
        countDownTimer = null
        timeoutDialog?.dismiss()
        timeoutDialog = null
        holdArgs = null
        _binding = null
    }

    private companion object {
        const val DISABLED_PAYMENT_ALPHA = 0.45f
    }

}
