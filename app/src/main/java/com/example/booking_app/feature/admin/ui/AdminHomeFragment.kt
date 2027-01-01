package com.example.booking_app.feature.admin.ui

import androidx.core.view.isVisible
import com.example.booking_app.core.ui.header.MainTabHeader
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.booking_app.R
import com.example.booking_app.databinding.FragmentAdminHomeBinding
import com.example.booking_app.feature.admin.domain.model.ReportStatus
import com.example.booking_app.feature.admin.domain.model.AdminStatsRange
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AdminHomeFragment : Fragment() {

    private var _binding: FragmentAdminHomeBinding? = null
    private val binding get() = _binding!!

    private val toolsViewModel: AdminToolsViewModel by viewModels()
    private val appsViewModel: AdminApplicationsViewModel by activityViewModels()
    private val reportsViewModel: AdminReportsViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAdminHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.header.tabTitle.setText(R.string.admin_home_title)
        MainTabHeader.bindWithoutAccount(binding.header)
        binding.header.tabSubtitle.setText(R.string.admin_home_role_badge)
        binding.header.tabSubtitle.isVisible = true
        MainTabHeader.addAction(binding.header, "broadcast", R.drawable.ic_admin_broadcast_megaphone, R.string.admin_broadcast_title) {
            findNavController().navigate(R.id.adminBroadcastFragment)
        }

        binding.cardPendingApplications.setOnClickListener {
            findNavController().navigate(R.id.adminApplicationQueueFragment)
        }

        binding.cardOpenReports.setOnClickListener {
            findNavController().navigate(R.id.adminReportQueueFragment)
        }

        binding.buttonSelectDate.setOnClickListener { anchor ->
            val popup = androidx.appcompat.widget.PopupMenu(requireContext(), anchor)
            AdminStatsRange.entries.forEachIndexed { index, range -> popup.menu.add(0, index, index, rangeLabel(range)) }
            popup.setOnMenuItemClickListener { item ->
                toolsViewModel.loadLiveStats(AdminStatsRange.entries[item.itemId]); true
            }
            popup.show()
        }
        binding.textDailyStatsHeader.setOnClickListener { toolsViewModel.loadLiveStats() }
        binding.buttonViewSystemSnapshot.setOnClickListener {
            AdminSystemSnapshotDialog().show(childFragmentManager, "admin-system-snapshot")
        }
        // Ô "Cơ sở hoạt động" mở thẳng màn Quản lý cơ sở.
        (binding.textStatActiveVenues.parent as? View)?.let { tile ->
            tile.isClickable = true
            tile.setOnClickListener { findNavController().navigate(R.id.adminVenueManagementFragment) }
        }

        // Tải dữ liệu thực tế
        appsViewModel.selectStatus("PENDING")
        reportsViewModel.selectStatus(false)
        if (toolsViewModel.liveStats.value !is LiveStatsUiState.Content) toolsViewModel.loadLiveStats()

        observeData()
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    appsViewModel.queueState.collect { state ->
                        binding.textPendingCount.text = if (state is AdminQueueState.Empty) "0" else "—"
                        if (state is AdminQueueState.Empty) binding.textPendingSub.text = "Không có hồ sơ chờ duyệt"
                        if (state is AdminQueueState.Content) {
                            val count = state.applications.count { it.status == "PENDING" || it.status == "RESUBMITTED" }
                            binding.textPendingCount.text = if (count >= 30) "≥$count" else count.toString()
                            binding.textPendingSub.text = if (count > 0) {
                                getString(R.string.admin_home_pending_applications_sub)
                            } else {
                                "Không có hồ sơ chờ duyệt"
                            }
                        }
                    }
                }
                launch {
                    reportsViewModel.queueState.collect { state ->
                        binding.textOpenReportsCount.text = if (state is AdminReportQueueState.Empty) "0" else "—"
                        if (state is AdminReportQueueState.Empty) binding.textOpenReportsSub.text = "Không có báo cáo mở"
                        if (state is AdminReportQueueState.Content) {
                            val openCount = state.reports.count { it.status == ReportStatus.OPEN }
                            binding.textOpenReportsCount.text = if (openCount >= 30) "≥$openCount" else openCount.toString()
                            binding.textOpenReportsSub.text = if (openCount > 0) {
                                "Cần xử lý vi phạm"
                            } else {
                                "Không có báo cáo mở"
                            }
                        }
                    }
                }
                launch {
                    toolsViewModel.liveStats.collect(::renderLiveStats)
                }
            }
        }
    }

    private fun rangeLabel(range: AdminStatsRange) = getString(when (range) {
        AdminStatsRange.TODAY -> R.string.admin_stats_range_today
        AdminStatsRange.WEEK -> R.string.admin_stats_range_week
        AdminStatsRange.MONTH -> R.string.admin_stats_range_month
    })

    private fun renderLiveStats(state: LiveStatsUiState) {
        if (_binding == null) return
        val label = rangeLabel(state.range)
        binding.buttonSelectDate.text = label
        val stats = (state as? LiveStatsUiState.Content)?.stats
        val number = java.text.NumberFormat.getInstance(java.util.Locale.forLanguageTag("vi-VN"))
        binding.textStatNewUsers.text = stats?.newUsers?.let(number::format) ?: "—"
        binding.textStatBookings.text = stats?.bookings?.let(number::format) ?: "—"
        binding.textStatActiveVenues.text = stats?.venuesActive?.let(number::format) ?: "—"
        binding.textStatDropins.text = stats?.collected?.let(number::format) ?: "—"
        binding.textDailyStatsHeader.text = when (state) {
            is LiveStatsUiState.Loading -> getString(R.string.admin_stats_loading)
            is LiveStatsUiState.Error -> getString(R.string.admin_stats_error, state.message)
            is LiveStatsUiState.Content -> getString(R.string.admin_stats_live_header, label)
        }
        binding.textStatsSource.text = stats?.let {
            val time = java.time.Instant.ofEpochMilli(it.computedAtMillis).atZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))
                .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM"))
            getString(R.string.admin_stats_footer, it.totalUsers, it.venuesSetup, it.venuesHidden, it.venuesLocked, time)
        } ?: ""
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
