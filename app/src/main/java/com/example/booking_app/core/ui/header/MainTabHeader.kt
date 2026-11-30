package com.example.booking_app.core.ui.header

import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.booking_app.core.session.AccountAvatarSource
import com.example.booking_app.core.session.AccountEntryNavigator
import com.example.booking_app.databinding.ViewMainTabHeaderBinding
import kotlinx.coroutines.launch

/**
 * Gắn header dùng chung vào màn gốc của một tab (spec 011 US8, contracts/ui-screens.md §5). Tab chỉ đặt
 * `tabTitle`/`tabSubtitle` rồi gọi hàm này trong `onViewCreated`; avatar và việc bấm avatar do 011 lo.
 */
object MainTabHeader {

    fun bind(
        fragment: Fragment,
        header: ViewMainTabHeaderBinding,
        avatarSource: AccountAvatarSource,
        accountEntryNavigator: AccountEntryNavigator,
    ) {
        if (header.tabActions.findViewWithTag<android.view.View>("notification-entry") == null) {
            header.tabActions.addView(androidx.appcompat.widget.AppCompatImageButton(fragment.requireContext(), null, android.R.attr.borderlessButtonStyle).apply {
                tag = "notification-entry"
                setImageResource(com.example.booking_app.R.drawable.ic_notifications_none_24)
                contentDescription = context.getString(com.example.booking_app.R.string.notification_title)
                val size = resources.getDimensionPixelSize(com.example.booking_app.R.dimen.touch_min)
                layoutParams = android.widget.LinearLayout.LayoutParams(size, size)
                setOnClickListener { fragment.findNavController().navigate(android.net.Uri.parse("smashnow://notifications")) }
            })
        }
        header.accountAvatar.setOnClickListener { accountEntryNavigator.open(fragment.findNavController()) }
        val owner = fragment.viewLifecycleOwner
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                avatarSource.state.collect(header.accountAvatar::render)
            }
        }
    }

    /**
     * Header cho màn gốc tab của giao diện không có luồng tài khoản (admin: `nav_admin` không include
     * `nav_account`/thông báo). Giữ đúng bố cục header dùng chung, chỉ ẩn avatar.
     */
    fun bindWithoutAccount(header: ViewMainTabHeaderBinding) {
        header.accountAvatar.visibility = android.view.View.GONE
        // Giữ chiều cao hàng như khi có avatar để tiêu đề thẳng hàng với các tab khác.
        header.root.minimumHeight = header.root.resources.getDimensionPixelSize(com.example.booking_app.R.dimen.account_header_avatar_size)
    }

    /**
     * Thêm một nút biểu tượng vào `tabActions` (làm mới, gửi thông báo...). Gọi lại nhiều lần với cùng `tag`
     * không tạo nút trùng. Trả về nút để màn tự bật/tắt.
     */
    fun addAction(
        header: ViewMainTabHeaderBinding,
        tag: String,
        @androidx.annotation.DrawableRes icon: Int,
        @androidx.annotation.StringRes contentDescription: Int,
        onClick: () -> Unit,
    ): android.widget.ImageButton {
        val existing = header.tabActions.findViewWithTag<android.widget.ImageButton>(tag)
        val button = existing ?: androidx.appcompat.widget.AppCompatImageButton(
            header.root.context,
            null,
            android.R.attr.borderlessButtonStyle,
        ).also { btn ->
            btn.tag = tag
            val size = btn.resources.getDimensionPixelSize(com.example.booking_app.R.dimen.touch_min)
            btn.layoutParams = android.widget.LinearLayout.LayoutParams(size, size)
            btn.scaleType = android.widget.ImageView.ScaleType.CENTER
            btn.imageTintList = com.google.android.material.color.MaterialColors.getColorStateListOrNull(
                btn.context,
                com.google.android.material.R.attr.colorOnSurface,
            )
            header.tabActions.addView(btn, 0)
        }
        button.setImageResource(icon)
        button.contentDescription = header.root.context.getString(contentDescription)
        button.setOnClickListener { onClick() }
        return button
    }
}
