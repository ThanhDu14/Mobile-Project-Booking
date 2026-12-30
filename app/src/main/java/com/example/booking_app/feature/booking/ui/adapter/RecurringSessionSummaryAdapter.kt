package com.example.booking_app.feature.booking.ui.adapter

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.booking_app.R
import com.example.booking_app.databinding.ItemRecurringSessionSummaryBinding
import com.example.booking_app.feature.booking.ui.SessionBadge
import com.example.booking_app.feature.booking.ui.SessionRow
import java.text.NumberFormat
import java.util.Locale

internal class RecurringSessionSummaryAdapter :
    ListAdapter<SessionRow, RecurringSessionSummaryAdapter.SessionViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SessionViewHolder {
        val binding = ItemRecurringSessionSummaryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return SessionViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SessionViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class SessionViewHolder(
        private val binding: ItemRecurringSessionSummaryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(session: SessionRow) {
            val context = binding.root.context
            binding.tvSessionDate.text = session.date
            binding.tvSessionCourt.text = session.court.ifEmpty { "Sân" }

            val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
            binding.tvSessionPrice.text = "${formatter.format(session.price)} đ"

            val isConflict = session.badge == SessionBadge.CONFLICT
            if (isConflict) {
                binding.sessionItemLayout.setBackgroundColor(
                    ContextCompat.getColor(context, R.color.sn_lamp_container)
                )
                binding.tvSessionStatusBadge.visibility = View.VISIBLE
                binding.tvSessionStatusBadge.text = session.badge.label
                binding.tvSessionStatusBadge.backgroundTintList = ContextCompat.getColorStateList(context, R.color.sn_lamp_container)
                binding.tvSessionStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.sn_on_lamp_container))
            } else {
                binding.sessionItemLayout.setBackgroundColor(Color.TRANSPARENT)
                if (session.badge == SessionBadge.CHANGED) {
                    binding.tvSessionStatusBadge.visibility = View.VISIBLE
                    binding.tvSessionStatusBadge.text = session.badge.label
                    binding.tvSessionStatusBadge.backgroundTintList = ContextCompat.getColorStateList(context, R.color.sn_court_container)
                    binding.tvSessionStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.sn_on_court_container))
                } else {
                    binding.tvSessionStatusBadge.visibility = View.GONE
                }
            }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<SessionRow>() {
        override fun areItemsTheSame(oldItem: SessionRow, newItem: SessionRow): Boolean {
            return oldItem.date == newItem.date
        }

        override fun areContentsTheSame(oldItem: SessionRow, newItem: SessionRow): Boolean {
            return oldItem == newItem
        }
    }
}
