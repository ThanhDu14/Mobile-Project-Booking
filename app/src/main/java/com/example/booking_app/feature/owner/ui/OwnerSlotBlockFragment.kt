package com.example.booking_app.feature.owner.ui

import java.time.format.DateTimeFormatter
import java.time.LocalDate
import androidx.navigation.fragment.findNavController
import androidx.core.widget.doAfterTextChanged
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.booking_app.R
import com.example.booking_app.core.ui.FormDateTime
import com.example.booking_app.core.ui.bindDateInput
import com.example.booking_app.core.ui.bindTimeInput
import com.example.booking_app.core.ui.readFormDate
import com.example.booking_app.core.ui.readFormTime
import com.example.booking_app.core.ui.showFormError
import com.example.booking_app.core.ui.keepFormAboveKeyboard
import com.example.booking_app.databinding.FragmentOwnerSlotBlockBinding
import com.example.booking_app.feature.owner.domain.SlotBlockInput
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import com.google.android.material.chip.Chip

@AndroidEntryPoint
class OwnerSlotBlockFragment : Fragment(R.layout.fragment_owner_slot_block) {
    private var _binding: FragmentOwnerSlotBlockBinding? = null
    private val binding get() = checkNotNull(_binding)
    private val viewModel: OwnerSlotBlockViewModel by viewModels()
    private lateinit var gridAdapter: OwnerSlotGridAdapter
    private var renderedCourts: List<com.example.booking_app.feature.owner.domain.model.OwnerCourt> = emptyList()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.keepFormAboveKeyboard()
        _binding = FragmentOwnerSlotBlockBinding.bind(view)

        val reasons = arrayOf(getString(R.string.owner_reason_maintenance),getString(R.string.owner_reason_event),getString(R.string.owner_reason_walk_in))
        val reasonAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, reasons)
        binding.reason.setAdapter(reasonAdapter)

        gridAdapter = OwnerSlotGridAdapter { item ->
            viewModel.toggleSlotSelection(item.slotId)
        }
        binding.slotGrid.apply {
            layoutManager = GridLayoutManager(requireContext(), 4)
            adapter = gridAdapter
            layoutAnimation = null // lưới nhiều ô: hiện lần lượt từng ô sẽ quá lâu
        }

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        bindDateInput(binding.date)
        bindTimeInput(binding.startTime)
        bindTimeInput(binding.endTime)
        val initialDate = viewModel.uiState.value.selectedDate
        binding.date.setText(parseRawDate(initialDate)?.format(FormDateTime.dateFormat))
        binding.date.doAfterTextChanged { text ->
            FormDateTime.date(text)?.let { viewModel.selectDate(it.format(RAW_DATE)) }
        }

        binding.reason.setOnItemClickListener { _, _, position, _ ->
            val selected = listOf("MAINTENANCE","EVENT","WALK_IN").getOrElse(position) { "MAINTENANCE" }
            viewModel.setReason(selected)
        }

        binding.preview.setOnClickListener {
            viewModel.updateForm(readForm() ?: return@setOnClickListener)
            viewModel.preview()
        }
        binding.submit.setOnClickListener {
            viewModel.updateForm(readForm() ?: return@setOnClickListener)
            viewModel.submit()
        }
        binding.lockSelected.setOnClickListener {
            if (binding.date.readFormDate() != null) viewModel.lockSelectedSlots()
        }
        binding.unlockSelected.setOnClickListener {
            if (binding.date.readFormDate() != null) viewModel.unlockSelectedSlots()
        }
        binding.retry.setOnClickListener {
            viewModel.retryAfterRefresh()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun readForm(): SlotBlockInput? {
        val date = binding.date.readFormDate()
        val start = binding.startTime.readFormTime()
        val end = binding.endTime.readFormTime()
        if (date == null || start == null || end == null) return null
        val validStart = start.minute in setOf(0, 30)
        val validEnd = end.minute in setOf(0, 30)
        if (!validStart) binding.startTime.showFormError(R.string.form_half_hour)
        if (!validEnd) binding.endTime.showFormError(R.string.form_half_hour)
        if (!validStart || !validEnd) return null
        if (end <= start) {
            binding.endTime.showFormError(R.string.form_invalid_time_range)
            return null
        }
        return SlotBlockInput(
            courtId = viewModel.uiState.value.courtId,
            date = date.format(RAW_DATE),
            startTime = start.format(FormDateTime.slotTimeFormat),
            endTime = end.format(FormDateTime.slotTimeFormat),
            reason = viewModel.uiState.value.selectedReason,
        )
    }

    private fun render(state: OwnerSlotBlockUiState) {
        if (renderedCourts != state.courts) {
            renderedCourts=state.courts
            binding.courtChoices.removeAllViews()
            state.courts.forEach { court -> binding.courtChoices.addView(Chip(requireContext()).apply {
                text=court.name;isCheckable=true;isChecked=court.id==state.courtId
                setOnClickListener { viewModel.selectCourt(court.id) }
            }) }
        }
        binding.progress.visibility = if (state.isSubmitting || state.isLoadingGrid) View.VISIBLE else View.GONE
        binding.stale.visibility = if (state.isStale) View.VISIBLE else View.GONE
        binding.offline.visibility = if (state.isOffline) View.VISIBLE else View.GONE
        binding.message.text = state.error ?: state.message.orEmpty()
        binding.slotIds.text = if (state.slotIds.isEmpty()) "" else getString(R.string.owner_slot_preview_count,state.slotIds.size)
        binding.retry.visibility = if (state.isStale) View.VISIBLE else View.GONE

        val canOperate = !state.isOffline && !state.isSubmitting && !state.isStale
        binding.submit.isEnabled = canOperate
        binding.lockSelected.isEnabled = canOperate
        binding.unlockSelected.isEnabled = canOperate

        if (binding.reason.text.isNullOrEmpty() && state.selectedReason.isNotEmpty()) {
            binding.reason.setText(getString(when(state.selectedReason) {"EVENT"->R.string.owner_reason_event;"WALK_IN"->R.string.owner_reason_walk_in;else->R.string.owner_reason_maintenance}), false)
        }

        gridAdapter.submitList(state.gridSlots)
    }

    private fun parseRawDate(raw: String): LocalDate? = runCatching { LocalDate.parse(raw, RAW_DATE) }.getOrNull()

    private companion object {
        val RAW_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
