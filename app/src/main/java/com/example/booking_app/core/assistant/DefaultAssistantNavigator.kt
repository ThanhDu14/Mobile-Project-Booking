package com.example.booking_app.core.assistant

import android.net.Uri
import android.os.Bundle
import androidx.navigation.NavController
import androidx.navigation.NavDeepLinkRequest
import androidx.navigation.navOptions
import com.example.booking_app.R
import javax.inject.Inject

/** Native destination allowlist; no URL, arbitrary graph ID or business mutation from chat. */
class DefaultAssistantNavigator @Inject constructor() : AssistantNavigator {
    override fun open(controller: NavController, action: AssistantAction) {
        check(AssistantVisibilityPolicy.activeGraph(controller) == action.kind.mode)
        val args = Bundle()
        fun id(value: String?): String = requireNotNull(value).also { require(it.matches(Regex("[A-Za-z0-9_-]{1,128}"))) }
        fun venue() {
            args.putString("venueId", id(action.venueId))
            if (action.date != null && action.startTime != null && action.endTime != null) {
                val window = requireNotNull(com.example.booking_app.core.schedule.BookingSearchWindow.parse(action.date, action.startTime, action.endTime))
                args.putString("date", window.dateKey()); args.putString("startTime", window.start.toHhmm()); args.putString("endTime", window.end.toHhmm())
            }
        }
        val target = when (action.kind) {
            AssistantActionKind.OPEN_SEARCH -> R.id.courtSearchFragment
            AssistantActionKind.OPEN_MY_BOOKINGS -> R.id.myBookingsFragment
            AssistantActionKind.OPEN_VENUE -> { venue(); R.id.courtDetailFragment }
            AssistantActionKind.OPEN_BOOKING_GRID -> { venue(); R.id.bookingSlotGridFragment }
            AssistantActionKind.OPEN_RECURRING_BOOKING -> { venue(); R.id.bookingRecurringConfigFragment }
            AssistantActionKind.OPEN_BOOKING_DETAIL -> { args.putString("bookingId", id(action.bookingId)); R.id.bookingDetailFragment }
            AssistantActionKind.OPEN_OWNER_BOOKINGS -> R.id.ownerBookingsFragment
            AssistantActionKind.OPEN_OWNER_CALENDAR -> R.id.ownerCalendarFragment
            AssistantActionKind.OPEN_OWNER_MESSAGES -> R.id.ownerChatListFragment
            AssistantActionKind.OPEN_OWNER_VENUES -> R.id.ownerVenueListFragment
            AssistantActionKind.OPEN_OWNER_STATISTICS -> R.id.ownerStatisticsFragment
            AssistantActionKind.OPEN_ADMIN_APPLICATIONS -> R.id.adminApplicationQueueFragment
            AssistantActionKind.OPEN_ADMIN_REPORTS -> R.id.adminReportQueueFragment
            AssistantActionKind.OPEN_ADMIN_USERS -> R.id.adminUserManagementFragment
            AssistantActionKind.OPEN_ADMIN_VENUES -> R.id.adminVenueManagementFragment
            AssistantActionKind.OPEN_ADMIN_TOOLS -> R.id.adminToolsDashboardFragment
            AssistantActionKind.OPEN_GUIDE -> error("ASSISTANT_ACTION_NOT_SUPPORTED")
        }
        val queueShortcut = target == R.id.adminApplicationQueueFragment || target == R.id.adminReportQueueFragment
        when (target) {
            R.id.adminApplicationQueueFragment -> args.putString("initialApplicationStatus", "PENDING")
            R.id.adminReportQueueFragment -> args.putBoolean("showOpenReports", true)
        }
        val source = controller.currentBackStackEntry
        if (!queueShortcut && action.kind.mode != AssistantMode.PLAYER && source?.destination?.id == target) return
        when {
            target == R.id.ownerChatListFragment -> {
                val request = NavDeepLinkRequest.Builder.fromUri(Uri.parse("smashnow://chat/owner")).build()
                controller.navigate(request, navOptions { launchSingleTop = true })
            }
            controller.currentDestination?.id == R.id.ownerChatListFragment -> {
                // Typed destinations in nav_owner are reachable from the shared chat graph by route.
                val route = when (target) {
                    R.id.ownerBookingsFragment -> "owner/bookings"
                    R.id.ownerCalendarFragment -> "owner/calendar"
                    R.id.ownerVenueListFragment -> "owner/venues"
                    R.id.ownerStatisticsFragment -> "owner/statistics"
                    else -> error("ASSISTANT_ACTION_NOT_SUPPORTED")
                }
                val venue = action.venueId
                controller.navigate(if (venue != null) "$route?venueId=${id(venue)}" else route)
            }
            else -> {
                if (action.kind.mode == AssistantMode.OWNER) {
                    action.venueId?.let { args.putString("venueId", id(it)) }
                }
                controller.navigate(target, args, navOptions { launchSingleTop = !queueShortcut })
            }
        }
        check(controller.currentDestination?.id == target && (!queueShortcut || controller.currentBackStackEntry !== source))
    }
}
