package com.example.booking_app.feature.admin

import android.content.Context
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.R
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/** Device UI smoke tests for Feature 120 US3 User and Venue Management screens. */
@RunWith(AndroidJUnit4::class)
class AdminUserVenueScreensUiTest {

    @Test
    fun userAndVenueScreensInflateWithPrimaryActionsInLightDarkPhoneAndTabletModes() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val configurations = listOf(
            Configuration(target.resources.configuration).apply {
                smallestScreenWidthDp = 360
                screenWidthDp = 360
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_NO
            },
            Configuration(target.resources.configuration).apply {
                smallestScreenWidthDp = 360
                screenWidthDp = 360
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
            },
            Configuration(target.resources.configuration).apply {
                smallestScreenWidthDp = 600
                screenWidthDp = 600
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_NO
            },
            Configuration(target.resources.configuration).apply {
                smallestScreenWidthDp = 600
                screenWidthDp = 600
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
            },
        )

        val screens = listOf(
            R.layout.fragment_admin_user_management to listOf(
                R.id.layoutUserSearch,
                R.id.inputUserSearch,
                R.id.chipGroupUserFilter,
                R.id.chipFilterAllUsers,
                R.id.chipFilterOwners,
                R.id.chipFilterLocked,
                R.id.progressUserLoading,
                R.id.recyclerUsers,
                R.id.textUserNotFound,
                R.id.textUserError,
            ),
            R.layout.item_admin_user to listOf(
                R.id.layoutUserItem,
                R.id.textUserAvatar,
                R.id.textUserName,
                R.id.textUserContact,
                R.id.textUserTag,
            ),
            R.layout.dialog_admin_revoke_owner to listOf(
                R.id.textRevokeDialogTitle,
                R.id.textRevokeDialogMessage,
                R.id.layoutRevokeReason,
                R.id.inputRevokeReason,
                R.id.buttonCancelRevoke,
                R.id.buttonConfirmRevoke,
            ),
            R.layout.fragment_admin_venue_management to listOf(
                R.id.toolbar,
                R.id.buttonRefreshVenues,
                R.id.layoutVenueSearch,
                R.id.inputVenueSearch,
                R.id.chipGroupVenueFilter,
                R.id.chipVenueAll,
                R.id.chipVenueActive,
                R.id.chipVenueSetup,
                R.id.chipVenueHidden,
                R.id.chipVenueLocked,
                R.id.recyclerVenues,
                R.id.progressVenueLoading,
                R.id.textVenueEmpty,
                R.id.textVenueError,
            ),
            R.layout.sheet_admin_venue_detail to listOf(
                R.id.sheetVenueStatus,
                R.id.sheetVenueName,
                R.id.sheetLockButton,
                R.id.sheetUnlockGroup,
                R.id.sheetUnlockActive,
                R.id.sheetUnlockHidden,
            ),
        )

        configurations.forEach { configuration ->
            val configuredContext: Context = target.createConfigurationContext(configuration)
            val themedContext = ContextThemeWrapper(configuredContext, R.style.Theme_Bookingapp)
            screens.forEach { (layoutId, actionIds) ->
                var root: View? = null
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    root = LayoutInflater.from(themedContext).inflate(layoutId, null, false)
                }
                assertNotNull("Layout $layoutId must inflate for $configuration", root)
                actionIds.forEach { id ->
                    val action = root!!.findViewById<View>(id)
                    assertNotNull("View $id missing in layout $layoutId", action)
                }
            }
        }
    }
}
