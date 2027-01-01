package com.example.booking_app.feature.admin.ui

import android.app.Dialog
import android.content.DialogInterface
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.booking_app.R
import com.example.booking_app.feature.admin.domain.model.AdminSystemStats
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@AndroidEntryPoint
class AdminSystemSnapshotDialog : DialogFragment() {
    private val viewModel: AdminToolsViewModel by viewModels()
    private val vietnamZone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val dayKey = DateTimeFormatter.BASIC_ISO_DATE
    private val dayFormat = DateTimeFormatter.ofPattern("dd/MM/uuuu")

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val day = savedInstanceState?.getString(SELECTED_DAY)
            ?: LocalDate.now(vietnamZone).minusDays(1).format(dayKey)
        viewModel.loadStats(day)
        val window = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.admin_system_snapshot)
            .setMessage(R.string.admin_stats_loading)
            .setPositiveButton(R.string.admin_system_snapshot_close, null)
            .setNeutralButton(R.string.admin_home_daily_stats_select_date, null)
            .setNegativeButton(R.string.admin_system_snapshot_refresh, null)
            .create()
        window.setOnShowListener {
            window.getButton(DialogInterface.BUTTON_NEUTRAL).setOnClickListener { selectDate() }
            window.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener { viewModel.loadStats() }
        }
        (childFragmentManager.findFragmentByTag(DATE_PICKER) as? MaterialDatePicker<*>)?.let { picker ->
            @Suppress("UNCHECKED_CAST")
            connectPicker(picker as MaterialDatePicker<Long>)
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.statsState.collect { state ->
                    val selected = LocalDate.parse(viewModel.statsDate, dayKey).format(dayFormat)
                    window.setTitle(getString(R.string.admin_system_snapshot_day, selected))
                    window.setMessage(when (state) {
                        SystemStatsUiState.Loading -> getString(R.string.admin_stats_loading)
                        SystemStatsUiState.Empty -> getString(R.string.admin_stats_empty)
                        is SystemStatsUiState.Error -> getString(R.string.admin_stats_load_failed)
                        is SystemStatsUiState.Content -> snapshotText(state.stats)
                    })
                    window.getButton(DialogInterface.BUTTON_NEGATIVE)?.isEnabled = state != SystemStatsUiState.Loading
                }
            }
        }
        return window
    }

    private fun selectDate() {
        if (childFragmentManager.findFragmentByTag(DATE_PICKER) != null) return
        val selected = LocalDate.parse(viewModel.statsDate, dayKey).atStartOfDay(ZoneOffset.UTC).toInstant()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.admin_home_daily_stats_select_date)
            .setSelection(selected.toEpochMilli())
            .build()
        connectPicker(picker)
        picker.show(childFragmentManager, DATE_PICKER)
    }

    private fun connectPicker(picker: MaterialDatePicker<Long>) {
        picker.addOnPositiveButtonClickListener { selected ->
            val date = Instant.ofEpochMilli(selected).atZone(ZoneOffset.UTC).toLocalDate()
            viewModel.loadStats(date.format(dayKey))
        }
    }

    private fun snapshotText(stats: AdminSystemStats): String {
        val number = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"))
        val labels = mapOf(
            "totalUsers" to R.string.admin_snapshot_total_users,
            "totalVenues" to R.string.admin_snapshot_total_venues,
            "totalBookings" to R.string.admin_snapshot_total_bookings,
            "totalRevenue" to R.string.admin_snapshot_total_revenue,
        )
        return buildList {
            for ((field, label) in labels) {
                stats.metrics[field]?.let { add(getString(label, number.format(it))) }
            }
            if (isEmpty()) add(getString(R.string.admin_stats_empty))
            add(getString(R.string.admin_snapshot_source, stats.source))
            stats.updatedAt?.let { raw ->
                val displayed = runCatching {
                    Instant.parse(raw).atZone(vietnamZone).format(DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/uuuu"))
                }.getOrDefault(raw)
                add(getString(R.string.admin_snapshot_updated, displayed))
            }
        }.joinToString("\n")
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(SELECTED_DAY, viewModel.statsDate)
        super.onSaveInstanceState(outState)
    }

    private companion object {
        const val SELECTED_DAY = "selected-day"
        const val DATE_PICKER = "system-snapshot-date-picker"
    }
}
