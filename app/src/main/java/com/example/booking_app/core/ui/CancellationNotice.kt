package com.example.booking_app.core.ui

import android.content.Context
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import com.example.booking_app.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder

internal fun cancellationNotice(context: Context, title: Int): MaterialAlertDialogBuilder {
    val closeIcon = AppCompatResources.getDrawable(context, R.drawable.ic_close_24)?.mutate()
    closeIcon?.setTint(ContextCompat.getColor(context, R.color.sn_danger))
    return MaterialAlertDialogBuilder(context).setIcon(closeIcon).setTitle(title)
}
