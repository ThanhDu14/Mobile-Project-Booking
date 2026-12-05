package com.example.booking_app.core.assistant

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.navOptions
import com.example.booking_app.R
import javax.inject.Inject

/** Native destination allowlist; no URL, arbitrary graph ID or business mutation from chat. */
class DefaultAssistantNavigator @Inject constructor() : AssistantNavigator {
    override fun open(controller: NavController, action: AssistantAction) {
        check(controller.currentDestination?.hierarchy?.any { it.id == R.id.nav_player } == true)
        val target = when (action.kind) {
            AssistantActionKind.OPEN_SEARCH -> R.id.courtSearchFragment
            AssistantActionKind.OPEN_MY_BOOKINGS -> R.id.myBookingsFragment
            else -> error("ASSISTANT_ACTION_NOT_SUPPORTED")
        }
        controller.navigate(target, null, navOptions { launchSingleTop = true })
    }
}
