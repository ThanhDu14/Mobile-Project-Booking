package com.example.booking_app.feature.assistant.ui

import android.content.Context
import com.example.booking_app.R
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.core.assistant.AssistantActionKind.*
import com.example.booking_app.core.assistant.AssistantMode
import com.example.booking_app.feature.assistant.domain.AssistantDisplay
import com.example.booking_app.feature.assistant.domain.AssistantOperationsResult
import com.example.booking_app.feature.assistant.domain.AssistantOperationsStatus.*
import com.example.booking_app.feature.assistant.domain.AssistantPresentation
import com.example.booking_app.feature.owner.domain.statistics.OwnerStatisticsQuery
import com.example.booking_app.feature.owner.domain.statistics.OwnerStatisticsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

class AssistantOperationsPresentation @Inject constructor(
    @ApplicationContext private val context: Context,
    private val statistics: OwnerStatisticsRepository,
) {
    fun guide(mode: AssistantMode, target: AssistantActionKind? = null, checkIn: Boolean = false) =
        AssistantPresentation.create(
            context.getString(guideText(mode, target, checkIn)),
            actions = listOfNotNull(target?.let { AssistantAction(it) }),
            sourceVersion = "023",
        )

    fun error(mode: AssistantMode, code: String?) = context.getString(
        when (code) {
            "ASSISTANT_VENUE_UNAVAILABLE" -> R.string.assistant_venue_unavailable
            "ASSISTANT_FORBIDDEN" -> R.string.assistant_management_denied
            "MODEL_UNAVAILABLE", "MODEL_CAPABILITY_CHANGED" -> R.string.assistant_management_model_unavailable
            "RATE_LIMITED" -> R.string.assistant_management_rate
            else -> if (mode == AssistantMode.OWNER) R.string.assistant_owner_read_failed else R.string.assistant_admin_read_failed
        }
    )

    suspend fun answer(mode: AssistantMode, result: AssistantOperationsResult): AssistantPresentation {
        val targets = result.targets.distinct().filter { it.mode == mode }.take(3)
        val actions = targets.map { AssistantAction(it, venueId = result.venue?.id) }
        val dates = result.from?.let { start -> result.to?.let { end -> dates(start, end) } }
        val location = result.venue?.let { venue ->
            context.getString(R.string.assistant_summary_location, venue.name, dates.orEmpty())
        }
        var checkedAt = result.checkedAt
        var complete = true
        val text = when (result.status) {
            GUIDE -> if (targets.isEmpty()) context.getString(guideText(mode, null, false))
                else targets.joinToString("\n") { context.getString(guideText(mode, it, result.topic == "CHECK_IN")) }
            UNCLEAR -> context.getString(guideText(mode, null, false))
            SELECT_VENUE -> context.getString(R.string.assistant_choose_venue_prompt)
            NO_VENUE -> context.getString(R.string.assistant_no_owned_venues)
            INVALID_PERIOD -> context.getString(R.string.assistant_owner_period_prompt)
            INCOMPLETE -> context.getString(R.string.assistant_operations_incomplete)
            SUMMARY -> summary(result) ?: context.getString(R.string.assistant_operations_incomplete)
            STATISTICS -> {
                val stats = try {
                    val venue = requireNotNull(result.venue)
                    val start = LocalDate.parse(result.from)
                    val end = LocalDate.parse(result.to)
                    withTimeoutOrNull(6_000) { statistics.observe(venue.id, OwnerStatisticsQuery(start, end)).first() }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                if (stats == null) {
                    context.getString(R.string.assistant_operations_incomplete)
                } else {
                    checkedAt = stats.computedAt.toEpochMilli()
                    complete = !stats.isPartialPeriod && stats.hasCompleteRevenue && stats.hasOccupancyBasis
                    val revenue = if (stats.hasCompleteRevenue) context.getString(
                        R.string.assistant_owner_revenue_summary,
                        AssistantDisplay.money(stats.revenue.paidVnd),
                        AssistantDisplay.money(stats.revenue.depositedVnd),
                        AssistantDisplay.money(stats.revenue.refundedVnd),
                    ) else context.getString(R.string.assistant_owner_revenue_incomplete)
                    val occupancy = if (stats.hasOccupancyBasis) {
                        val percent = NumberFormat.getPercentInstance(Locale.forLanguageTag("vi-VN")).apply {
                            maximumFractionDigits = 1
                        }.format(stats.occupancyPercent / 100)
                        context.getString(R.string.assistant_owner_occupancy_summary, percent)
                    } else context.getString(R.string.assistant_owner_occupancy_incomplete)
                    "$revenue\n$occupancy"
                }
            }
        }
        return AssistantPresentation.create(
            listOfNotNull(location, text).joinToString("\n"),
            actions = actions,
            checkedAtMillis = checkedAt,
            complete = complete,
            sourceVersion = "023",
        )
    }

    private fun dates(from: String, to: String): String {
        val start = LocalDate.parse(from).format(DATE_FORMAT)
        if (from == to) return start
        return context.getString(R.string.assistant_date_range, start, LocalDate.parse(to).format(DATE_FORMAT))
    }

    private fun summary(result: AssistantOperationsResult): String? {
        val counts = result.counts ?: return null
        fun line(label: Int, count: Int?) = count?.takeIf { it >= 0 }?.let { context.getString(label, it) }
        return listOfNotNull(
            line(R.string.assistant_pending_applications_count, counts.pendingApplications),
            line(R.string.assistant_open_reports_count, counts.openReports),
            line(R.string.assistant_pending_bookings_count, counts.pendingBookings),
            line(R.string.assistant_confirmed_bookings_count, counts.confirmedBookings),
            line(R.string.assistant_completed_bookings_count, counts.completedBookings),
            line(R.string.assistant_waiting_checkin_count, counts.waitingCheckIn),
            line(R.string.assistant_checked_in_count, counts.checkedIn),
            line(R.string.assistant_booked_slots_count, counts.bookedSlots),
            line(R.string.assistant_blocked_slots_count, counts.blockedSlots),
        ).joinToString("\n").takeIf(String::isNotBlank)
    }

    private fun guideText(mode: AssistantMode, target: AssistantActionKind?, checkIn: Boolean) = when (target) {
        OPEN_OWNER_BOOKINGS -> if (checkIn) R.string.assistant_owner_check_in_guide else R.string.assistant_owner_bookings_guide
        OPEN_OWNER_CALENDAR -> R.string.assistant_owner_calendar_guide
        OPEN_OWNER_MESSAGES -> R.string.assistant_owner_messages_guide
        OPEN_OWNER_VENUES -> R.string.assistant_owner_venues_guide
        OPEN_OWNER_STATISTICS -> R.string.assistant_owner_statistics_guide
        OPEN_ADMIN_APPLICATIONS -> R.string.assistant_admin_applications_guide
        OPEN_ADMIN_REPORTS -> R.string.assistant_admin_reports_guide
        OPEN_ADMIN_USERS -> R.string.assistant_admin_users_guide
        OPEN_ADMIN_VENUES -> R.string.assistant_admin_venues_guide
        OPEN_ADMIN_TOOLS -> R.string.assistant_admin_tools_guide
        else -> if (mode == AssistantMode.OWNER) R.string.assistant_owner_welcome else R.string.assistant_admin_welcome
    }

    private companion object {
        val DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("vi-VN"))
    }
}
