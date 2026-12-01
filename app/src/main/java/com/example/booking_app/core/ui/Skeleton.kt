package com.example.booking_app.core.ui

import android.animation.ValueAnimator
import android.view.View
import android.view.animation.AnimationUtils
import androidx.core.view.isVisible
import com.example.booking_app.R

/** Hiện/ẩn skeleton (`include_skeleton_list.xml`) kèm hiệu ứng nhấp nháy (đứng yên khi máy tắt hiệu ứng). */
fun View.showSkeleton(show: Boolean) {
    isVisible = show
    if (!show) clearAnimation()
    else if (animation == null && ValueAnimator.areAnimatorsEnabled()) startAnimation(AnimationUtils.loadAnimation(context, R.anim.sn_skeleton_pulse))
}
