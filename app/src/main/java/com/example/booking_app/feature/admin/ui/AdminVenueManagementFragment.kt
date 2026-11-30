package com.example.booking_app.feature.admin.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.booking_app.R
import com.example.booking_app.databinding.FragmentAdminVenueManagementBinding
import com.example.booking_app.databinding.ItemAdminVenueBinding
import com.example.booking_app.databinding.SheetAdminVenueDetailBinding
import com.example.booking_app.feature.admin.domain.model.AdminVenueFilter
import com.example.booking_app.feature.admin.domain.model.AdminVenueItem
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

/** Quản lý cơ sở: danh sách mọi cơ sở, lọc theo trạng thái, tìm theo tên; khóa/mở khóa trong sheet chi tiết. */
@AndroidEntryPoint
class AdminVenueManagementFragment : Fragment() {

    private var _binding: FragmentAdminVenueManagementBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AdminVenueListViewModel by viewModels()
    private val adapter = AdminVenueAdapter { showDetail(it) }
    private var sheet: BottomSheetDialog? = null
    private var sheetBinding: SheetAdminVenueDetailBinding? = null
    private var sheetVenueId: String? = null

    private val chips by lazy {
        mapOf(
            AdminVenueFilter.ALL to binding.chipVenueAll,
            AdminVenueFilter.ACTIVE to binding.chipVenueActive,
            AdminVenueFilter.SETUP to binding.chipVenueSetup,
            AdminVenueFilter.HIDDEN to binding.chipVenueHidden,
            AdminVenueFilter.LOCKED to binding.chipVenueLocked,
        )
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminVenueManagementBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        binding.buttonRefreshVenues.setOnClickListener { viewModel.load() }
        binding.textVenueError.setOnClickListener { viewModel.load() }
        binding.recyclerVenues.adapter = adapter
        binding.recyclerVenues.addItemDecoration(DividerItemDecoration(requireContext(), DividerItemDecoration.VERTICAL))
        binding.inputVenueSearch.setText(viewModel.uiState.value.query)
        binding.inputVenueSearch.doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }
        chips.forEach { (filter, chip) -> chip.setOnClickListener { viewModel.setFilter(filter) } }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: AdminVenueListUiState) {
        if (_binding == null) return
        val counts = state.counts
        chips.forEach { (filter, chip) ->
            chip.text = getString(filterLabel(filter), counts[filter] ?: 0)
            chip.isChecked = filter == state.filter
        }
        val visible = state.visible
        adapter.submitList(visible)
        binding.progressVenueLoading.isVisible = state.loading && state.venues.isEmpty()
        binding.textVenueError.isVisible = state.error != null && state.venues.isEmpty()
        binding.textVenueError.text = state.error?.let { "$it\nChạm để thử lại" }
        binding.textVenueEmpty.isVisible = !state.loading && state.error == null && visible.isEmpty()
        binding.buttonRefreshVenues.isEnabled = !state.loading

        state.message?.let {
            Toast.makeText(requireContext(), it, Toast.LENGTH_SHORT).show()
            viewModel.messageShown()
        }
        // Cập nhật sheet đang mở theo trạng thái mới (sau khi khóa/mở khóa).
        sheetVenueId?.let { id -> state.venues.firstOrNull { it.venueId == id }?.let { bindSheet(it, state.busyVenueId == id) } }
    }

    private fun showDetail(venue: AdminVenueItem) {
        sheet?.dismiss()
        val dialog = BottomSheetDialog(requireContext())
        val b = SheetAdminVenueDetailBinding.inflate(layoutInflater)
        dialog.setContentView(b.root)
        dialog.setOnDismissListener { if (sheet === dialog) { sheet = null; sheetBinding = null; sheetVenueId = null } }
        sheet = dialog
        sheetBinding = b
        sheetVenueId = venue.venueId
        bindSheet(venue, viewModel.uiState.value.busyVenueId == venue.venueId)
        dialog.show()
    }

    private fun bindSheet(venue: AdminVenueItem, busy: Boolean) {
        val b = sheetBinding ?: return
        b.sheetVenueName.text = venue.name
        b.sheetVenueAddress.text = venue.address.ifBlank { "Chưa cập nhật địa chỉ" }
        styleStatus(b.sheetVenueStatus, venue.status)
        b.sheetVenueOwner.text = venue.ownerName.ifBlank { getString(R.string.admin_venue_unknown_owner) }
        b.sheetVenueContact.text = listOf(venue.ownerEmail, venue.phone).filter { it.isNotBlank() }.joinToString("\n").ifBlank { "—" }
        b.sheetVenueCourts.text = venue.courtCount.toString()
        b.sheetVenuePrice.text = if (venue.minPricePerHour > 0)
            NumberFormat.getInstance(Locale.forLanguageTag("vi-VN")).format(venue.minPricePerHour) + " đ/giờ"
        else getString(R.string.admin_venue_no_price)
        b.sheetVenueId.text = venue.venueId
        val note = when (venue.status) {
            "LOCKED" -> R.string.admin_venue_note_locked
            "SETUP" -> R.string.admin_venue_note_setup
            "HIDDEN" -> R.string.admin_venue_note_hidden
            else -> null
        }
        b.sheetVenueNote.isVisible = note != null
        note?.let(b.sheetVenueNote::setText)
        b.sheetLockButton.isVisible = !venue.isLocked
        b.sheetUnlockGroup.isVisible = venue.isLocked
        listOf(b.sheetLockButton, b.sheetUnlockActive, b.sheetUnlockHidden).forEach { it.isEnabled = !busy }
        b.sheetLockButton.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.admin_venue_lock_action)
                .setMessage(getString(R.string.admin_venue_lock_confirm, venue.name))
                .setPositiveButton(R.string.admin_venue_lock_action) { _, _ -> viewModel.setStatus(venue, "LOCKED") }
                .setNegativeButton(R.string.admin_cancel, null)
                .show()
        }
        b.sheetUnlockActive.setOnClickListener { viewModel.setStatus(venue, "ACTIVE") }
        b.sheetUnlockHidden.setOnClickListener { viewModel.setStatus(venue, "HIDDEN") }
    }

    override fun onDestroyView() {
        sheet?.dismiss()
        sheet = null
        sheetBinding = null
        sheetVenueId = null
        binding.recyclerVenues.adapter = null
        _binding = null
        super.onDestroyView()
    }

    companion object {
        fun filterLabel(filter: AdminVenueFilter) = when (filter) {
            AdminVenueFilter.ALL -> R.string.admin_venue_filter_all
            AdminVenueFilter.ACTIVE -> R.string.admin_venue_filter_active
            AdminVenueFilter.SETUP -> R.string.admin_venue_filter_setup
            AdminVenueFilter.HIDDEN -> R.string.admin_venue_filter_hidden
            AdminVenueFilter.LOCKED -> R.string.admin_venue_filter_locked
        }

        /** Nhãn + màu chip trạng thái, dùng chung cho dòng danh sách và sheet. */
        fun styleStatus(view: TextView, status: String) {
            val (label, bg, color) = when (status) {
                "ACTIVE" -> Triple(R.string.admin_venue_status_active, R.drawable.bg_admin_chip_approved, R.color.sn_on_court_container)
                "SETUP" -> Triple(R.string.admin_venue_status_setup, R.drawable.bg_admin_chip_pending, R.color.sn_on_lamp_container)
                "HIDDEN" -> Triple(R.string.admin_venue_status_hidden, R.drawable.bg_admin_chip_resubmitted, R.color.sn_ink_muted)
                else -> Triple(R.string.admin_venue_status_locked, R.drawable.bg_admin_chip_rejected, R.color.sn_danger)
            }
            view.setText(label)
            view.setBackgroundResource(bg)
            view.setTextColor(view.context.getColor(color))
        }
    }
}

private class AdminVenueAdapter(
    private val onClick: (AdminVenueItem) -> Unit,
) : ListAdapter<AdminVenueItem, AdminVenueAdapter.Holder>(DIFF) {

    class Holder(val binding: ItemAdminVenueBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemAdminVenueBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val context = holder.binding.root.context
        holder.binding.textVenueName.text = item.name.ifBlank { item.venueId }
        holder.binding.textVenueAddress.text = item.address.ifBlank { "Chưa cập nhật địa chỉ" }
        holder.binding.textVenueMeta.text = context.getString(
            R.string.admin_venue_meta, item.courtCount,
            item.ownerName.ifBlank { item.ownerEmail.ifBlank { context.getString(R.string.admin_venue_unknown_owner) } },
        )
        AdminVenueManagementFragment.styleStatus(holder.binding.chipVenueStatus, item.status)
        holder.binding.root.setOnClickListener { onClick(item) }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<AdminVenueItem>() {
            override fun areItemsTheSame(a: AdminVenueItem, b: AdminVenueItem) = a.venueId == b.venueId
            override fun areContentsTheSame(a: AdminVenueItem, b: AdminVenueItem) = a == b
        }
    }
}
