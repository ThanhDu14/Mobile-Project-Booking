package com.example.booking_app.core.session

import androidx.navigation.NavController
import androidx.navigation.NavDeepLinkRequest
import androidx.navigation.NavGraph
import androidx.navigation.navDeepLink
import androidx.navigation.navOptions
import com.example.booking_app.R
import javax.inject.Inject

/**
 * Bấm avatar ở header dùng chung (spec 011 FR-029, FR-030). Tính năng khác gọi interface này, không
 * navigate thẳng tới `nav_account`.
 */
interface AccountEntryNavigator {
    fun open(navController: NavController)
}

class DefaultAccountEntryNavigator @Inject constructor(
    private val sessionManager: SessionManager,
    private val authNavigator: AuthNavigator,
    private val appModeController: AppModeController,
) : AccountEntryNavigator {

    override fun open(navController: NavController) {
        val current = navController.currentDestination
        val session = sessionManager.sessionState.value as? SessionState.SignedIn
        if (session == null) {
            if (current?.parent?.id == R.id.nav_auth) return
            // Không returnTo: đăng nhập xong pop nav_auth là về đúng tab đang xem (FR-030).
            authNavigator.openLogin(navController, null)
            return
        }

        if (current?.id == R.id.accountFragment) return
        val options = navOptions { launchSingleTop = true }
        if (current?.getAction(R.id.action_global_account) != null) {
            navController.navigate(R.id.action_global_account, null, options)
            return
        }

        // A shared graph such as nav_chat has no local account action. Register the link on
        // the account graph for the active role so Navigation can reach it across graphs.
        val rootId = rootGraphFor(session.appRole, appModeController.modeFor(session))
        val roleGraph = navController.graph.findNode(rootId) as? NavGraph ?: return
        val accountGraph = roleGraph.findNode(R.id.nav_account) ?: return
        val accountAction = if (rootId == R.id.nav_owner) OPEN_OWNER_ACCOUNT else OPEN_PLAYER_ACCOUNT
        val request = NavDeepLinkRequest.Builder.fromAction(accountAction).build()
        if (!accountGraph.hasDeepLink(request)) {
            accountGraph.addDeepLink(navDeepLink { action = accountAction })
        }
        navController.navigate(request, options)
    }

    private companion object {
        const val OPEN_OWNER_ACCOUNT = "com.example.booking_app.action.OPEN_OWNER_ACCOUNT"
        const val OPEN_PLAYER_ACCOUNT = "com.example.booking_app.action.OPEN_PLAYER_ACCOUNT"
    }
}
