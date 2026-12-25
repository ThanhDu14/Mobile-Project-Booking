package com.example.booking_app.core.assistant

import android.os.Bundle
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.navOptions
import com.example.booking_app.R
import javax.inject.Inject

/** Native destination allowlist; no URL, arbitrary graph ID or business mutation from chat. */
class DefaultAssistantNavigator @Inject constructor() : AssistantNavigator {
    override fun open(controller: NavController, action: AssistantAction) {
        check(controller.currentDestination?.hierarchy?.any { it.id == R.id.nav_player } == true)
        val args = Bundle()
        fun id(value: String?): String = requireNotNull(value).also { require(it.matches(Regex("[A-Za-z0-9_-]{1,128}"))) }
        fun venue() {
            args.putString("venueId", id(action.venueId))
            if (action.date != null && action.startTime != null && action.endTime != null) {
                val window = requireNotNull(com.example.booking_app.core.schedule.BookingSearchWindow.parse(action.date, action.startTime, action.endTime))
                args.putString("date", window.dateKey()); args.putString("startTime", window.start.toHhmm()); args.putString("endTime", window.end.toHhmm())
            }
        }
        val target = destinationFor(action.kind)
        when (action.kind) {
            AssistantActionKind.OPEN_SEARCH -> {
                if (action.nearest) args.putBoolean("assistantNearest", true)
            }
            AssistantActionKind.OPEN_VENUE -> venue()
            AssistantActionKind.OPEN_RECURRING_BOOKING -> args.putString("venueId", id(action.venueId))
            AssistantActionKind.OPEN_BOOKING_GRID -> {
                venue()
                if (action.courtId != null && action.quotedHourly != null && args.containsKey("date")) {
                    args.putString("courtId", id(action.courtId))
                    args.putString("assistantActionId", id(action.actionId))
                    action.priceConstraint?.let { price ->
                        require(price.unit == "HOUR" || price.unit == "TOTAL")
                        args.putString("assistantPriceUnit", price.unit)
                        price.minVnd?.let { args.putLong("assistantMin", it) }
                        price.maxVnd?.let { args.putLong("assistantMax", it) }
                    }
                    args.putLong("assistantHourly", action.quotedHourly)
                }
            }
            AssistantActionKind.OPEN_BOOKING_DETAIL -> args.putString("bookingId", id(action.bookingId))
            AssistantActionKind.OPEN_MY_BOOKINGS -> Unit
            AssistantActionKind.OPEN_GUIDE -> error("ASSISTANT_ACTION_NOT_SUPPORTED")
        }
        controller.navigate(target, args, navOptions { launchSingleTop = target != R.id.bookingSlotGridFragment })
    }

    internal fun destinationFor(kind: AssistantActionKind): Int = when (kind) {
        AssistantActionKind.OPEN_SEARCH -> R.id.courtSearchFragment
        AssistantActionKind.OPEN_MY_BOOKINGS -> R.id.myBookingsFragment
        AssistantActionKind.OPEN_VENUE -> R.id.nav_court_detail
        AssistantActionKind.OPEN_BOOKING_GRID -> R.id.bookingSlotGridFragment
        AssistantActionKind.OPEN_RECURRING_BOOKING -> R.id.bookingRecurringConfigFragment
        AssistantActionKind.OPEN_BOOKING_DETAIL -> R.id.bookingDetailFragment
        AssistantActionKind.OPEN_GUIDE -> error("ASSISTANT_ACTION_NOT_SUPPORTED")
    }
}
