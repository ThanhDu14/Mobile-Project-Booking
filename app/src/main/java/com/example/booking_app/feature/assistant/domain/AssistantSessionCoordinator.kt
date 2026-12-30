package com.example.booking_app.feature.assistant.domain

import com.example.booking_app.core.session.LocalSessionEndHook
import com.example.booking_app.core.session.SignOutReason
import com.example.booking_app.feature.assistant.data.AssistantHistoryDisk
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssistantSessionCoordinator @Inject constructor(
    private val operations: AssistantHistoryOperationCoordinator,
    private val disk: AssistantHistoryDisk
) : LocalSessionEndHook {
    override suspend fun end(uid: String, reason: SignOutReason?) {
        operations.deactivate(uid)
        if (reason == SignOutReason.ACCOUNT_DELETED) operations.clear(uid) { disk.delete(uid) }
    }
}
