package com.example.booking_app.feature.assistant.data

import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.feature.assistant.domain.*
import javax.inject.Inject

/** Navigation-only MVP. Never represents these shortcuts as live availability or booking reports. */
class NavigationAssistantReader @Inject constructor() : AssistantReader {
    override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions) = AssistantPresentation.create(
        "Bạn có thể tìm cơ sở, chọn ngày và khung giờ tại màn Tìm sân. Mở màn hình bên dưới để tiếp tục nhé.",
        actions = listOf(AssistantAction(AssistantActionKind.OPEN_SEARCH)), sourceVersion = "navigation-020")
    override suspend fun myBookings(period: String?) = AssistantPresentation.create(
        "Mở Lịch đặt để xem trạng thái, chi tiết và mã check-in của các đơn của bạn.",
        actions = listOf(AssistantAction(AssistantActionKind.OPEN_MY_BOOKINGS)), sourceVersion = "navigation-060")
    override suspend fun validateAction(action: AssistantAction) = action.kind in setOf(
        AssistantActionKind.OPEN_SEARCH, AssistantActionKind.OPEN_MY_BOOKINGS)
}
