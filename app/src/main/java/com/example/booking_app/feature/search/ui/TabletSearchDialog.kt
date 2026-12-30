package com.example.booking_app.feature.search.ui

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import androidx.core.view.isVisible
import com.example.booking_app.R
import com.example.booking_app.databinding.FragmentAiAssistantBinding
import com.example.booking_app.databinding.ViewCourtSearchControlsBinding

/** Move the existing input panel, including its listeners and counter, into one tablet window. */
internal class TabletSearchDialog(
    private val controls: ViewCourtSearchControlsBinding,
    private val onClosed: () -> Unit,
) {
    private val context = controls.root.context
    private val dialog = Dialog(context)
    private val panel = FragmentAiAssistantBinding.inflate(LayoutInflater.from(context), FrameLayout(context), false)
    val root get() = panel.root
    private val parent = controls.aiBody.parent as ViewGroup
    private val index = parent.indexOfChild(controls.aiBody)
    private val layout = controls.aiBody.layoutParams

    fun show() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setTitle(R.string.search_ai_dialog_title)
        val width = panel.root.layoutParams.width
        dialog.setContentView(panel.root)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        parent.removeView(controls.aiBody)
        panel.aiDialogContent.addView(controls.aiBody)
        controls.aiBody.isVisible = true
        panel.aiDialogClose.setOnClickListener { close() }
        dialog.setOnCancelListener { close() }
        dialog.show()
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        controls.aiInput.requestFocus()
    }

    fun notice(text: CharSequence?) {
        panel.aiDialogNotice.text = text
        panel.aiDialogNotice.isVisible = !text.isNullOrBlank()
    }

    fun close() {
        if (controls.aiBody.parent !== panel.aiDialogContent) return
        dialog.setOnCancelListener(null)
        panel.aiDialogContent.removeView(controls.aiBody)
        controls.aiBody.isVisible = false
        parent.addView(controls.aiBody, index, layout)
        dialog.dismiss()
        onClosed()
    }
}
