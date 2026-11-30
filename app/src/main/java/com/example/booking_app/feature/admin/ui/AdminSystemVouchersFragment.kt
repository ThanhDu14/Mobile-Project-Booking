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
import com.example.booking_app.core.ui.FormDateTime
import com.example.booking_app.core.ui.bindDateInput
import com.example.booking_app.core.ui.bindTimeInput
import com.example.booking_app.core.ui.readFormDate
import com.example.booking_app.core.ui.readFormTime
import com.example.booking_app.core.ui.showFormError
import com.example.booking_app.core.ui.keepFormAboveKeyboard
import com.example.booking_app.databinding.FragmentAdminSystemVouchersBinding
import com.example.booking_app.feature.admin.domain.model.AdminSystemVoucher
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.LocalTime
import java.time.Instant
import java.time.temporal.ChronoUnit
import com.google.android.material.textfield.TextInputEditText

@AndroidEntryPoint
class AdminSystemVouchersFragment : Fragment() {

    private var _binding: FragmentAdminSystemVouchersBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AdminToolsViewModel by viewModels()
    private lateinit var adapter: AdminSystemVoucherAdapter
    private var editingCode: String? = null
    private var originalFrom: String? = null
    private var originalTo: String? = null
    private var originalActive = true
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

        editingCode = savedInstanceState?.getString("editingCode") ?: editingCode
        originalFrom = savedInstanceState?.getString("originalFrom") ?: originalFrom
        originalTo = savedInstanceState?.getString("originalTo") ?: originalTo
        originalActive = savedInstanceState?.getBoolean("originalActive") ?: originalActive
        savingForm = savedInstanceState?.getBoolean("savingForm") ?: savingForm
        binding.inputVoucherCode.isEnabled = editingCode == null
        if (editingCode != null) binding.buttonCreateVoucher.setText(R.string.admin_save_voucher)
        view.keepFormAboveKeyboard()
        bindDateInput(binding.inputVoucherValidFrom)
        bindDateInput(binding.inputVoucherValidTo)
        bindTimeInput(binding.inputVoucherFromTime, LocalTime.MIDNIGHT)
        bindTimeInput(binding.inputVoucherToTime, LocalTime.of(23, 59))
        binding.toolbar.setNavigationOnClickListener {
            findNavController().navigateUp()
        }

        adapter = AdminSystemVoucherAdapter(onEdit = ::editVoucher) { voucher, isChecked ->
            savingForm = false
            viewModel.toggleVoucher(voucher.code, isChecked)
        }

        binding.recyclerVouchers.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerVouchers.adapter = adapter
        binding.textVouchersEmpty.setOnClickListener { viewModel.loadVouchers(refresh = true) }

        // Tải danh sách voucher thực từ Firestore
        viewModel.loadVouchers()

        binding.inputVoucherCode.doAfterTextChanged { text ->
            val code = text?.toString().orEmpty().trim().uppercase()
            val currentVouchers = (viewModel.vouchersState.value as? SystemVouchersUiState.Content)?.vouchers.orEmpty()
            val isDuplicate = editingCode == null && currentVouchers.any { it.code.equals(code, ignoreCase = true) }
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

        val fromDate = binding.inputVoucherValidFrom.readFormDate()
        val toDate = binding.inputVoucherValidTo.readFormDate()
        val fromTime = binding.inputVoucherFromTime.readFormTime()
        val toTime = binding.inputVoucherToTime.readFormTime()
        if (fromDate == null || toDate == null || fromTime == null || toTime == null) return
        val from = resolveVoucherTime(fromDate.atTime(fromTime).atZone(FormDateTime.vietnamZone).toInstant(), originalFrom)
        val to = resolveVoucherTime(toDate.atTime(toTime).atZone(FormDateTime.vietnamZone).toInstant(), originalTo)
        if (from >= to) {
            binding.inputVoucherToTime.showFormError(R.string.form_invalid_voucher_range)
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
            validFrom = from.toString(),
            validTo = to.toString(),
            usageLimit = usageLimit,
            perUserLimit = perUserLimit,
            usedCount = 0,
            isActive = originalActive,
        )

        savingForm = true
        if (editingCode == null) viewModel.createVoucher(newVoucher) else viewModel.updateVoucher(newVoucher)
    }

    private fun editVoucher(voucher: AdminSystemVoucher) {
        if (viewModel.voucherActionState.value == ToolsActionUiState.Loading) return
        editingCode = voucher.code
        originalFrom = voucher.validFrom
        originalTo = voucher.validTo
        originalActive = voucher.isActive
        binding.inputVoucherCode.setText(voucher.code)
        binding.inputVoucherCode.isEnabled = false
        binding.switchVoucherPercent.isChecked = voucher.type in setOf("PERCENT", "PERCENTAGE")
        binding.inputVoucherMaxDiscount.setText(voucher.maxDiscount.toString())
        binding.inputVoucherDiscount.setText(voucher.value.toString())
        binding.inputVoucherMinOrder.setText(voucher.minOrderTotal.toString())
        populateVoucherTime(voucher.validFrom, binding.inputVoucherValidFrom, binding.inputVoucherFromTime)
        populateVoucherTime(voucher.validTo, binding.inputVoucherValidTo, binding.inputVoucherToTime)
        binding.inputVoucherUsageLimit.setText(voucher.usageLimit.toString())
        binding.inputVoucherPerUserLimit.setText(voucher.perUserLimit.toString())
        binding.buttonCreateVoucher.setText(R.string.admin_save_voucher)
        binding.inputVoucherDiscount.requestFocus()
    }

    private fun resolveVoucherTime(entered: Instant, original: String?): Instant {
        val existing = original?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
        return existing?.takeIf { it.truncatedTo(ChronoUnit.MINUTES) == entered } ?: entered
    }

    private fun populateVoucherTime(value: String, date: TextInputEditText, time: TextInputEditText) {
        val local = runCatching { OffsetDateTime.parse(value).atZoneSameInstant(FormDateTime.vietnamZone) }.getOrNull()
        date.setText(local?.format(FormDateTime.dateFormat))
        time.setText(local?.format(FormDateTime.timeFormat))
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
                    editingCode = null
                    originalFrom = null
                    originalTo = null
                    originalActive = true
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

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("editingCode", editingCode)
        outState.putString("originalFrom", originalFrom)
        outState.putString("originalTo", originalTo)
        outState.putBoolean("originalActive", originalActive)
        outState.putBoolean("savingForm", savingForm)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
