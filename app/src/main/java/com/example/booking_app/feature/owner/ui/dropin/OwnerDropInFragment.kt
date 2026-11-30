package com.example.booking_app.feature.owner.ui.dropin

import androidx.core.content.ContextCompat
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.booking_app.R
import com.example.booking_app.databinding.FragmentOwnerDropinBinding
import com.example.booking_app.databinding.ItemOwnerDropinSessionBinding
import com.example.booking_app.feature.owner.domain.dropin.OwnerDropInSession
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import java.text.NumberFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

@AndroidEntryPoint
class OwnerDropInFragment : Fragment(R.layout.fragment_owner_dropin) {
    private val viewModel: OwnerDropInViewModel by viewModels()
    private var _binding: FragmentOwnerDropinBinding? = null
    private val binding get() = checkNotNull(_binding)
    private var venueId: String? = null
    private var venueCount = -1
    private var settingVenue = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentOwnerDropinBinding.bind(view)
        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        binding.refresh.setOnClickListener { viewModel.refresh() }
        binding.createSession.setOnClickListener { findNavController().navigate(R.id.action_ownerDropIn_to_form,
            Bundle().apply { putString("venueId", viewModel.uiState.value.selectedVenueId) }) }
        binding.venueSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!settingVenue) viewModel.uiState.value.venues.getOrNull(position)?.id?.let(viewModel::selectVenue)
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) viewModel.refresh()
    }

    override fun onDestroyView() {
        // View mới cần gán lại adapter cho ô chọn cơ sở.
        venueId = null
        venueCount = -1
        _binding = null
        super.onDestroyView()
    }

    private fun render(state: OwnerDropInUiState) {
        binding.loading.isVisible = state.isLoading
        binding.errorText.isVisible = !state.isLoading && state.error != null
        binding.errorText.text = state.error?.let { error ->
            if (error.contains("Hợp đồng đọc", true)) getString(R.string.owner_dropin_contract_error) else error
        }
        binding.emptyText.isVisible = !state.isLoading && state.error == null && state.isEmpty
        binding.sessionScroll.isVisible = !state.isLoading && state.error == null && state.sessions.isNotEmpty()
        renderVenues(state)
        if (binding.sessionScroll.isVisible) renderSessions(state.sessions)
        state.completedMessage?.let { Snackbar.make(binding.root, it, Snackbar.LENGTH_SHORT).show() }
    }

    private fun renderVenues(state: OwnerDropInUiState) {
        if (venueId == state.selectedVenueId && venueCount == state.venues.size) return
        venueId = state.selectedVenueId
        venueCount = state.venues.size
        settingVenue = true
        binding.venueSpinner.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, state.venues.map { it.name })
        val index = state.venues.indexOfFirst { it.id == state.selectedVenueId }
        if (index >= 0) binding.venueSpinner.setSelection(index, false)
        settingVenue = false
    }

    private fun renderSessions(sessions: List<OwnerDropInSession>) {
        binding.sessionList.removeAllViews()
        sessions.sortedBy { it.startAt }.forEach { session ->
            val row = ItemOwnerDropinSessionBinding.inflate(layoutInflater, binding.sessionList, false)
            val start = session.startAt.atZone(VIETNAM_ZONE)
            val end = session.endAt.atZone(VIETNAM_ZONE)
            row.time.text = getString(R.string.owner_dropin_session_time, start.format(DATE_FORMAT), start.format(TIME_FORMAT), end.format(TIME_FORMAT))
            val (label, chip, ink) = when (session.status) {
                "OPEN" -> Triple(R.string.owner_dropin_status_open, R.color.sn_court_container, R.color.sn_on_court_container)
                "FULL" -> Triple(R.string.owner_dropin_status_full, R.color.sn_lamp_container, R.color.sn_on_lamp_container)
                "CLOSED" -> Triple(R.string.owner_dropin_status_closed, R.color.sn_surface_sunken, R.color.sn_ink_muted)
                "COMPLETED" -> Triple(R.string.owner_dropin_status_completed, R.color.sn_surface_sunken, R.color.sn_ink_muted)
                "CANCELLED" -> Triple(R.string.owner_dropin_status_cancelled, R.color.sn_danger, R.color.sn_on_danger)
                else -> Triple(null, R.color.sn_surface_sunken, R.color.sn_ink_muted)
            }
            row.status.text = label?.let(::getString) ?: getString(R.string.owner_dropin_session_status, session.status)
            row.status.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), chip))
            row.status.setTextColor(ContextCompat.getColor(requireContext(), ink))
            row.capacity.text = getString(R.string.owner_dropin_capacity_status, session.registeredCount, session.capacity, NUMBER_FORMAT.format(session.pricePerPersonVnd))
            row.roster.setOnClickListener {
                findNavController().navigate(
                    R.id.action_ownerDropIn_to_roster,
                    Bundle().apply { putString("venueId", session.venueId); putString("sessionId", session.sessionId) },
                )
            }
            binding.sessionList.addView(row.root, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    private companion object {
        val VIETNAM_ZONE: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
        val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, dd/MM", Locale.forLanguageTag("vi"))
        val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("vi"))
        val NUMBER_FORMAT: NumberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi"))
    }
}
