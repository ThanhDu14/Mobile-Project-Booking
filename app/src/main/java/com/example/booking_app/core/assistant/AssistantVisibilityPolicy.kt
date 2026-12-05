package com.example.booking_app.core.assistant

import com.example.booking_app.R
import com.example.booking_app.core.session.AppMode

object AssistantVisibilityPolicy {
    private val destinations = setOf(R.id.homeFragment, R.id.courtSearchFragment, R.id.courtDetailFragment,
        R.id.bookingSlotGridFragment, R.id.myBookingsFragment, R.id.bookingDetailFragment, R.id.accountFragment)
    fun visible(playerGraph: Boolean, mode: AppMode, destination: Int): Boolean =
        playerGraph && mode == AppMode.PLAYER && destination in destinations
}
