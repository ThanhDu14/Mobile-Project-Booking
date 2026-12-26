package com.example.booking_app.feature.booking.ui

import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.booking_app.R
import com.example.booking_app.core.navigation.HoldToPaymentArgs
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.databinding.FragmentBookingRecurringConfirmBinding
import com.example.booking_app.feature.booking.data.time.ServerTimeOffsetProvider
import com.example.booking_app.feature.booking.domain.model.RecurringSession
import com.example.booking_app.feature.booking.domain.usecase.ReleaseRecurringHoldUseCase
import com.example.booking_app.feature.booking.ui.adapter.RecurringSessionSummaryAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class BookingRecurringConfirmFragment : Fragment() {

    private var _binding: FragmentBookingRecurringConfirmBinding? = null
    private val binding get() = _binding!!

    @Inject
    lateinit var sessionManager: SessionManager

    @Inject
    lateinit var releaseRecurringHoldUseCase: ReleaseRecurringHoldUseCase

    @Inject
    lateinit var serverTimeOffsetProvider: ServerTimeOffsetProvider

    private var countDownTimer: CountDownTimer? = null
    private var holdArgs: HoldToPaymentArgs? = null
    private lateinit var summaryAdapter: RecurringSessionSummaryAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBookingRecurringConfirmBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        holdArgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arguments?.getParcelable("args", HoldToPaymentArgs::class.java)
        } else {
            @Suppress("DEPRECATION")
            arguments?.getParcelable("args")
        }

        val args = holdArgs
        val rows = args?.let { runCatching { it.courtDetails.map(SessionRow::fromDetail) }.getOrNull() }
        if (args == null || rows.isNullOrEmpty() || rows.size != args.totalSessions ||
            rows.sumOf { it.price } != args.subtotalAmount
        ) {
            Toast.makeText(requireContext(), "Thiếu thông tin chu kỳ đặt sân", Toast.LENGTH_SHORT).show()
            findNavController().popBackStack()
            return
        }

        setupBackPressHandler()
        setupUI(args, rows)
        startCountdown(args)
    }

    private fun setupBackPressHandler() {
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    confirmCancelAndRelease()
                }
            }
        )

        binding.toolbar.setNavigationOnClickListener {
            confirmCancelAndRelease()
        }

        binding.btnCancelHold.setOnClickListener {
            confirmCancelAndRelease()
        }

        // Spec 050 (T034): chốt cả nhóm ở màn thanh toán; giữ chỗ không bị nhả khi rời màn này.
        binding.btnContinueToPayment.setOnClickListener {
            val args = holdArgs ?: return@setOnClickListener
            val nav = findNavController()
            if (nav.currentDestination?.id == R.id.bookingRecurringConfirmFragment) {
                nav.navigate(R.id.action_recurringConfirm_to_payment, Bundle().apply { putParcelable("args", args) })
            }
        }
    }

    private fun setupUI(args: HoldToPaymentArgs, sessions: List<SessionRow>) {
        binding.tvVenueName.text = args.venueName.ifEmpty { "Cơ sở ${args.venueId}" }
        binding.tvRecurringScheduleOverview.text = "${args.totalSessions} buổi đặt cố định"

        summaryAdapter = RecurringSessionSummaryAdapter()
        binding.rvConfirmSessions.layoutManager = LinearLayoutManager(requireContext())
        binding.rvConfirmSessions.adapter = summaryAdapter

        summaryAdapter.submitList(sessions)

        binding.tvSessionsListHeader.text = getString(R.string.recurring_sessions_list_title, args.totalSessions)
        binding.tvConfirmTotalSessions.text = "${args.totalSessions} buổi"

        val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
        binding.tvConfirmSubtotal.text = "${formatter.format(args.subtotalAmount)} đ"

        val deposit = args.depositAmount
        binding.tvConfirmDeposit.text = "${formatter.format(deposit)} đ"
    }

    private fun startCountdown(args: HoldToPaymentArgs) {
        val millisRemaining = (args.holdExpiresAtMillis - serverTimeOffsetProvider.now()).coerceAtLeast(0L)

        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(millisRemaining, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                if (_binding == null) return
                val totalSec = millisUntilFinished / 1000L
                val minutes = totalSec / 60L
                val seconds = totalSec % 60L
                val formatted = String.format(Locale.US, "%02d:%02d", minutes, seconds)
                binding.tvCountdownTimer.text = getString(R.string.recurring_timer_banner, formatted)
            }

            override fun onFinish() {
                if (_binding == null) return
                binding.tvCountdownTimer.text = getString(R.string.recurring_timer_banner, "00:00")
                Toast.makeText(
                    requireContext(),
                    "Hết thời gian giữ chỗ (5 phút)",
                    Toast.LENGTH_LONG
                ).show()
                executeReleaseHold()
                findNavController().popBackStack()
            }
        }.start()
    }

    private fun confirmCancelAndRelease() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.recurring_cancel_dialog_title)
            .setMessage(R.string.recurring_cancel_dialog_message)
            .setPositiveButton(R.string.booking_dialog_confirm) { _, _ ->
                executeReleaseHold()
                findNavController().popBackStack()
            }
            .setNegativeButton(R.string.booking_dialog_cancel, null)
            .show()
    }

    private fun executeReleaseHold() {
        countDownTimer?.cancel()
        countDownTimer = null

        val args = holdArgs ?: return
        val userId = sessionManager.currentUid() ?: ""
        if (userId.isNotEmpty()) {
            // Màn xác nhận được pop ngay. Giữ giao dịch nhả chỗ sống qua onDestroyView.
            val release = releaseRecurringHoldUseCase
            requireActivity().lifecycleScope.launch {
                release(
                    recurringGroupId = args.bookingId,
                    slotIds = args.slotIds.toList(),
                    userId = userId
                )
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        countDownTimer?.cancel()
        countDownTimer = null
        _binding = null
    }
}
