package com.example.booking_app.core.ui.motion

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.annotation.IdRes
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.fragment.findNavController
import com.example.booking_app.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.color.MaterialColors
import com.google.android.material.transition.MaterialFadeThrough
import com.google.android.material.transition.MaterialSharedAxis

/**
 * Chuyển động dùng chung cho mọi màn trong NavHost, để không màn nào phải tự khai báo:
 * - màn gốc của tab: mờ dần đổi chỗ (fade through); màn con: trượt ngang + mờ (shared axis X), quay lại thì trượt ngược.
 * - nút chính (nút tô màu primary): rung nhẹ khi thả tay.
 * Màn nào đã tự đặt transition thì giữ nguyên. Hiệu ứng tự tắt khi người dùng tắt animation trong cài đặt hệ thống.
 */
class ScreenMotion(private val tabRoots: Set<Int>) : FragmentManager.FragmentLifecycleCallbacks() {

    override fun onFragmentCreated(fm: FragmentManager, f: Fragment, savedInstanceState: Bundle?) {
        // Chỉ màn đích của navigation; bỏ hộp thoại, bottom sheet và fragment con trong ViewPager.
        if (f is DialogFragment || f.parentFragment !is NavHostFragment) return
        if (f.enterTransition != null || f.exitTransition != null) return
        val duration = f.resources.getInteger(R.integer.motion_long).toLong()
        val destinationId = runCatching { f.findNavController().currentDestination?.id }.getOrNull()
        if (destinationId != null && destinationId in tabRoots) {
            f.enterTransition = MaterialFadeThrough().setDuration(duration)
            f.exitTransition = MaterialFadeThrough().setDuration(duration)
            f.reenterTransition = MaterialFadeThrough().setDuration(duration)
            f.returnTransition = MaterialFadeThrough().setDuration(duration)
        } else {
            f.enterTransition = MaterialSharedAxis(MaterialSharedAxis.X, true).setDuration(duration)
            f.returnTransition = MaterialSharedAxis(MaterialSharedAxis.X, false).setDuration(duration)
            f.exitTransition = MaterialSharedAxis(MaterialSharedAxis.X, true).setDuration(duration)
            f.reenterTransition = MaterialSharedAxis(MaterialSharedAxis.X, false).setDuration(duration)
        }
    }

    override fun onFragmentViewCreated(fm: FragmentManager, f: Fragment, v: View, savedInstanceState: Bundle?) {
        if (f is DialogFragment || f.parentFragment !is NavHostFragment) return
        // Cả màn trượt như một khối, không phải từng view con trượt riêng.
        (v as? ViewGroup)?.isTransitionGroup = true
        addPrimaryButtonHaptics(v, MaterialColors.getColor(v, androidx.appcompat.R.attr.colorPrimary))
    }

    // shortcut: gắn OnTouchListener lên nút sẽ thay listener cũ nếu có; hiện không MaterialButton nào tự đặt
    // OnTouchListener. Khi cần thì đổi sang performHapticFeedback trong click listener của nút đó.
    @SuppressLint("ClickableViewAccessibility")
    private fun addPrimaryButtonHaptics(view: View, primary: Int) {
        if (view is MaterialButton) {
            // Nút liền nhau trong nhóm toggle mà thu nhỏ khi nhấn thì hở khe giữa các viền.
            if (view.parent is MaterialButtonToggleGroup) view.stateListAnimator = null
            if (view.strokeWidth == 0 && view.backgroundTintList?.defaultColor == primary) {
                view.setOnTouchListener { b, e ->
                    if (e.action == MotionEvent.ACTION_UP && b.isPressed && b.isEnabled) {
                        b.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    }
                    false
                }
            }
        } else if (view is ViewGroup && view !is androidx.recyclerview.widget.RecyclerView) {
            for (i in 0 until view.childCount) addPrimaryButtonHaptics(view.getChildAt(i), primary)
        }
    }

    companion object {
        /** Gọi một lần trong Activity.onCreate. `tabRoots`: id màn gốc của các tab ở BottomNav. */
        fun install(fm: FragmentManager, @IdRes vararg tabRoots: Int) {
            fm.registerFragmentLifecycleCallbacks(ScreenMotion(tabRoots.toSet()), true)
        }
    }
}
