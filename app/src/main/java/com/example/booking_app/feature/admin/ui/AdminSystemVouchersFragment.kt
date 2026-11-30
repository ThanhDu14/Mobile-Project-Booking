package com.example.booking_app.feature.admin.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.booking_app.R
import com.example.booking_app.databinding.FragmentAdminSystemVouchersBinding
import com.example.booking_app.feature.admin.domain.model.AdminSystemVoucher
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AdminSystemVouchersFragment : Fragment() {

    private var _binding: FragmentAdminSystemVouchersBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AdminToolsViewModel by viewModels()
    private lateinit var adapter: AdminSystemVoucherAdapter
    private var editingVoucher: AdminSystemVoucher? = null
    private var savingForm = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAdminSystemVouchersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener {
            findNavController().navigateUp()
        }

        adapter = AdminSystemVoucherAdapter(onEdit = ::editVoucher) { voucher, isChecked ->
            savingForm = false
            viewModel.toggleVoucher(voucher.code, isChecked)
        }

        binding.recyclerVouchers.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerVouchers.adapter = adapter
        binding.textVouchersEmpty.setOnClickListener { viewModel.loadVouchers() }

        // Tải danh sách voucher thực từ Firestore
        viewModel.loadVouchers()

        binding.inputVoucherCode.doAfterTextChanged { text ->
            val code = text?.toString().orEmpty().trim().uppercase()
            val currentVouchers = (viewModel.vouchersState.value as? SystemVouchersUiState.Content)?.vouchers.orEmpty()
            val isDuplicate = editingVoucher == null && currentVouchers.any { it.code.equals(code, ignoreCase = true) }
            binding.textVoucherCodeError.isVisible = isDuplicate && code.isNotBlank()
            if (isDuplicate) {
                binding.layoutVoucherCode.error = "Mã đã tồn tại"
            } else {
                binding.layoutVoucherCode.error = null
            }
        }

        binding.buttonCreateVoucher.setOnClickListener {
            createVoucherFromForm()
        }
        binding.switchVoucherPercent.setOnCheckedChangeListener { _, percent ->
            binding.layoutVoucherMaxDiscount.isVisible = percent
            binding.inputVoucherDiscount.setHint(if (percent) R.string.admin_voucher_percent_hint else R.string.admin_voucher_discount_hint)
        }

        observeViewModel()
    }

    private fun createVoucherFromForm() {
        val code = binding.inputVoucherCode.text?.toString()?.trim()?.uppercase().orEmpty()
        val discountStr = binding.inputVoucherDiscount.text?.toString()?.trim().orEmpty()
        val minOrderStr = binding.inputVoucherMinOrder.text?.toString()?.trim().orEmpty()

        if (code.isBlank()) {
            binding.layoutVoucherCode.error = "Vui lòng nhập mã"
            return
        }

        val discount = discountStr.toLongOrNull()
        val minOrder = minOrderStr.toLongOrNull()
        val usageLimit = binding.inputVoucherUsageLimit.text?.toString()?.toLongOrNull()
        val perUserLimit = binding.inputVoucherPerUserLimit.text?.toString()?.toLongOrNull()
        val percent = binding.switchVoucherPercent.isChecked
        val cap = if (percent) binding.inputVoucherMaxDiscount.text?.toString()?.trim().orEmpty().ifEmpty { "0" }.toLongOrNull()
            else discount
        if (discount == null || minOrder == null || usageLimit == null || perUserLimit == null || cap == null) {
            Toast.makeText(requireContext(), R.string.admin_voucher_invalid_numbers, Toast.LENGTH_LONG).show()
            return
        }

        val newVoucher = AdminSystemVoucher(
            code = code,
            type = if (percent) "PERCENT" else "FIXED",
            value = discount,
            maxDiscount = cap,
            minOrderTotal = minOrder,
            validFrom = binding.inputVoucherValidFrom.text?.toString()?.trim().orEmpty(),
            validTo = binding.inputVoucherValidTo.text?.toString()?.trim().orEmpty(),
            usageLimit = usageLimit,
            perUserLimit = perUserLimit,
            usedCount = 0,
            isActive = editingVoucher?.isActive ?: true,
        )

        savingForm = true
        if (editingVoucher == null) viewModel.createVoucher(newVoucher) else viewModel.updateVoucher(newVoucher)
    }

    private fun editVoucher(voucher: AdminSystemVoucher) {
        if (viewModel.voucherActionState.value == ToolsActionUiState.Loading) return
        editingVoucher = voucher
        binding.inputVoucherCode.setText(voucher.code)
        binding.inputVoucherCode.isEnabled = false
        binding.switchVoucherPercent.isChecked = voucher.type in setOf("PERCENT", "PERCENTAGE")
        binding.inputVoucherMaxDiscount.setText(voucher.maxDiscount.toString())
        binding.inputVoucherDiscount.setText(voucher.value.toString())
        binding.inputVoucherMinOrder.setText(voucher.minOrderTotal.toString())
        binding.inputVoucherValidFrom.setText(voucher.validFrom)
        binding.inputVoucherValidTo.setText(voucher.validTo)
        binding.inputVoucherUsageLimit.setText(voucher.usageLimit.toString())
        binding.inputVoucherPerUserLimit.setText(voucher.perUserLimit.toString())
        binding.buttonCreateVoucher.setText(R.string.admin_save_voucher)
        binding.inputVoucherDiscount.requestFocus()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.vouchersState.collect { state ->
                        renderVouchers(state)
                    }
                }
                launch {
                    viewModel.voucherActionState.collect { state ->
                        renderAction(state)
                    }
                }
            }
        }
    }

    private fun renderVouchers(state: SystemVouchersUiState) {
        when (state) {
            SystemVouchersUiState.Loading -> {
                binding.progressVouchers.isVisible = true
                binding.textVouchersEmpty.isVisible = false
                binding.recyclerVouchers.isVisible = false
            }
            SystemVouchersUiState.Empty -> {
                binding.progressVouchers.isVisible = false
                binding.textVouchersEmpty.isVisible = true
                binding.recyclerVouchers.isVisible = false
                adapter.submitList(emptyList())
            }
            is SystemVouchersUiState.Error -> {
                binding.progressVouchers.isVisible = false
                binding.textVouchersEmpty.isVisible = true
                binding.textVouchersEmpty.text = state.message
                binding.recyclerVouchers.isVisible = false
                adapter.submitList(emptyList())
            }
            is SystemVouchersUiState.Content -> {
                binding.progressVouchers.isVisible = false
                binding.textVouchersEmpty.isVisible = state.vouchers.isEmpty()
                binding.recyclerVouchers.isVisible = state.vouchers.isNotEmpty()
                adapter.submitList(state.vouchers)
            }
        }
    }

    private fun renderAction(state: ToolsActionUiState) {
        adapter.isBusy = state == ToolsActionUiState.Loading
        binding.buttonCreateVoucher.isEnabled = state != ToolsActionUiState.Loading
        when (state) {
            ToolsActionUiState.Idle -> Unit
            ToolsActionUiState.Loading -> Unit
            is ToolsActionUiState.Success -> {
                if (savingForm) {
                    editingVoucher = null
                    binding.inputVoucherCode.isEnabled = true
                    binding.buttonCreateVoucher.setText(R.string.admin_voucher_create_button)
                    binding.switchVoucherPercent.isChecked = false
                    binding.inputVoucherCode.text?.clear()
                    binding.inputVoucherDiscount.text?.clear()
                    binding.inputVoucherMinOrder.text?.clear()
                    binding.inputVoucherMaxDiscount.text?.clear()
                }
                savingForm = false
                Toast.makeText(requireContext(), state.message, Toast.LENGTH_SHORT).show()
                viewModel.clearVoucherActionState()
            }
            is ToolsActionUiState.Error -> {
                Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                viewModel.clearVoucherActionState()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
