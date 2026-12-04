package com.example.booking_app.feature.notification

import android.app.ActivityOptions
import android.app.NotificationManager
import android.os.Bundle
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.View
import androidx.core.app.NotificationManagerCompat
import androidx.navigation.fragment.NavHostFragment
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.espresso.util.TreeIterables
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.booking_app.MainActivity
import com.example.booking_app.R
import com.example.booking_app.core.session.FcmTokenSource
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.session.SessionPrefs
import com.example.booking_app.feature.notification.data.FirestoreTokenRegistrationStore
import com.example.booking_app.feature.notification.data.NotificationPushHandler
import com.example.booking_app.feature.notification.data.NotificationTokenEngine
import com.example.booking_app.feature.notification.data.TokenMetadata
import com.example.booking_app.feature.notification.data.TokenMetadataStore
import com.example.booking_app.feature.notification.data.TokenRegistrationStore
import com.example.booking_app.feature.notification.data.tokenHash
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.not
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import javax.inject.Inject

/** Runs only on the two isolated Android devices connected to a shared demo Firebase Emulator. */
@HiltAndroidTest
class OwnerNotificationDeviceTest {
    @get:Rule val hilt = HiltAndroidRule(this)
    @Inject lateinit var auth: FirebaseAuth
    @Inject lateinit var firestore: FirebaseFirestore
    @Inject lateinit var session: SessionManager
    @Inject lateinit var prefs: SessionPrefs
    @Inject lateinit var tokenStore: FirestoreTokenRegistrationStore
    @Inject lateinit var pushHandler: NotificationPushHandler

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private fun arg(key: String): String = checkNotNull(InstrumentationRegistry.getArguments().getString(key))

    @Before fun requireDemo() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("notificationOwnerEmulator") == "true")
        check(instrumentation.targetContext.packageName.endsWith(".adminlocal"))
        hilt.inject()
        check(auth.app.options.projectId == "demo-admin-repair")
    }

    @After fun signOut() {
        if (::auth.isInitialized) auth.signOut()
    }

    private suspend fun login(role: String): String {
        auth.signOut()
        prefs.setWelcomeSeen()
        val user = auth.signInWithEmailAndPassword(arg("${role}Email"), arg("demoPassword")).await().user!!
        assertEquals(role.uppercase(), user.getIdToken(true).await().claims["appRole"])
        withTimeout(10_000) { session.sessionState.first { session.currentUid() == user.uid } }
        return user.uid
    }

    @Test fun playerCreatesOnlyOneEventPerCheckoutOrDirectMessage(): Unit = runBlocking {
        login("player")
        val token = auth.currentUser!!.getIdToken(false).await().token!!
        val message = JSONObject().put("chatId", arg("demoChat")).put("messageId", arg("demoMessage"))
            .put("text", "Tin nhắn kiểm thử OWNER")
        assertEquals(201, post("chat-send", token, message))
        assertEquals(200, post("chat-send", token, message))
        if (InstrumentationRegistry.getArguments().getString("demoBooking") != null) {
            val checkout = JSONObject().put("requestId", arg("demoBooking")).put("venueId", arg("demoVenue"))
                .put("expectedTotal", 60_000).put("slotIds", JSONArray(listOf(arg("demoSlot"))))
            repeat(2) { assertEquals(200, post("booking-payment-confirm", token, checkout)) }
        }
    }

    @Test fun ownerRegistersAfterATransientFailureAndPreservesTheOtherDevice(): Unit = runBlocking {
        val uid = login("owner")
        val ownToken = arg("demoOwnerToken")
        val otherToken = arg("demoOtherToken")
        ActivityScenario.launch(MainActivity::class.java).use {
            awaitDisplayed(withId(R.id.tab_owner_today))
            assertEquals(uid, session.currentUid())
            android.util.Log.i("OwnerNotificationTest", "owner session restored at ${Instant.now()}")
            val profile = firestore.collection("users").document(uid)
            assertEquals(listOf(otherToken), profile.get(Source.SERVER).await().get("fcmTokens"))
            var local = TokenMetadata()
            var attempts = 0
            val engine = NotificationTokenEngine(object : FcmTokenSource {
                override suspend fun token(): String {
                    android.util.Log.i("OwnerNotificationTest", "fake SDK token available at ${Instant.now()}")
                    return ownToken
                }
                override suspend fun deleteToken() = Unit
            }, object : TokenRegistrationStore by tokenStore {
                override suspend fun register(uid: String, token: String, previousHash: String?, stillCurrent: () -> Boolean) {
                    if (++attempts == 1) throw IOException("Simulated transient profile write failure")
                    tokenStore.register(uid, token, previousHash, stillCurrent)
                }
            }, object : TokenMetadataStore {
                override fun read() = local
                override fun write(value: TokenMetadata) { local = value }
            }, session::currentUid, NotificationManagerCompat.from(instrumentation.targetContext)::areNotificationsEnabled)

            engine.sync()

            assertEquals(2, attempts)
            assertEquals(uid, local.uid)
            val tokens = profile.get(Source.SERVER).await().get("fcmTokens") as List<*>
            assertEquals(2, tokens.size)
            assertEquals(setOf(otherToken, ownToken), tokens.toSet())
            android.util.Log.i("OwnerNotificationTest", "profile acknowledged after retry at ${Instant.now()}; other device preserved")
        }
    }

    @Test fun ownerCanOpenInboxFromEachTabAndKeepOwnerMode(): Unit = runBlocking {
        val uid = login("owner")
        val inbox = firestore.collection("users").document(uid).collection("notifications")
        val booking = inbox.document(arg("bookingInbox"))
        val review = inbox.document(arg("reviewInbox"))
        val bookingDetail = booking.get(Source.SERVER).await().getString("body")!!
        val reviewDetail = review.get(Source.SERVER).await().getString("body")!!
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            awaitDisplayed(withId(R.id.tab_owner_today))
            val tabs = mapOf(
                R.id.tab_owner_today to R.id.ownerHomePlaceholderFragment,
                R.id.tab_owner_bookings to R.id.ownerBookingsFragment,
                R.id.tab_owner_schedule to R.id.ownerCalendarFragment,
                R.id.tab_owner_messages to R.id.ownerChatListFragment,
                R.id.tab_owner_venues to R.id.ownerVenueListFragment,
            )
            for ((tab, screen) in tabs) {
                onView(withId(tab)).perform(click())
                openInbox()
                pressBack()
                assertOwnerDestination(scenario, screen)
            }
            openInbox()
            onView(withText("Có đơn đặt sân mới")).perform(click())
            onView(withText(bookingDetail)).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())
            assertEquals(true, booking.get(Source.SERVER).await().getBoolean("isRead"))
            onView(withId(R.id.list)).perform(scrollToLastNotification())
            onView(allOf(withId(R.id.row), hasDescendant(withText("Đánh giá kiểm thử OWNER")))).perform(click())
            onView(withText(reviewDetail)).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())
            onView(withId(R.id.markAll)).perform(click())
            awaitDisplayed(allOf(withId(R.id.unread), withText("0 chưa đọc")))
            assertTrue(inbox.get(Source.SERVER).await().documents.all { it.getBoolean("isRead") == true })
            onView(withContentDescription(R.string.notification_settings_title)).perform(click())
            val mandatory = withContentDescription(R.string.notification_booking_new)
            awaitDisplayed(withId(R.id.groups))
            onView(mandatory).perform(scrollTo()).check(matches(allOf(isChecked(), not(isEnabled()))))
            pressBack()
            assertOwnerDestination(scenario, R.id.notificationFragment)
            pressBack()
            assertOwnerDestination(scenario, R.id.ownerVenueListFragment)
        }
    }

    @Test fun ownerPushTapOpensTheChatAndKeepsOwnerBackStack(): Unit = runBlocking {
        val uid = login("owner")
        val notificationId = arg("chatInbox")
        ActivityScenario.launch(MainActivity::class.java).use {
            awaitDisplayed(withId(R.id.tab_owner_today))
            android.util.Log.i("OwnerNotificationTest", "owner ready for fake push at ${Instant.now()}")
            val data = mapOf("recipientUid" to uid, "notificationId" to notificationId)
            assertFalse(pushHandler.handle(data + ("recipientUid" to arg("oldUid"))))
            assertTrue(pushHandler.handle(data))
            val manager = instrumentation.targetContext.getSystemService(NotificationManager::class.java)
            val tag = "notification:$uid:$notificationId"
            try {
                val deadline = SystemClock.uptimeMillis() + 3_000
                while (manager.activeNotifications.none { it.tag == tag } && SystemClock.uptimeMillis() < deadline) {
                    SystemClock.sleep(50)
                }
                val posted = manager.activeNotifications.single { it.tag == tag }.notification
                val inboxHash = tokenHash(notificationId).take(12)
                trace("fake notification posted inbox=$inboxHash")
                val shadeTap = InstrumentationRegistry.getArguments().getString("notificationOwnerShadeTap") == "true"
                if (shadeTap) {
                    val command = instrumentation.uiAutomation.executeShellCommand("cmd statusbar expand-notifications")
                    ParcelFileDescriptor.AutoCloseInputStream(command).use { it.readBytes() }
                    trace("demo in SystemUI inbox=$inboxHash")
                } else {
                    val options = ActivityOptions.makeBasic()
                    if (Build.VERSION.SDK_INT >= 34) {
                        options.pendingIntentBackgroundActivityStartMode = ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    }
                    val automation = instrumentation.uiAutomation
                    automation.adoptShellPermissionIdentity("android.permission.START_ACTIVITIES_FROM_BACKGROUND")
                    try {
                        posted.contentIntent.send(instrumentation.targetContext, 0, null, null, null, null, options.toBundle())
                    } finally {
                        automation.dropShellPermissionIdentity()
                    }
                }
                try {
                    awaitDisplayed(withId(R.id.messageInput), if (shadeTap) 55_000 else 12_000)
                } catch (failure: AssertionError) {
                    instrumentation.runOnMainSync {
                        val activity = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                            .filterIsInstance<MainActivity>().singleOrNull()
                        val host = activity?.supportFragmentManager?.findFragmentById(R.id.nav_host_fragment) as? NavHostFragment
                        val destination = host?.navController?.currentDestination?.id
                        val name = destination?.let(instrumentation.targetContext.resources::getResourceEntryName)
                        trace("chat view absent after tap inbox=$inboxHash destination=$name")
                    }
                    throw failure
                }
                assertOwnerDestination(R.id.chatFragment, arg("demoChat"))
                val item = firestore.collection("users").document(uid).collection("notifications").document(notificationId)
                assertEquals(true, item.get(Source.SERVER).await().getBoolean("isRead"))
                trace("owner route and read confirmed inbox=$inboxHash")
                pressBack()
                assertOwnerDestination(R.id.notificationFragment)
                pressBack()
                assertOwnerDestination(R.id.ownerHomePlaceholderFragment)
            } finally {
                manager.cancel(tag, 0)
            }
        }
    }

    private fun openInbox() {
        val bell = withContentDescription(R.string.notification_title)
        awaitDisplayed(bell)
        onView(bell).perform(click())
        awaitDisplayed(withContentDescription(R.string.notification_settings_title))
    }

    private fun trace(phase: String) {
        val message = "$phase at ${Instant.now()}"
        android.util.Log.i("OwnerNotificationTest", message)
        instrumentation.sendStatus(0, Bundle().apply { putString("ownerNotificationTrace", message) })
    }

    private fun scrollToLastNotification() = object : ViewAction {
        override fun getDescription() = "scroll to the last seeded notification"
        override fun getConstraints(): Matcher<View> = isAssignableFrom(RecyclerView::class.java)
        override fun perform(controller: UiController, view: View) {
            val list = view as RecyclerView
            list.scrollToPosition(requireNotNull(list.adapter).itemCount - 1)
            controller.loopMainThreadUntilIdle()
        }
    }

    private fun assertOwnerDestination(scenario: ActivityScenario<MainActivity>, destination: Int) {
        scenario.onActivity { assertOwnerDestination(it, destination) }
    }

    private fun assertOwnerDestination(destination: Int, chatId: String? = null) {
        instrumentation.runOnMainSync {
            val activity = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                .filterIsInstance<MainActivity>().single()
            assertOwnerDestination(activity, destination, chatId)
        }
    }

    private fun assertOwnerDestination(activity: MainActivity, destination: Int, chatId: String? = null) {
        val host = activity.supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val nav = host.navController
        assertEquals(destination, nav.currentDestination?.id)
        assertEquals(R.id.nav_owner, nav.getBackStackEntry(R.id.nav_owner).destination.id)
        if (chatId != null) assertEquals(chatId, nav.currentBackStackEntry?.arguments?.getString("chatId"))
    }

    private fun post(path: String, token: String, body: JSONObject): Int {
        val connection = URL("http://127.0.0.1:18765/functions/v1/$path").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 8_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("x-cron-secret", arg("notificationProducerSecret"))
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            return connection.responseCode
        } finally {
            connection.disconnect()
        }
    }

    private fun awaitDisplayed(matcher: Matcher<View>, timeoutMs: Long = 12_000) {
        onView(isRoot()).perform(object : ViewAction {
            override fun getDescription() = "wait for OWNER notification UI: $matcher"
            override fun getConstraints(): Matcher<View> = isRoot()
            override fun perform(controller: UiController, root: View) {
                val deadline = android.os.SystemClock.uptimeMillis() + timeoutMs
                while (android.os.SystemClock.uptimeMillis() < deadline) {
                    if (TreeIterables.breadthFirstViewTraversal(root).any { matcher.matches(it) && isDisplayed().matches(it) }) return
                    controller.loopMainThreadForAtLeast(50)
                }
                throw AssertionError("OWNER notification UI did not reach $matcher")
            }
        })
    }
}
