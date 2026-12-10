package com.example.booking_app.feature.admin

import android.content.Context
import android.content.Intent
import android.graphics.Point
import android.net.Uri
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.TextView
import androidx.core.view.children
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraph
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.GeneralLocation
import androidx.test.espresso.action.GeneralSwipeAction
import androidx.test.espresso.action.Press
import androidx.test.espresso.action.Swipe
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.espresso.util.TreeIterables
import com.example.booking_app.MainActivity
import com.example.booking_app.R
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.core.assistant.DefaultAssistantNavigator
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
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.endsWith
import org.hamcrest.Matchers.not
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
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

    @Test fun ownerAssistantDragAndBackPreserveCalendarAndSharedInbox(): Unit = runBlocking {
        val owner = signIn(AppRole.OWNER)
        seedVenue("dubai-$owner", owner, "Cơ sở DuBai A")
        launch().use { scenario ->
            tap(R.id.tab_owner_schedule)
            tap(R.id.weekMode)
            onView(chooseDate).perform(click())
            onView(dateField).inRoot(isDialog()).perform(replaceText("10/01/2030"), closeSoftKeyboard())
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())
            awaitDisplayed(allOf(withId(R.id.weekMode), isChecked()))
            val source = requireNotNull(entry(scenario))
            val period = period(scenario)
            val dock = dragAssistant(scenario)

            openAssistant(R.string.assistant_owner_tagline)
            onView(withId(R.id.close)).inRoot(isDialog()).perform(click())
            assertSame(source, entry(scenario))
            assertEquals(dock, assistantPosition(scenario))

            openAssistant(R.string.assistant_owner_tagline)
            assistantShortcut(R.string.assistant_owner_messages)
            awaitDisplayed(withId(R.id.ownerFilters))
            assertDestination(scenario, R.id.ownerChatListFragment, R.id.nav_owner)
            val inbox = entry(scenario)
            openAssistant(R.string.assistant_owner_tagline)
            assistantShortcut(R.string.assistant_owner_bookings)
            awaitDisplayed(withId(R.id.filterPast))
            assertDestination(scenario, R.id.ownerBookingsFragment, R.id.nav_owner)
            pressBack()
            assertSame(inbox, entry(scenario))
            pressBack()
            assertSame(source, entry(scenario))
            awaitDisplayed(allOf(withId(R.id.weekMode), isChecked()))
            onView(withId(R.id.tab_owner_schedule)).check(matches(isSelected()))
            assertEquals(period, period(scenario))
            assertEquals(dock, assistantPosition(scenario))

            tap(R.id.tab_owner_bookings)
            tap(R.id.filterPast)
            val bookings = entry(scenario)
            for ((label, screen, visible) in listOf(
                Triple(R.string.owner_calendar_title, R.id.ownerCalendarFragment, R.id.weekMode),
                Triple(R.string.assistant_owner_venues, R.id.ownerVenueListFragment, R.id.venueApplications),
            )) {
                openAssistant(R.string.assistant_owner_tagline)
                assistantShortcut(label)
                awaitDisplayed(withId(visible))
                assertDestination(scenario, screen, R.id.nav_owner)
                pressBack()
                assertSame(bookings, entry(scenario))
                awaitDisplayed(allOf(withId(R.id.filterPast), isChecked()))
            }
            openAssistant(R.string.assistant_owner_tagline)
            assertScrollableAssistantRow()
            assistantShortcut(R.string.owner_statistics_title)
            awaitDisplayed(withText(R.string.owner_statistics_title))
            assertDestination(scenario, R.id.ownerStatisticsFragment, R.id.nav_owner)
            pressBack()
            assertSame(bookings, entry(scenario))
            awaitDisplayed(allOf(withId(R.id.filterPast), isChecked()))
        }
    }

    @Test fun ownerAssistantRejectsForeignVenueChoosesOwnedVenueAndSwitchesToPlayer(): Unit = runBlocking {
        val owner = signIn(AppRole.OWNER)
        val venue = "dubai-$owner"
        seedVenue(venue, owner, "Cơ sở DuBai A")
        seedVenue("second-$owner", owner, "Cơ sở DuBai thứ hai")
        seedVenue("foreign-$owner", "different-owner", "Cơ sở DuBai B")
        val now = Instant.now()
        val today = now.atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate()
        val date = today.format(DateTimeFormatter.BASIC_ISO_DATE)
        val booking = mapOf(
            "venueId" to venue, "status" to "CONFIRMED", "date" to date,
            "startAt" to now.minusSeconds(60), "endAt" to now.plusSeconds(3600),
            "paymentStatus" to "PAID", "paymentMethod" to "AT_VENUE", "total" to 200_000,
            "qrToken" to "FIXTURE_QR_PRIVATE", "customerDisplayName" to "FIXTURE_CUSTOMER_PRIVATE",
        )
        seed("bookings/dubai-$owner", booking)
        seed("bookings/foreign-$owner", booking + ("venueId" to "foreign-$owner"))
        val slot = mapOf(
            "venueId" to venue, "courtId" to "dubai-court", "date" to date,
            "startTime" to "0900", "endTime" to "1000", "status" to "BOOKED",
        )
        seed("slots/owned-booked-$owner", slot)
        seed("slots/owned-blocked-$owner", slot + mapOf("status" to "BLOCKED", "startTime" to "1000", "endTime" to "1100"))
        seed("slots/foreign-$owner", slot + ("venueId" to "foreign-$owner"))
        launch().use { scenario ->
            openAssistant(R.string.assistant_owner_tagline)
            askAssistant("Hôm nay cơ sở DuBai B có bao nhiêu đơn chờ check-in?")
            awaitDisplayed(withText(R.string.assistant_venue_unavailable), dialog = true)
            assistantShortcut(R.string.assistant_owner_check_in_quick)
            awaitDisplayed(withId(R.id.chooseVenue), dialog = true)
            awaitDisplayed(allOf(withId(R.id.text), withText(R.string.assistant_owner_check_in_quick)), dialog = true)
            onView(withId(R.id.chooseVenue)).inRoot(isDialog()).perform(click())
            onView(withText("Cơ sở DuBai B")).inRoot(isDialog()).check(doesNotExist())
            onView(withText("Cơ sở DuBai A")).inRoot(isDialog()).perform(click())
            awaitDisplayed(withText(containsString("1 đơn chờ check-in")), dialog = true)
            onView(withText(containsString("FIXTURE_QR_PRIVATE"))).inRoot(isDialog()).check(doesNotExist())
            onView(withText(containsString("FIXTURE_CUSTOMER_PRIVATE"))).inRoot(isDialog()).check(doesNotExist())
            assistantShortcut(R.string.assistant_owner_calendar_quick)
            awaitDisplayed(withId(R.id.chooseVenue), dialog = true)
            awaitDisplayed(allOf(withId(R.id.text), withText(R.string.assistant_owner_calendar_quick)), dialog = true)
            onView(withId(R.id.chooseVenue)).inRoot(isDialog()).perform(click())
            onView(withText("Cơ sở DuBai A")).inRoot(isDialog()).perform(click())
            awaitDisplayed(withText(containsString("1 khung giờ đã đặt\n1 khung giờ đã khóa")), dialog = true)
            assistantShortcut(R.string.assistant_owner_check_in_help)
            awaitDisplayed(withText(R.string.assistant_owner_check_in_guide), dialog = true)
            askAssistant("Thống kê cơ sở DuBai A hôm nay")
            awaitDisplayed(withText(containsString("Đã thanh toán 200.000 đ")), dialog = true)
            awaitDisplayed(withText(containsString("Dữ liệu khung giờ chưa đủ")), dialog = true)
            pressBack()
            tap(R.id.accountAvatar)
            onView(withId(R.id.modePlayerButton)).perform(scrollTo(), click())
            awaitDisplayed(withId(R.id.tab_home))
            assertDestination(scenario, R.id.homeFragment, R.id.nav_player)
            openAssistant(R.string.assistant_tagline)
            onView(withId(R.id.guideBooking)).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(shortcut(R.string.assistant_owner_bookings)).inRoot(isDialog()).check(doesNotExist())
            onView(withText(containsString("1 đơn chờ check-in"))).inRoot(isDialog()).check(doesNotExist())
            pressBack()
        }
    }

    @Test fun adminAssistantDragQueueCountsAndBackPreserveSelectedFilter(): Unit = runBlocking {
        val admin = signIn(AppRole.ADMIN)
        seed("ownerApplications/dubai-$admin", mapOf("status" to "PENDING", "submittedAt" to Instant.now(), "documentPaths" to listOf("FIXTURE_DOCUMENT_PRIVATE")))
        seed("ownerApplications/approved-$admin", mapOf("status" to "APPROVED", "submittedAt" to Instant.now()))
        seed("reports/dubai-$admin", mapOf("status" to "OPEN", "createdAt" to Instant.now(), "description" to "FIXTURE_REPORT_PRIVATE"))
        seed("reports/second-$admin", mapOf("status" to "OPEN", "createdAt" to Instant.now()))
        seed("reports/closed-$admin", mapOf("status" to "RESOLVED", "createdAt" to Instant.now()))
        launch().use { scenario ->
            tap(R.id.tab_admin_applications)
            tap(R.id.chipApproved)
            val source = entry(scenario)
            val dock = dragAssistant(scenario)
            openAssistant(R.string.assistant_admin_tagline)
            assertScrollableAssistantRow()
            assistantShortcut(R.string.assistant_admin_applications_quick)
            awaitDisplayed(allOf(withId(R.id.text), withText(R.string.assistant_admin_applications_quick)), dialog = true)
            awaitDisplayed(withText(containsString("1 hồ sơ chủ sân chờ duyệt")), dialog = true)
            assistantShortcut(R.string.assistant_admin_reports_quick)
            awaitDisplayed(allOf(withId(R.id.text), withText(R.string.assistant_admin_reports_quick)), dialog = true)
            awaitDisplayed(withText(containsString("2 báo cáo đang mở")), dialog = true)
            onView(withText(containsString("FIXTURE_REPORT_PRIVATE"))).inRoot(isDialog()).check(doesNotExist())
            assistantShortcut(R.string.assistant_admin_queues_help)
            awaitDisplayed(withText(R.string.assistant_admin_applications_guide), dialog = true)
            pressBack()

            openAssistant(R.string.assistant_admin_tagline)
            assistantShortcut(R.string.assistant_admin_applications)
            awaitDisplayed(allOf(withId(R.id.chipPending), isChecked()))
            assertDestination(scenario, R.id.adminApplicationQueueFragment, R.id.nav_admin)
            pressBack()
            assertSame(source, entry(scenario))
            awaitDisplayed(allOf(withId(R.id.chipApproved), isChecked()))

            openAssistant(R.string.assistant_admin_tagline)
            assistantShortcut(R.string.assistant_admin_reports)
            awaitDisplayed(allOf(withId(R.id.buttonTabOpen), isChecked()))
            assertDestination(scenario, R.id.adminReportQueueFragment, R.id.nav_admin)
            tap(R.id.buttonTabClosed)
            val reports = entry(scenario)
            openAssistant(R.string.assistant_admin_tagline)
            assistantShortcut(R.string.assistant_admin_reports)
            awaitDisplayed(allOf(withId(R.id.buttonTabOpen), isChecked()))
            pressBack()
            assertSame(reports, entry(scenario))
            awaitDisplayed(allOf(withId(R.id.buttonTabClosed), isChecked()))
            pressBack()
            assertSame(source, entry(scenario))
            awaitDisplayed(allOf(withId(R.id.chipApproved), isChecked()))
            onView(withId(R.id.tab_admin_applications)).check(matches(isSelected()))
            assertEquals(dock, assistantPosition(scenario))

            for ((label, screen, visible) in listOf(
                Triple(R.string.assistant_admin_users, R.id.adminUserManagementFragment, R.id.inputUserSearch),
                Triple(R.string.admin_venue_management_title, R.id.adminVenueManagementFragment, R.id.layoutVenueSearch),
                Triple(R.string.admin_tools_dashboard_title, R.id.adminToolsDashboardFragment, R.id.cardNavVenues),
            )) {
                openAssistant(R.string.assistant_admin_tagline)
                assistantShortcut(label)
                awaitDisplayed(withId(visible))
                assertDestination(scenario, screen, R.id.nav_admin)
                pressBack()
                assertSame(source, entry(scenario))
                awaitDisplayed(allOf(withId(R.id.chipApproved), isChecked()))
            }
        }
    }

    @Test fun assistantNavigationFailureStaysInChat(): Unit = runBlocking {
        signIn(AppRole.ADMIN)
        launch().use { scenario ->
            awaitDisplayed(withId(R.id.tab_admin_applications))
            val source = entry(scenario)
            scenario.onActivity { activity ->
                val admin = controller(activity).graph.findNode(R.id.nav_admin) as NavGraph
                admin.remove(requireNotNull(admin.findNode(R.id.adminToolsDashboardFragment)))
            }
            openAssistant(R.string.assistant_admin_tagline)
            assistantShortcut(R.string.admin_tools_dashboard_title)
            awaitDisplayed(allOf(withId(R.id.error), withText(R.string.assistant_navigation_error)), dialog = true)
            assertSame(source, entry(scenario))
            pressBack()
            assertSame(source, entry(scenario))
        }
    }

    @Test fun guestAssistantGuideAndBackKeepSearchText() {
        launch().use { scenario ->
            tap(R.id.tab_search)
            onView(withId(R.id.keyword)).perform(replaceText("Smash"), closeSoftKeyboard())
            openAssistant(R.string.assistant_tagline)
            onView(withId(R.id.guestRow)).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withId(R.id.composer)).inRoot(isDialog()).check(matches(not(isDisplayed())))
            onView(withId(R.id.guideBooking)).inRoot(isDialog()).perform(click())
            awaitDisplayed(allOf(withId(R.id.role), withText(R.string.assistant_bot)), dialog = true)
            pressBack()
            assertDestination(scenario, R.id.courtSearchFragment, R.id.nav_player)
            onView(withId(R.id.keyword)).check(matches(withText("Smash")))
        }
    }

    @Test fun playerAssistantDoesNotOpenAdminAndKeepsPlayerShortcuts(): Unit = runBlocking {
        signIn(AppRole.PLAYER)
        launch().use { scenario ->
            openAssistant(R.string.assistant_tagline)
            onView(withId(R.id.composer)).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withId(R.id.guideBooking)).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(shortcut(R.string.admin_tools_dashboard_title)).inRoot(isDialog()).check(doesNotExist())
            pressBack()
            scenario.onActivity { activity ->
                val nav = controller(activity)
                assertTrue(runCatching {
                    DefaultAssistantNavigator().open(nav, AssistantAction(AssistantActionKind.OPEN_ADMIN_REPORTS))
                }.isFailure)
            }
            assertDestination(scenario, R.id.homeFragment, R.id.nav_player)
        }
    }

    private fun seedVenue(id: String, owner: String, name: String) {
        seed("venues/$id", mapOf(
            "ownerId" to owner, "name" to name, "status" to "ACTIVE", "openTime" to "0600", "closeTime" to "2200",
        ))
    }

    private fun openAssistant(tagline: Int) {
        tap(R.id.assistantOpen)
        awaitDisplayed(withText(tagline), dialog = true)
    }

    private fun shortcut(label: Int) = allOf(withText(label), isDescendantOfA(withId(R.id.topics)))

    private fun assistantShortcut(label: Int) {
        val chip = onView(shortcut(label)).inRoot(isDialog())
        val strip = onView(withId(R.id.assistantShortcutsScroll)).inRoot(isDialog())
        repeat(8) {
            var visible = false
            chip.check { view, error ->
                if (error != null) throw error
                visible = isDisplayingAtLeast(90).matches(view)
            }
            if (visible) {
                chip.perform(click())
                return
            }
            strip.perform(GeneralSwipeAction(
                Swipe.FAST,
                GeneralLocation.translate(GeneralLocation.CENTER, 0.25f, 0f),
                GeneralLocation.translate(GeneralLocation.CENTER, -0.15f, 0f),
                Press.FINGER,
            ))
        }
        throw AssertionError("Shortcut did not become visible after swiping: $label")
    }

    private fun assertScrollableAssistantRow() {
        onView(withId(R.id.assistantShortcutsScroll)).inRoot(isDialog())
            .check { view, error ->
                if (error != null) throw error
                val row = (view as HorizontalScrollView).getChildAt(0) as ViewGroup
                assertEquals(1, row.children.map { it.top }.distinct().count())
                assertTrue(view.canScrollHorizontally(1))
            }
    }

    private fun askAssistant(text: String) {
        onView(withId(R.id.input)).inRoot(isDialog()).perform(replaceText(text), closeSoftKeyboard())
        onView(withId(R.id.send)).inRoot(isDialog()).perform(click())
    }

    private fun dragAssistant(scenario: ActivityScenario<MainActivity>): Point {
        awaitDisplayed(withId(R.id.assistantOpen))
        val before = assistantPosition(scenario)
        onView(withId(R.id.assistantOpen)).perform(GeneralSwipeAction(
            Swipe.SLOW,
            GeneralLocation.CENTER,
            { view -> GeneralLocation.CENTER.calculateCoordinates(view).apply { this[0] -= 150f; this[1] -= 180f } },
            Press.FINGER,
        ))
        onView(withId(R.id.assistantRoot)).check(doesNotExist())
        val after = assistantPosition(scenario)
        assertTrue(after.x < before.x && after.y < before.y)
        return after
    }

    private fun assistantPosition(scenario: ActivityScenario<MainActivity>): Point {
        val location = IntArray(2)
        scenario.onActivity {
            val dock = it.findViewById<View>(R.id.assistantOpen)
            val area = it.findViewById<View>(R.id.assistantArea)
            dock.getLocationOnScreen(location)
            val bounds = IntArray(2)
            area.getLocationOnScreen(bounds)
            assertTrue(location[0] >= bounds[0] && location[0] + dock.width <= bounds[0] + area.width)
            assertTrue(location[1] >= bounds[1] && location[1] + dock.height <= bounds[1] + area.height)
        }
        return Point(location[0], location[1])
    }

    private fun entry(scenario: ActivityScenario<MainActivity>): NavBackStackEntry? {
        var entry: NavBackStackEntry? = null
        scenario.onActivity { entry = controller(it).currentBackStackEntry }
        return entry
    }

    private fun period(scenario: ActivityScenario<MainActivity>): String {
        var value = ""
        scenario.onActivity { value = it.findViewById<TextView>(R.id.periodLabel).text.toString() }
        return value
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

    private fun awaitDisplayed(matcher: Matcher<View>, dialog: Boolean = false) {
        val root = onView(isRoot()).inRoot(if (dialog) isDialog() else not(isDialog()))
        root.perform(object : ViewAction {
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
