package com.example.booking_app.core.assistant

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import com.example.booking_app.R
import com.example.booking_app.core.session.AppMode
import com.example.booking_app.core.session.AppRole
import com.example.booking_app.core.session.SessionState
import kotlinx.serialization.Serializable

@Serializable
enum class AssistantMode(val graphId: Int) {
    PLAYER(R.id.nav_player),
    OWNER(R.id.nav_owner),
    ADMIN(R.id.nav_admin),
}

data class AssistantScope(val uid: String?, val mode: AssistantMode)

object AssistantVisibilityPolicy {
    private val destinations = mapOf(
        AssistantMode.PLAYER to setOf(
            R.id.homeFragment, R.id.courtSearchFragment, R.id.courtDetailFragment,
            R.id.bookingSlotGridFragment, R.id.myBookingsFragment, R.id.bookingDetailFragment, R.id.accountFragment,
        ),
        AssistantMode.OWNER to setOf(
            R.id.ownerHomePlaceholderFragment, R.id.ownerCalendarFragment, R.id.ownerBookingsFragment,
            R.id.ownerChatListFragment, R.id.ownerVenueListFragment, R.id.ownerStatisticsFragment, R.id.accountFragment,
        ),
        AssistantMode.ADMIN to setOf(
            R.id.adminHomeFragment, R.id.adminApplicationQueueFragment, R.id.adminReportQueueFragment,
            R.id.adminUserManagementFragment, R.id.adminVenueManagementFragment, R.id.adminToolsDashboardFragment,
        ),
    )

    fun visible(mode: AssistantMode?, destination: Int): Boolean = destination in destinations[mode].orEmpty()

    fun activeGraph(controller: NavController): AssistantMode? {
        val destination = controller.currentDestination ?: return null
        destination.hierarchy.firstNotNullOfOrNull { graph ->
            AssistantMode.entries.firstOrNull { it.graphId == graph.id }
        }?.let { return it }
        // Tin nhắn Owner nằm trong graph chat dùng chung và được mở trên stack Owner.
        if (destination.id == R.id.ownerChatListFragment &&
            runCatching { controller.getBackStackEntry(R.id.nav_owner) }.isSuccess
        ) return AssistantMode.OWNER
        return null
    }

    fun scope(session: SessionState, appMode: AppMode, graph: AssistantMode?): AssistantScope? = when (graph) {
        AssistantMode.PLAYER -> when {
            appMode != AppMode.PLAYER -> null
            session is SessionState.SignedOut -> AssistantScope(null, graph)
            session is SessionState.SignedIn && session.appRole != AppRole.ADMIN -> AssistantScope(session.uid, graph)
            else -> null
        }
        AssistantMode.OWNER -> (session as? SessionState.SignedIn)
            ?.takeIf { appMode == AppMode.OWNER && it.appRole == AppRole.OWNER && it.managementAuthorized }
            ?.let { AssistantScope(it.uid, graph) }
        AssistantMode.ADMIN -> (session as? SessionState.SignedIn)
            ?.takeIf { it.appRole == AppRole.ADMIN && it.managementAuthorized }
            ?.let { AssistantScope(it.uid, graph) }
        null -> null
    }
}
