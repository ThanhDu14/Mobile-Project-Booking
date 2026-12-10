package com.example.booking_app.feature.assistant.ui

import android.content.Context
import android.util.AttributeSet
import android.widget.HorizontalScrollView

class AssistantShortcutScrollView(context: Context, attrs: AttributeSet) : HorizontalScrollView(context, attrs) {
    private val initialOverScrollMode = overScrollMode

    var retainMomentum = true
        set(value) {
            field = value
            overScrollMode = if (value) initialOverScrollMode else OVER_SCROLL_NEVER
        }

    override fun fling(velocityX: Int) {
        // HorizontalScrollView intercepts the first tap while a fling is in progress.
        if (retainMomentum) super.fling(velocityX)
    }
}
