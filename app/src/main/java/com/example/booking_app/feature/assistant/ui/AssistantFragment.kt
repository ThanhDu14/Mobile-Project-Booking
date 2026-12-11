package com.example.booking_app.feature.assistant.ui

import android.app.Dialog
import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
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
import com.example.booking_app.core.assistant.AssistantMode
import com.example.booking_app.core.assistant.AssistantNavigator
import com.example.booking_app.core.session.AuthNavigator
import com.example.booking_app.databinding.FragmentAssistantBinding
import com.example.booking_app.feature.assistant.domain.AssistantInput
import com.example.booking_app.feature.assistant.domain.AssistantPhase
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.chip.Chip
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
    private var venuePicker: androidx.appcompat.app.AlertDialog? = null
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
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = requireNotNull(binding)
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            insets
        }
        val adapter = AssistantMessageAdapter(vm::open)
        b.messages.layoutManager = LinearLayoutManager(requireContext()).apply { stackFromEnd = true }
        b.messages.adapter = adapter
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
        b.login.setOnClickListener { val nav = controller(); dismiss(); authNavigator.openLogin(nav) }
        b.retryClear.setOnClickListener { vm.clearHistory() }
        mapOf(b.guideBooking to "BOOKING", b.guideQr to "QR", b.guidePayment to "PAYMENT", b.guideMap to "MAP", b.guideCancel to "CANCEL", b.guideHelp to "HELP")
            .forEach { (chip, topic) -> chip.setOnClickListener { vm.guide(topic) } }
        val playerChips = b.topics.children.toList()
        var renderedMode: AssistantMode? = null
        b.chooseVenue.setOnClickListener {
            val state = vm.uiState.value
            val choices = state.venueChoices
            if (choices.isNotEmpty()) {
                venuePicker = MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.assistant_choose_venue)
                    .setItems(choices.map { it.name }.toTypedArray()) { _, index ->
                        vm.chooseVenue(choices[index].id, state.sessionGeneration)
                    }
                    .setNegativeButton(R.string.assistant_cancel, null)
                    .show()
            }
        }
        fun send() {
            val text = b.input.text?.toString().orEmpty()
            vm.send(text)
            if (AssistantInput.valid(text)) b.input.text?.clear()
        }
        b.send.setOnClickListener { send() }
        b.input.setOnEditorActionListener { _, action, _ -> if (action == EditorInfo.IME_ACTION_SEND) { send(); true } else false }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.uiState.collect { state ->
                        if (state.initialized && !state.available && !state.accessDenied) { dismissAllowingStateLoss(); return@collect }
                        if (state.sessionGeneration != renderedSession) {
                            clearConfirmation?.dismiss(); clearConfirmation = null
                            venuePicker?.dismiss(); venuePicker = null
                            b.input.text?.clear(); renderedSession = state.sessionGeneration
                        }
                        if (renderedMode != state.mode) {
                            renderShortcuts(b, state.mode, playerChips)
                            renderedMode = state.mode
                        }
                        b.empty.isVisible = state.messages.isEmpty() && !state.accessDenied
                        val newest = state.messages.lastOrNull()?.id
                        val scroll = newest != lastMessageId
                        lastMessageId = newest
                        adapter.submitList(state.messages) { if (scroll && adapter.itemCount > 0) b.messages.scrollToPosition(adapter.itemCount - 1) }
                        b.usage.text = if (state.usage.serviceAvailable) getString(R.string.assistant_usage, state.usage.remaining, state.usage.turnLimit) else getString(R.string.assistant_unavailable)
                        b.usage.isVisible = state.mode == AssistantMode.PLAYER
                        b.loadingRow.isVisible = state.clearing || state.phase == AssistantPhase.SUBMITTING || state.phase == AssistantPhase.READING
                        b.loadingText.setText(if (state.phase == AssistantPhase.READING) R.string.assistant_reading else R.string.assistant_loading)
                        b.error.isVisible = state.error != null; b.error.text = state.error
                        b.retryClear.isVisible = state.clearFailed
                        b.chooseVenue.isVisible = state.venueChoices.isNotEmpty()
                        if (!b.chooseVenue.isVisible) { venuePicker?.dismiss(); venuePicker = null }
                        b.guestRow.isVisible = state.guest
                        b.assistantShortcutsScroll.isVisible = !state.accessDenied
                        b.composer.isVisible = !state.guest && !state.accessDenied
                        val unlocked = (state.usage.lockedUntil ?: 0) <= System.currentTimeMillis()
                        b.input.isEnabled = !state.guest && !state.clearing && !state.clearFailed && !state.historyFailed && unlocked
                        b.send.isEnabled = b.input.isEnabled
                        b.topics.children.forEach { it.isEnabled = !state.clearing && (state.mode != AssistantMode.PLAYER || state.guidesReady) }
                        b.options.isEnabled = !state.clearing && !state.accessDenied
                    }
                }
                launch {
                    vm.effects.collect { effect ->
                        viewLifecycleOwner.lifecycle.withResumed {
                            if (!vm.accepts(effect)) return@withResumed
                            if (runCatching { navigator.open(controller(), effect.action) }.isSuccess) {
                                dismiss()
                            } else {
                                vm.navigationFailed(effect, getString(R.string.assistant_navigation_error))
                            }
                        }
                    }
                }
            }
        }
        vm.refreshUsage()
        ViewCompat.requestApplyInsets(b.root)
    }

    private fun renderShortcuts(b: FragmentAssistantBinding, mode: AssistantMode, playerChips: List<View>) {
        val player = mode == AssistantMode.PLAYER
        b.assistantShortcutsScroll.retainMomentum = player
        b.search.isVisible = player
        b.bookings.isVisible = player
        b.tagline.setText(when (mode) {
            AssistantMode.PLAYER -> R.string.assistant_tagline
            AssistantMode.OWNER -> R.string.assistant_owner_tagline
            AssistantMode.ADMIN -> R.string.assistant_admin_tagline
        })
        b.welcome.setText(when (mode) {
            AssistantMode.PLAYER -> R.string.assistant_welcome
            AssistantMode.OWNER -> R.string.assistant_owner_welcome
            AssistantMode.ADMIN -> R.string.assistant_admin_welcome
        })
        b.topics.removeAllViews()
        if (player) {
            playerChips.forEach { b.topics.addView(it) }
            return
        }
        AssistantActionKind.entries.filter { it.mode == mode }.forEach { kind ->
            b.addShortcut(assistantActionLabel(kind)) { vm.open(AssistantAction(kind)) }
        }
        when (mode) {
            AssistantMode.OWNER -> {
                b.addQueryShortcut(R.string.assistant_owner_check_in_quick)
                b.addQueryShortcut(R.string.assistant_owner_calendar_quick)
                b.addShortcut(R.string.assistant_owner_check_in_help) {
                    vm.managementGuide(AssistantActionKind.OPEN_OWNER_BOOKINGS, checkIn = true)
                }
            }
            AssistantMode.ADMIN -> {
                b.addQueryShortcut(R.string.assistant_admin_applications_quick)
                b.addQueryShortcut(R.string.assistant_admin_reports_quick)
                b.addShortcut(R.string.assistant_admin_queues_help) {
                    vm.managementGuide(AssistantActionKind.OPEN_ADMIN_APPLICATIONS)
                }
            }
            AssistantMode.PLAYER -> Unit
        }
    }

    private fun FragmentAssistantBinding.addQueryShortcut(label: Int) {
        addShortcut(label) { vm.send(getString(label)) }
    }

    private fun FragmentAssistantBinding.addShortcut(label: Int, click: () -> Unit) {
        val chip = Chip(topics.context).apply {
            setText(label)
            isCheckable = false
            setEnsureMinTouchTargetSize(true)
            setOnClickListener { click() }
        }
        topics.addView(chip, ViewGroup.LayoutParams.WRAP_CONTENT, guideBooking.layoutParams.height)
    }

    override fun onDismiss(dialog: DialogInterface) {
        vm.dismissed()
        super.onDismiss(dialog)
    }

    override fun onDestroyView() {
        clearConfirmation?.dismiss(); clearConfirmation = null
        venuePicker?.dismiss(); venuePicker = null
        binding?.messages?.adapter = null
        binding = null; super.onDestroyView()
    }
    companion object { const val TAG = "dubai-assistant" }
}
