package com.example.booking_app.feature.owner.ui

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import androidx.navigation.fragment.findNavController
import com.example.booking_app.R
import com.example.booking_app.databinding.FragmentOwnerVenueApplicationsBinding
import com.example.booking_app.databinding.ItemOwnerVenueApplicationBinding
import android.content.res.ColorStateList
import androidx.core.content.ContextCompat
import com.example.booking_app.feature.owner.domain.OwnerApplicationSnapshot
import com.example.booking_app.feature.owner.domain.OwnerOnboardingRepository
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VenueApplicationsState(val loading: Boolean = true, val applications: List<OwnerApplicationSnapshot> = emptyList(), val error: String? = null)

@HiltViewModel
class OwnerVenueApplicationsViewModel @Inject constructor(private val repository: OwnerOnboardingRepository) : ViewModel() {
    val state = MutableStateFlow(VenueApplicationsState())
    fun refresh() = viewModelScope.launch {
        state.value = state.value.copy(loading = true, error = null)
        repository.applications().onSuccess { state.value = VenueApplicationsState(false, it) }
            .onFailure { state.value = state.value.copy(loading = false, error = it.message) }
    }
}

@AndroidEntryPoint
class OwnerVenueApplicationsFragment : Fragment(R.layout.fragment_owner_venue_applications) {
    private val viewModel: OwnerVenueApplicationsViewModel by viewModels()
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentOwnerVenueApplicationsBinding.bind(view)
        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        binding.retry.setOnClickListener { viewModel.refresh() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    binding.progress.isVisible = state.loading
                    val message = state.error ?: if (state.applications.isEmpty() && !state.loading) getString(R.string.owner_applications_empty) else null
                    binding.message.text = message
                    binding.message.isVisible = message != null
                    binding.applications.removeAllViews()
                    state.applications.forEach { app ->
                        val row = ItemOwnerVenueApplicationBinding.inflate(layoutInflater, binding.applications, false)
                        val (label, background, foreground) = when (app.status.name) {
                            "PENDING" -> Triple(R.string.owner_status_pending, R.color.sn_lamp_container, R.color.sn_on_lamp_container)
                            "REJECTED" -> Triple(R.string.owner_status_rejected, R.color.sn_danger, R.color.sn_on_danger)
                            else -> Triple(R.string.owner_status_approved, R.color.sn_court_container, R.color.sn_on_court_container)
                        }
                        row.venueName.text = app.draft.venue.name
                        row.status.setText(label)
                        row.status.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), background))
                        row.status.setTextColor(ContextCompat.getColor(requireContext(), foreground))
                        row.root.contentDescription = getString(R.string.owner_application_row, app.draft.venue.name, getString(label))
                        row.root.setOnClickListener {
                            findNavController().navigate(R.id.ownerApplicationStatusFragment, Bundle().apply { putString("applicationId", app.applicationId) })
                        }
                        binding.applications.addView(row.root)
                    }
                }
            }
        }
    }
    override fun onResume() { super.onResume(); viewModel.refresh() }
}
