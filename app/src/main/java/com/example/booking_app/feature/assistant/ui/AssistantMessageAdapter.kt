package com.example.booking_app.feature.assistant.ui

import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.booking_app.R
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.databinding.ItemAssistantCardBinding
import com.example.booking_app.databinding.ItemAssistantMessageBinding
import com.example.booking_app.feature.assistant.domain.AssistantMessage
import com.google.android.material.button.MaterialButton

class AssistantMessageAdapter(private val onAction: (AssistantAction) -> Unit) : ListAdapter<AssistantMessage, AssistantMessageAdapter.Holder>(DIFF) {
    class Holder(val binding: ItemAssistantMessageBinding) : RecyclerView.ViewHolder(binding.root)
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(ItemAssistantMessageBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val message = getItem(position); val b = holder.binding; val context = b.root.context
        b.messageRow.gravity = if (message.fromUser) Gravity.END else Gravity.START
        b.avatar.isVisible = !message.fromUser
        b.role.setText(if (message.fromUser) R.string.assistant_you else R.string.assistant_bot)
        b.bubble.setCardBackgroundColor(ContextCompat.getColor(context, if (message.fromUser) R.color.sn_court_container else R.color.sn_surface_raised))
        b.text.text = if (message.fromUser) message.text else message.text.lineSequence()
            .filterNot { it.startsWith("Nguồn: DuBai RAG") }.joinToString("\n").trimEnd()
        b.cards.removeAllViews(); b.actions.removeAllViews()
        val report = message.cards.any { it.action?.kind == AssistantActionKind.OPEN_BOOKING_DETAIL } &&
            message.actions.any { it.kind == AssistantActionKind.OPEN_MY_BOOKINGS }
        var buttons = 0
        for (card in message.cards.take(5)) {
            val child = ItemAssistantCardBinding.inflate(LayoutInflater.from(context), b.cards, false)
            child.title.text = card.title; child.detail.text = card.detail
            child.action.isVisible = card.action != null && buttons < (if (report) 2 else 3)
            if (child.action.isVisible) {
                val action = requireNotNull(card.action)
                buttons++
                sizeAction(child.action)
                child.action.setText(label(action.kind))
                child.action.contentDescription = context.getString(
                    R.string.assistant_card_action, child.action.text, card.title
                )
                child.action.setOnClickListener { onAction(action) }
            }
            b.cards.addView(child.root)
        }
        for (action in message.actions.take((3 - buttons).coerceAtLeast(0))) {
            val button = MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle)
            sizeAction(button)
            button.setText(if (report && action.kind == AssistantActionKind.OPEN_MY_BOOKINGS) R.string.assistant_more_bookings else if (action.kind == AssistantActionKind.OPEN_SEARCH && action.nearest) R.string.assistant_nearest else label(action.kind)); button.setOnClickListener { onAction(action) }
            b.actions.addView(button, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }
    // Material buttons are TextViews. Set both the text and view minima so
    // a short label cannot shrink the touch area. Keep wrap_content for larger fonts.
    private fun sizeAction(button: MaterialButton) {
        val touch = button.resources.getDimensionPixelSize(R.dimen.touch_min)
        button.minHeight = touch
        button.minimumHeight = touch
        button.minWidth = maxOf(touch, button.minWidth)
        button.minimumWidth = maxOf(touch, button.minimumWidth)
    }

    private fun label(kind: AssistantActionKind) = when (kind) {
        AssistantActionKind.OPEN_SEARCH -> R.string.assistant_search
        AssistantActionKind.OPEN_MY_BOOKINGS -> R.string.assistant_bookings
        AssistantActionKind.OPEN_VENUE -> R.string.assistant_view_venue
        AssistantActionKind.OPEN_BOOKING_GRID -> R.string.assistant_booking_grid
        AssistantActionKind.OPEN_RECURRING_BOOKING -> R.string.assistant_recurring
        AssistantActionKind.OPEN_BOOKING_DETAIL -> R.string.assistant_detail
        AssistantActionKind.OPEN_GUIDE -> R.string.assistant_guide
    }
    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<AssistantMessage>() {
            override fun areItemsTheSame(oldItem: AssistantMessage, newItem: AssistantMessage) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: AssistantMessage, newItem: AssistantMessage) = oldItem == newItem
        }
    }
}
