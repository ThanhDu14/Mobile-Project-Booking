package com.example.booking_app.core.assistant

import android.view.View

/** Màn có thanh hoặc nút hành động ở đáy; `MainActivity` giữ nút DuBai nằm phía trên view này. */
interface AssistantDockAnchor {
    /** `null` khi view của màn chưa có hoặc đã hủy. */
    val assistantDockAnchor: View?
}

/** Tọa độ theo px trong khung chứa nút DuBai (khung này đã trừ window insets). */
object AssistantDockPlacement {
    /**
     * Khoảng cần nâng nút lên để lề dưới của nút tính từ mép trên của thanh thay vì từ đáy khung.
     * Trả về 0 khi thanh không nằm cùng cột với nút; không nâng quá mép trên của khung.
     */
    fun lift(
        hostHeight: Int, dockLeft: Int, dockTop: Int, dockRight: Int,
        barLeft: Int, barTop: Int, barRight: Int,
    ): Int {
        if (dockRight <= barLeft || dockLeft >= barRight) return 0
        return (hostHeight - barTop).coerceIn(0, dockTop.coerceAtLeast(0))
    }
}
