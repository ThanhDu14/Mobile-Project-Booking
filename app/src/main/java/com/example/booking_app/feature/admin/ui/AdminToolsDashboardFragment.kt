package com.example.booking_app.feature.admin.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.booking_app.R
import com.example.booking_app.databinding.FragmentAdminToolsDashboardBinding
import com.example.booking_app.feature.admin.domain.model.AdminDistrict
import com.example.booking_app.feature.admin.domain.model.AdminCategoryKind
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AdminToolsDashboardFragment : Fragment() {

    private var _binding: FragmentAdminToolsDashboardBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AdminToolsViewModel by viewModels()
    private lateinit var categoryAdapter: AdminCategoryAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAdminToolsDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.buttonManageVenues.setOnClickListener { findNavController().navigate(R.id.action_dashboard_to_venue_mgmt) }
        binding.buttonRetryCategories.setOnClickListener { viewModel.loadDistricts() }
        binding.cardNavBroadcast.setOnClickListener {
            findNavController().navigate(R.id.action_dashboard_to_broadcast)
        }

        binding.cardNavVouchers.setOnClickListener {
            findNavController().navigate(R.id.action_dashboard_to_vouchers)
        }

        categoryAdapter = AdminCategoryAdapter { item ->
            showEditCategoryDialog(item)
        }

        binding.recyclerCategories.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerCategories.addItemDecoration(DividerItemDecoration(requireContext(), DividerItemDecoration.VERTICAL))
        binding.recyclerCategories.adapter = categoryAdapter
        binding.chipGroupCategoryTabs.check(if (viewModel.categoryKind == AdminCategoryKind.AMENITIES) R.id.chipCategoryAmenities else R.id.chipCategoryDistricts)
        updateCategoryHint()

        // Tải dữ liệu thực từ Firestore
        viewModel.loadDistricts()
        viewModel.loadVouchers()

        binding.chipGroupCategoryTabs.setOnCheckedStateChangeListener { _, checkedIds ->
            if (checkedIds.contains(R.id.chipCategoryAmenities)) {
                viewModel.selectCategory(AdminCategoryKind.AMENITIES)
            } else {
                viewModel.selectCategory(AdminCategoryKind.DISTRICTS)
            }
            updateCategoryHint()
        }

        binding.buttonAddCategory.setOnClickListener {
            val name = binding.inputAddCategory.text?.toString()?.trim().orEmpty()
            if (name.length in 1..100) {
                binding.layoutAddCategory.error = null
                val newDistrict = AdminDistrict(
                    id = "cat_${System.currentTimeMillis()}",
                    name = name,
                    sortOrder = 1,
                    kind = viewModel.categoryKind,
                )
                viewModel.saveDistrict(newDistrict)
            } else {
                binding.layoutAddCategory.error = getString(R.string.admin_category_name_invalid)
            }
        }

        observeViewModel()
    }

    private fun updateCategoryHint() {
        binding.layoutAddCategory.hint = getString(
            if (viewModel.categoryKind == AdminCategoryKind.AMENITIES)
                R.string.admin_tools_category_add_amenity_hint else R.string.admin_tools_category_add_hint
        )
    }

    private fun showEditCategoryDialog(item: AdminDistrict) {
        if (viewModel.districtActionState.value == ToolsActionUiState.Loading) return
        val input = com.google.android.material.textfield.TextInputEditText(requireContext()).apply {
            setText(item.name)
        }
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.admin_category_edit)
            .setView(input)
            .setPositiveButton(R.string.admin_category_save, null)
            .setNeutralButton(if (item.isActive) R.string.admin_category_disable else R.string.admin_category_enable) { _, _ ->
                viewModel.saveDistrict(item.copy(isActive = !item.isActive))
            }
            .setNegativeButton(R.string.admin_cancel, null)
            .show()
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            val name = input.text?.toString()?.trim().orEmpty()
            if (name.length !in 1..100) {
                input.error = getString(R.string.admin_category_name_invalid)
                return@setOnClickListener
            }
            viewModel.saveDistrict(item.copy(name = name))
            dialog.dismiss()
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.vouchersState.collect { state ->
                        if (state is SystemVouchersUiState.Content) {
                            val activeCount = state.vouchers.count { it.isActive }
                            binding.textToolsVoucherSub.text = getString(R.string.admin_tools_vouchers_desc, activeCount)
                        }
                    }
                }
                launch {
                    viewModel.districtsState.collect { state ->
                        binding.progressCategories.isVisible = state == DistrictsUiState.Loading
                        val hasError = state is DistrictsUiState.Error
                        binding.buttonRetryCategories.isVisible = hasError
                        binding.textCategoryState.isVisible = state == DistrictsUiState.Empty || hasError
                        if (binding.textCategoryState.isVisible) {
                            binding.textCategoryState.setText(
                                if (hasError) R.string.admin_category_load_error else R.string.admin_category_empty,
                            )
                        }
                        categoryAdapter.submitList((state as? DistrictsUiState.Content)?.districts.orEmpty())
                    }
                }
                launch {
                    viewModel.districtActionState.collect { state ->
                        binding.buttonAddCategory.isEnabled = state != ToolsActionUiState.Loading
                        if (state is ToolsActionUiState.Success) {
                            binding.inputAddCategory.text?.clear()
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_SHORT).show()
                            viewModel.clearDistrictActionState()
                            viewModel.loadDistricts()
                        } else if (state is ToolsActionUiState.Error) {
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                            viewModel.clearDistrictActionState()
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
