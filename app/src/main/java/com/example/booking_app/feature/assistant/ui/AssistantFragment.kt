package com.example.booking_app.feature.assistant.ui

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withResumed
import androidx.navigation.fragment.NavHostFragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.booking_app.R
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.core.assistant.AssistantNavigator
import com.example.booking_app.feature.booking.ui.BookingSlotGridFragment
import com.example.booking_app.core.session.AuthNavigator
import com.example.booking_app.databinding.FragmentAssistantBinding
import com.example.booking_app.feature.assistant.domain.AssistantPhase
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AssistantFragment : DialogFragment() {
    private var binding: FragmentAssistantBinding? = null
    private val vm: AssistantViewModel by activityViewModels()
    @Inject lateinit var navigator: AssistantNavigator
    @Inject lateinit var authNavigator: AuthNavigator
    private var lastMessageId: String? = null
    private var clearConfirmation: androidx.appcompat.app.AlertDialog? = null
    private var gridConfirmation: androidx.appcompat.app.AlertDialog? = null
    private var renderedSession = -1L
    override fun onCreateDialog(savedInstanceState: Bundle?) = Dialog(requireContext(), R.style.Theme_Bookingapp).apply {
        window?.let { WindowCompat.setDecorFitsSystemWindows(it, false) }
    }
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        FragmentAssistantBinding.inflate(inflater, container, false).also { binding = it }.root
    override fun onStart() {
        super.onStart()
        dialog?.window?.apply { setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT); setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE) }
    }
    private fun controller() = (requireActivity().supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment).navController
    private fun activeGrid(): BookingSlotGridFragment? {
        val host = requireActivity().supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as? NavHostFragment
        return host?.childFragmentManager?.primaryNavigationFragment as? BookingSlotGridFragment
    }

    private fun openCard(action: AssistantAction) {
        val grid = activeGrid()
        if (grid == null || action.kind != AssistantActionKind.OPEN_BOOKING_GRID) {
            vm.open(action)
            return
        }
        if (grid.holdInProgress()) {
            Toast.makeText(requireContext(), R.string.assistant_grid_hold, Toast.LENGTH_LONG).show()
            return
        }
        val generation = vm.uiState.value.sessionGeneration
        gridConfirmation = MaterialAlertDialogBuilder(requireContext())
            .setMessage(R.string.assistant_grid_keep)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.assistant_booking_grid) { _, _ ->
                if (vm.uiState.value.sessionGeneration == generation && activeGrid() === grid && !grid.holdInProgress())
                    vm.open(action)
            }.show()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = requireNotNull(binding)
        b.bindAssistantComposer(vm::send)
        val adapter = AssistantMessageAdapter(::openCard)
        b.messages.layoutManager = LinearLayoutManager(requireContext()).apply { stackFromEnd = true }
        b.messages.adapter = adapter
        val guideCount = b.topics.childCount
        var shownReplies = emptyList<String>()
        var showingCheck = false
        fun updateReplies(replies: List<String>, check: Boolean) {
            if (shownReplies == replies && showingCheck == check) return
            shownReplies = replies
            showingCheck = check
            if (b.topics.childCount > guideCount) b.topics.removeViews(0, b.topics.childCount - guideCount)
            val labels = if (check) listOf(getString(R.string.assistant_check_pending)) else replies
            labels.forEachIndexed { index, label ->
                val chip = Chip(requireContext()).apply {
                    text = label
                    isCheckable = false
                    setEnsureMinTouchTargetSize(true)
                    setOnClickListener {
                        if (check) vm.checkPending() else vm.send(label)
                    }
                }
                b.topics.addView(chip, index)
            }
            b.topicScroll.scrollTo(0, 0)
        }
        b.close.setOnClickListener { dismiss() }
        b.options.setOnClickListener {
            PopupMenu(requireContext(), b.options).apply {
                inflate(R.menu.menu_assistant)
                setOnMenuItemClickListener { item ->
                    when (item.itemId) {
                        R.id.assistantNewConversation -> vm.newConversation()
                        R.id.assistantClearHistory -> {
                            val session = vm.uiState.value.sessionGeneration
                            clearConfirmation = MaterialAlertDialogBuilder(requireContext())
                                .setTitle(R.string.assistant_clear).setMessage(R.string.assistant_clear_question)
                                .setNegativeButton(R.string.assistant_cancel, null)
                                .setPositiveButton(R.string.assistant_clear_confirm) { _, _ -> vm.clearHistory(session) }.show()
                        }
                    }
                    true
                }; show()
            }
        }
        b.search.setOnClickListener { vm.open(AssistantAction(AssistantActionKind.OPEN_SEARCH)) }
        b.bookings.setOnClickListener { vm.open(AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)) }
        b.manualSearch.setOnClickListener { vm.open(AssistantAction(AssistantActionKind.OPEN_SEARCH)) }
        b.manualBookings.setOnClickListener { vm.open(AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)) }
        b.login.setOnClickListener { val nav = controller(); dismiss(); authNavigator.openLogin(nav) }
        b.retryClear.setOnClickListener { vm.clearHistory() }
        mapOf(b.guideBooking to "BOOKING", b.guideQr to "QR", b.guidePayment to "PAYMENT", b.guideMap to "MAP", b.guideCancel to "CANCEL", b.guideHelp to "HELP")
            .forEach { (chip, topic) -> chip.setOnClickListener { vm.guide(topic) } }
        b.retryQuestion.setOnClickListener {
            val pending = vm.uiState.value
            val question = pending.retryText ?: return@setOnClickListener
            MaterialAlertDialogBuilder(requireContext())
                .setMessage(R.string.assistant_retry_cost)
                .setNegativeButton(R.string.assistant_cancel, null)
                .setPositiveButton(R.string.assistant_retry_question) { _, _ ->
                    val latest = vm.uiState.value
                    if (latest.sessionGeneration == pending.sessionGeneration && latest.retryEnabled && latest.retryText == question) vm.send(question)
                }.show()
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.uiState.collect { state ->
                        if (state.initialized && !state.available) { dismissAllowingStateLoss(); return@collect }
                        if (state.sessionGeneration != renderedSession) {
                            // Drop previous-session rows immediately, including pending list diffs and exit animations.
                            if (renderedSession != -1L) {
                                b.messages.adapter = null
                                adapter.submitList(null)
                                b.messages.adapter = adapter
                                lastMessageId = null
                            }
                            clearConfirmation?.dismiss(); clearConfirmation = null
                            gridConfirmation?.dismiss(); gridConfirmation = null
                            b.input.text?.clear(); renderedSession = state.sessionGeneration
                        }
                        b.empty.isVisible = state.messages.isEmpty()
                        val newest = state.messages.lastOrNull()?.id
                        val scroll = newest != lastMessageId
                        lastMessageId = newest
                        adapter.submitList(state.messages) {
                            // Đầu câu trả lời nằm trên cùng: kết quả dài không che đáp án.
                            if (scroll && adapter.itemCount > 0) (b.messages.layoutManager as LinearLayoutManager)
                                .scrollToPositionWithOffset(adapter.itemCount - 1, 0)
                        }
                        val until = state.usage.lockedUntil ?: 0L
                        val unlocked = until <= System.currentTimeMillis()
                        b.usage.text = when {
                            !unlocked -> getString(R.string.assistant_locked_time, android.text.format.DateFormat.getTimeFormat(requireContext()).format(java.util.Date(until)))
                            !state.usageKnown && state.usageUnavailable -> getString(R.string.assistant_usage_unknown)
                            !state.usageKnown -> getString(R.string.assistant_usage_loading)
                            state.usage.tokensUsed.toLong() + state.usage.reservedTokens >= state.usage.tokenLimit ->
                                getString(R.string.assistant_token_limit)
                            state.usage.remaining == 0 -> getString(R.string.assistant_personal_limit)
                            state.usage.serviceAvailable -> getString(R.string.assistant_usage, state.usage.remaining, state.usage.turnLimit)
                            else -> getString(R.string.assistant_unavailable)
                        }
                        // Chỉ báo lượt khi sắp hết hoặc có vấn đề.
                        b.usage.isVisible = !state.guest && state.usageKnown && (!unlocked || !state.usage.serviceAvailable ||
                            state.usage.remaining <= LOW_USAGE || state.usage.tokensUsed + state.usage.reservedTokens >= state.usage.tokenLimit)
                        updateReplies(state.suggestions.takeIf { unlocked && !state.guest }.orEmpty(), state.canCheckPending)
                        // Chủ đề gợi ý chỉ dành cho lúc chưa hỏi gì; khi đang chat chỉ hiện lựa chọn cho câu bot hỏi lại.
                        val starting = state.messages.isEmpty() || state.guest
                        for (i in 0 until b.topics.childCount) b.topics.getChildAt(i).isVisible = starting || i < b.topics.childCount - guideCount
                        b.topicScroll.isVisible = starting || b.topics.childCount > guideCount
                        b.renderAssistantStatus(state)
                        b.guestRow.isVisible = state.guest; b.composer.isVisible = !state.guest
                        b.input.isEnabled = !state.guest && !state.clearing && !state.clearFailed && !state.historyFailed && unlocked
                        b.send.isEnabled = b.input.isEnabled && !b.loadingRow.isVisible
                        for (i in 0 until b.topics.childCount) b.topics.getChildAt(i).isEnabled =
                            (i < b.topics.childCount - guideCount || state.guidesReady) && !b.loadingRow.isVisible
                        b.options.isEnabled = !state.clearing
                    }
                }
                launch {
                    vm.effects.collect { effect ->
                        viewLifecycleOwner.lifecycle.withResumed {
                            if (vm.accepts(effect)) {
                                if (effect.action.kind == AssistantActionKind.OPEN_BOOKING_GRID && activeGrid()?.holdInProgress() == true) {
                                    Toast.makeText(requireContext(), R.string.assistant_grid_hold, Toast.LENGTH_LONG).show()
                                    return@withResumed
                                }
                                val nav = controller(); dismiss()
                                runCatching { navigator.open(nav, effect.action) }.onFailure { Toast.makeText(requireContext().applicationContext, R.string.assistant_navigation_error, Toast.LENGTH_SHORT).show() }
                            }
                        }
                    }
                }
            }
        }
        vm.refreshUsage()
        ViewCompat.requestApplyInsets(b.root)
    }
    override fun onDestroyView() {
        clearConfirmation?.dismiss(); clearConfirmation = null
        gridConfirmation?.dismiss(); gridConfirmation = null
        binding?.messages?.adapter = null
        binding = null; super.onDestroyView()
    }
    companion object {
        const val TAG = "dubai-assistant"
        private const val LOW_USAGE = 3
    }
}


/** Keep the editor and the send button on the same path, including during a pending reply. */
internal fun FragmentAssistantBinding.bindAssistantComposer(submit: (String) -> Boolean) {
    ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
        view.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
        insets
    }
    send.setOnClickListener {
        if (send.isEnabled && input.isEnabled && submit(input.text?.toString().orEmpty())) {
            input.text?.clear()
        }
    }
    input.setOnEditorActionListener { _, action, _ ->
        if (action != EditorInfo.IME_ACTION_SEND) return@setOnEditorActionListener false
        if (send.isEnabled && input.isEnabled) send.performClick()
        true
    }
}

internal fun FragmentAssistantBinding.renderAssistantStatus(state: AssistantUiState) {
    loadingRow.isVisible = state.clearing || state.phase == AssistantPhase.SUBMITTING || state.phase == AssistantPhase.READING
    loadingText.setText(if (state.phase == AssistantPhase.READING) R.string.assistant_reading else R.string.assistant_loading)
    error.isVisible = state.error != null || state.notice != null
    error.text = state.notice?.let { root.context.getString(it) } ?: state.error
    manualActions.isVisible = state.phase == AssistantPhase.FAILED && !state.guest && !state.clearing
    retryQuestion.isVisible = state.retryText != null && !state.guest
    retryQuestion.isEnabled = state.retryEnabled
    retryClear.isVisible = state.clearFailed
}
