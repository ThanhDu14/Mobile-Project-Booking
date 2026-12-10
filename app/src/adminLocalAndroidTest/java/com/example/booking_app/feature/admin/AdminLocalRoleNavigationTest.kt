package com.example.booking_app.feature.admin

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.view.View
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.espresso.util.TreeIterables
import com.example.booking_app.MainActivity
import com.example.booking_app.R
import com.example.booking_app.core.session.AppRole
import com.example.booking_app.core.session.SessionPrefs
import com.example.booking_app.testing.EmulatorAdmin
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.net.HttpURLConnection
import java.net.URI
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.endsWith
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import com.google.android.material.R as MaterialR

/** Exercises MainActivity and its real NavHost using isolated Firebase Emulator accounts. */
@HiltAndroidTest
class AdminLocalRoleNavigationTest {
    @get:Rule val hilt = HiltAndroidRule(this)
    @Inject lateinit var auth: FirebaseAuth
    @Inject lateinit var prefs: SessionPrefs

    private val firestore = EmulatorAdmin(PROJECT, "127.0.0.1:18080")
    private val documents = mutableListOf<String>()
    private val dateField = isAssignableFrom(TextInputEditText::class.java)
    private val chooseDate = withContentDescription(R.string.form_choose_date)

    @Before fun prepare(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        check(context.packageName.endsWith(".adminlocal"))
        hilt.inject()
        check(auth.app.options.projectId == PROJECT)
        auth.signOut()
        prefs.setWelcomeSeen()
    }

    @After fun removeFixtures(): Unit = runBlocking {
        if (!::auth.isInitialized) return@runBlocking
        try {
            auth.currentUser?.delete()?.await()
        } finally {
            auth.signOut()
            documents.asReversed().forEach(firestore::delete)
        }
    }

    @Test fun ownerCalendarAcceptsTypingAndPickerAndKeepsDateOnCancel(): Unit = runBlocking {
        signIn(AppRole.OWNER)
        launch().use { scenario ->
            tap(R.id.tab_owner_schedule)
            assertDestination(scenario, R.id.ownerCalendarFragment, R.id.nav_owner)
            onView(chooseDate).perform(click())
            onView(dateField).inRoot(isDialog()).perform(replaceText("31/02/2030"), closeSoftKeyboard())
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())
            onView(withText(R.string.form_invalid_date)).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(dateField).inRoot(isDialog()).perform(replaceText("10/01/2030"), closeSoftKeyboard())
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())
            assertPeriod("10/01/2030")

            onView(chooseDate).perform(click())
            onView(withId(MaterialR.id.text_input_end_icon)).inRoot(isDialog()).perform(click())
            onView(allOf(withText("11"), isDescendantOfA(withId(MaterialR.id.month_grid)), isDisplayed()))
                .inRoot(isDialog()).perform(click())
            onView(withId(MaterialR.id.confirm_button)).inRoot(isDialog()).perform(click())
            onView(dateField).inRoot(isDialog()).check(matches(withText("11/01/2030")))
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())
            assertPeriod("11/01/2030")

            onView(chooseDate).perform(click())
            onView(dateField).inRoot(isDialog()).perform(replaceText("12/01/2030"), closeSoftKeyboard())
            onView(withId(android.R.id.button2)).inRoot(isDialog()).perform(click())
            assertPeriod("11/01/2030")
        }
    }

    @Test fun ownerAccountReselectAndBackKeepCalendarAndBookingsState(): Unit = runBlocking {
        signIn(AppRole.OWNER)
        launch().use { scenario ->
            tap(R.id.tab_owner_bookings)
            tap(R.id.filterPast)
            assertAccountRoundTrip(scenario, R.id.nav_owner, R.id.tab_owner_bookings, R.id.ownerBookingsFragment) {
                onView(withId(R.id.filterPast)).check(matches(isChecked()))
            }

            tap(R.id.tab_owner_schedule)
            tap(R.id.weekMode)
            assertAccountRoundTrip(scenario, R.id.nav_owner, R.id.tab_owner_schedule, R.id.ownerCalendarFragment) {
                onView(withId(R.id.weekMode)).check(matches(isChecked()))
            }
        }
    }

    @Test fun ownerChatAvatarPreservesFilterAndThreadDeepLinks(): Unit = runBlocking {
        val owner = signIn(AppRole.OWNER)
        val chatId = "navigation-$owner"
        seed("chats/$chatId", mapOf(
            "type" to "DIRECT",
            "status" to "ACTIVE",
            "ownerId" to owner,
            "playerId" to "test-customer",
            "memberIds" to listOf(owner, "test-customer"),
            "memberSnapshots" to mapOf("test-customer" to mapOf("displayName" to CUSTOMER)),
            "venueId" to "test-venue",
            "venueSnapshot" to mapOf("name" to VENUE),
            "unreadCounts" to mapOf(owner to 1),
            "updatedAt" to Instant.now(),
        ))
        seed("chats/$chatId/participants/$owner", mapOf("userId" to owner, "lastReadAt" to Instant.EPOCH))
        val venueFilter = allOf(withText(VENUE), isDescendantOfA(withId(R.id.ownerFilters)))
        val rowTitle = allOf(withId(R.id.chatTitle), withText(CUSTOMER))

        launch().use { scenario ->
            tap(R.id.tab_owner_messages)
            awaitDisplayed(rowTitle)
            onView(venueFilter).perform(scrollTo(), click())
            assertAccountRoundTrip(scenario, R.id.nav_owner, R.id.tab_owner_messages, R.id.ownerChatListFragment) {
                onView(venueFilter).check(matches(isChecked()))
            }
            awaitDisplayed(rowTitle)
            onView(rowTitle).perform(click())
            assertDestination(scenario, R.id.chatFragment, R.id.nav_owner, chatId)
            pressBack()
            assertDestination(scenario, R.id.ownerChatListFragment, R.id.nav_owner)
            onView(venueFilter).check(matches(isChecked()))
        }

        launch("smashnow://chat/owner").use { scenario ->
            awaitDisplayed(rowTitle)
            assertDestination(scenario, R.id.ownerChatListFragment, R.id.nav_owner)
            tap(R.id.accountAvatar)
            assertDestination(scenario, R.id.accountFragment, R.id.nav_owner)
            pressBack()
            assertDestination(scenario, R.id.ownerChatListFragment, R.id.nav_owner)
        }
        launch("smashnow://chat/$chatId").use { scenario ->
            awaitDisplayed(withId(R.id.messageInput))
            assertDestination(scenario, R.id.chatFragment, R.id.nav_owner, chatId)
            pressBack()
            assertDestination(scenario, R.id.ownerHomePlaceholderFragment, R.id.nav_owner)
        }
    }

    @Test fun playerTabsFromInboxAndAccountKeepTheSearchScreen(): Unit = runBlocking {
        signIn(AppRole.PLAYER)
        launch().use { scenario ->
            awaitDisplayed(withId(R.id.tab_home))
            onView(withContentDescription(R.string.notification_title)).perform(click())
            assertDestination(scenario, R.id.notificationFragment, R.id.nav_player)
            tap(R.id.tab_search)
            assertDestination(scenario, R.id.courtSearchFragment, R.id.nav_player)
            onView(withId(R.id.keyword)).perform(replaceText("Smash"), closeSoftKeyboard())
            assertAccountRoundTrip(scenario, R.id.nav_player, R.id.tab_search, R.id.courtSearchFragment) {
                onView(withId(R.id.keyword)).check(matches(withText("Smash")))
            }
            onView(withContentDescription(R.string.notification_title)).perform(click())
            tap(R.id.tab_search)
            assertDestination(scenario, R.id.courtSearchFragment, R.id.nav_player)
            onView(withId(R.id.keyword)).check(matches(withText("Smash")))
        }
    }

    @Test fun guestAvatarOpensLoginAndBackReturnsToTheSourceTab() {
        launch().use { scenario ->
            tap(R.id.tab_search)
            tap(R.id.accountAvatar)
            assertDestination(scenario, R.id.loginFragment, R.id.nav_player)
            pressBack()
            assertDestination(scenario, R.id.courtSearchFragment, R.id.nav_player)
        }
    }

    @Test fun adminSwitchesTabsFromInboxAndOpensTheVoucherDatePicker(): Unit = runBlocking {
        signIn(AppRole.ADMIN)
        launch("smashnow://notifications").use { scenario ->
            awaitDisplayed(withId(R.id.tab_admin_tools))
            assertDestination(scenario, R.id.notificationFragment, R.id.nav_admin)
            tap(R.id.tab_admin_tools)
            assertDestination(scenario, R.id.adminToolsDashboardFragment, R.id.nav_admin)
            onView(withId(R.id.cardNavVouchers)).perform(scrollTo(), click())
            assertDestination(scenario, R.id.adminSystemVouchersFragment, R.id.nav_admin)
            onView(allOf(
                withId(MaterialR.id.text_input_end_icon),
                isDescendantOfA(withId(R.id.layoutVoucherValidFrom)),
            )).perform(scrollTo(), click())
            onView(withId(MaterialR.id.cancel_button)).inRoot(isDialog()).perform(click())
            pressBack()
            assertDestination(scenario, R.id.adminToolsDashboardFragment, R.id.nav_admin)
            tap(R.id.tab_admin_users)
            assertDestination(scenario, R.id.adminUserManagementFragment, R.id.nav_admin)
        }
    }

    private fun assertAccountRoundTrip(
        scenario: ActivityScenario<MainActivity>,
        roleGraph: Int,
        tab: Int,
        screen: Int,
        checkSourceState: () -> Unit,
    ) {
        var source: NavBackStackEntry? = null
        scenario.onActivity { source = controller(it).currentBackStackEntry }
        for (returnViaBack in listOf(true, false)) {
            tap(R.id.accountAvatar)
            assertDestination(scenario, R.id.accountFragment, roleGraph)
            scenario.onActivity { activity ->
                val nav = controller(activity)
                assertSame(source, nav.previousBackStackEntry)
                assertEquals(roleGraph, nav.currentDestination?.parent?.parent?.id)
                assertEquals(tab, activity.findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId)
            }
            if (returnViaBack) pressBack() else tap(tab)
            assertDestination(scenario, screen, roleGraph)
            scenario.onActivity { assertSame(source, controller(it).currentBackStackEntry) }
            checkSourceState()
        }
    }

    private fun assertPeriod(date: String) {
        onView(withId(R.id.periodLabel)).check(matches(withText(endsWith(date))))
    }

    private fun assertDestination(scenario: ActivityScenario<MainActivity>, screen: Int, roleGraph: Int, chatId: String? = null) {
        scenario.onActivity { activity ->
            val nav = controller(activity)
            assertEquals(activity.resources.getResourceEntryName(screen), screen, nav.currentDestination?.id)
            assertEquals(roleGraph, nav.getBackStackEntry(roleGraph).destination.id)
            if (chatId != null) assertEquals(chatId, nav.currentBackStackEntry?.arguments?.getString("chatId"))
        }
    }

    private fun controller(activity: MainActivity): NavController =
        (activity.supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment).navController

    private fun launch(link: String? = null): ActivityScenario<MainActivity> =
        if (link == null) ActivityScenario.launch(MainActivity::class.java)
        else ActivityScenario.launch(Intent(Intent.ACTION_VIEW, Uri.parse(link))
            .setClass(ApplicationProvider.getApplicationContext(), MainActivity::class.java))

    private fun tap(id: Int) {
        val view = withId(id)
        awaitDisplayed(view)
        onView(view).perform(click())
    }

    private fun awaitDisplayed(matcher: Matcher<View>) {
        onView(isRoot()).perform(object : ViewAction {
            override fun getConstraints() = isRoot()
            override fun getDescription() = "Wait for $matcher"
            override fun perform(controller: UiController, root: View) {
                val deadline = SystemClock.uptimeMillis() + 12_000
                do {
                    if (TreeIterables.breadthFirstViewTraversal(root).any { matcher.matches(it) && isDisplayed().matches(it) }) return
                    controller.loopMainThreadForAtLeast(100)
                } while (SystemClock.uptimeMillis() < deadline)
                throw AssertionError("View did not appear: $matcher")
            }
        })
    }

    private suspend fun signIn(role: AppRole): String {
        val email = "navigation-" + UUID.randomUUID() + "@example.test"
        val user = requireNotNull(auth.createUserWithEmailAndPassword(email, TEST_PASSWORD).await().user)
        val connection = URI("http://127.0.0.1:19099/identitytoolkit.googleapis.com/v1/projects/$PROJECT/accounts:update")
            .toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Authorization", "Bearer owner")
            connection.doOutput = true
            val body = JSONObject().put("localId", user.uid).put("emailVerified", true)
                .put("customAttributes", JSONObject().put("appRole", role.name).toString())
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            check(connection.responseCode == 200) { "Auth Emulator could not set the fixture role" }
        } finally {
            connection.disconnect()
        }
        seed("users/" + user.uid, mapOf(
            "displayName" to "Navigation test",
            "role" to role.name,
            "accountStatus" to "ACTIVE",
            "ownerStatus" to if (role == AppRole.OWNER) "APPROVED" else "NONE",
        ))
        auth.signOut()
        auth.signInWithEmailAndPassword(email, TEST_PASSWORD).await()
        return user.uid
    }

    private fun seed(path: String, fields: Map<String, Any?>) {
        firestore.put(path, fields)
        documents += path
    }

    private companion object {
        const val PROJECT = "demo-admin-repair"
        const val TEST_PASSWORD = "navigation-test-only"
        const val CUSTOMER = "Navigation test customer"
        const val VENUE = "Navigation test venue"
    }
}
