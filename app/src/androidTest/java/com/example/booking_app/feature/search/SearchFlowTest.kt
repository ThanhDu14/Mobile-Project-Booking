package com.example.booking_app.feature.search

import android.content.Intent
import android.os.SystemClock
import androidx.navigation.fragment.NavHostFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.BuildConfig
import com.example.booking_app.R
import com.example.booking_app.feature.booking.BookingTestActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Only run with the isolated manifest, Hilt test application and fresh search-demo data. */
@HiltAndroidTest
class SearchFlowTest {
    @get:Rule val hilt = HiltAndroidRule(this)
    @javax.inject.Inject lateinit var session: com.example.booking_app.core.session.SessionManager

    @Test fun guestReturnsToFilteredResults() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("searchDemo") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(BuildConfig.DEBUG && BuildConfig.SEARCH_INDEXED && BuildConfig.USE_EMULATOR != "true")
        check(context.packageName == "com.example.booking_app.adminlocal" && FirebaseApp.getApps(context).isEmpty())
        val app = FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
            .setProjectId("demo-smashnow").setApplicationId("1:123456:android:abcd1234")
            .setApiKey("demo-only-key").build())
        val home = InstrumentationRegistry.getArguments().getString("home") == "true"
        val auth = FirebaseAuth.getInstance(app)
        auth.useEmulator("127.0.0.1", 18745)
        // The isolated debug package can retain a previous demo login across APK upgrades.
        auth.signOut()
        check(auth.currentUser == null)
        FirebaseFirestore.getInstance(app).useEmulator("127.0.0.1", 18744)
        hilt.inject()
        val intent = Intent(context, BookingTestActivity::class.java).putExtra("assistantGraph", true)
        ActivityScenario.launch<BookingTestActivity>(intent).use { scenario ->
            scenario.onActivity { host ->
                val nav = NavHostFragment()
                host.supportFragmentManager.beginTransaction().replace(R.id.nav_host_fragment, nav)
                    .setPrimaryNavigationFragment(nav).commitNow()
                val controller = nav.navController
                controller.graph = controller.navInflater.inflate(R.navigation.nav_player).apply {
                    setStartDestination(if (home) R.id.homeFragment else R.id.courtSearchFragment)
                }
            }
            fun awaitView(condition: (BookingTestActivity) -> Boolean) {
                val end = SystemClock.elapsedRealtime() + 15000
                do {
                    var ready = false
                    scenario.onActivity { ready = condition(it) }
                    if (ready) return
                    SystemClock.sleep(100)
                } while (SystemClock.elapsedRealtime() < end)
                error("Timed out at $condition")
            }
            if (home) {
                fun cards(host: BookingTestActivity) = host.findViewById<RecyclerView>(R.id.venueList)
                    ?.adapter as? com.example.booking_app.feature.search.ui.VenueCardAdapter
                awaitView { cards(it)?.itemCount == 10 }
                onView(withId(R.id.sortButton)).perform(click())
                onView(withText(R.string.search_sort_price)).perform(click())
                awaitView { host ->
                    val venues = cards(host)?.currentList.orEmpty()
                    venues.size == 10 && venues.zipWithNext().all { (a, b) ->
                        (a.minPricePerHour ?: Long.MAX_VALUE) <= (b.minPricePerHour ?: Long.MAX_VALUE)
                    }
                }
                var name = ""
                scenario.onActivity { host ->
                    name = checkNotNull(cards(host)).currentList.first().name
                    val list = host.findViewById<RecyclerView>(R.id.venueList)
                    (list.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(0, 0)
                }
                awaitView { host ->
                    val list = host.findViewById<RecyclerView>(R.id.venueList)
                    list.findViewHolderForAdapterPosition(0)?.itemView
                        ?.findViewById<android.widget.TextView>(R.id.name)?.text == name && !list.isAnimating
                }
                onView(withText(name)).perform(click())
                awaitView { it.findViewById<android.view.View>(R.id.bookButton)?.isShown == true }
                onView(withId(R.id.bookButton)).perform(click())
                onView(withText(R.string.court_detail_later)).perform(click())
                try {
                    val login = auth.signInWithEmailAndPassword("player020@example.test", "demo-local-020")
                    com.google.android.gms.tasks.Tasks.await(login, 15, java.util.concurrent.TimeUnit.SECONDS)
                    awaitView { session.currentUid() == "demo020-player" }
                    awaitView { it.findViewById<android.view.View>(R.id.bookButton)?.isShown == true }
                    onView(withId(R.id.bookButton)).perform(click())
                    awaitView { (it.findViewById<android.view.ViewGroup>(R.id.layoutCourtHeaders)?.childCount ?: 0) > 0 }
                } finally {
                    auth.signOut()
                }
                return@use
            }
            fun list(host: BookingTestActivity) = host.findViewById<RecyclerView>(R.id.results)
            awaitView { (list(it)?.adapter?.itemCount ?: 0) > 1 }
            onView(withId(R.id.keyword)).perform(replaceText("trung tam"), closeSoftKeyboard())
            awaitView { (list(it).adapter?.itemCount ?: 0) > 8 }
            scenario.onActivity { host ->
                list(host).findViewById<android.view.View>(R.id.district).apply {
                    requestRectangleOnScreen(android.graphics.Rect(0, 0, width, height), true)
                }
            }
            onView(withText(R.string.search_filter_district)).perform(click())
            onView(withText("Quận 10")).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(click())
            awaitView { list(it).adapter?.itemCount == 8 }
            scenario.onActivity { (list(it).layoutManager as LinearLayoutManager).scrollToPositionWithOffset(3, 0) }
            awaitView { (list(it).layoutManager as LinearLayoutManager).findFirstVisibleItemPosition() == 3 }
            var title = ""
            scenario.onActivity { host ->
                title = list(host).findViewHolderForAdapterPosition(3)!!.itemView
                    .findViewById<android.widget.TextView>(R.id.name).text.toString()
            }
            onView(withText(title)).perform(click())
            awaitView { it.findViewById<android.view.View>(R.id.courtDetailRoot) != null }
            pressBack()
            awaitView { (list(it)?.layoutManager as? LinearLayoutManager)?.findFirstVisibleItemPosition() == 3 }
            onView(withText(title)).check(matches(isDisplayed()))
            scenario.onActivity { (list(it).layoutManager as LinearLayoutManager).scrollToPositionWithOffset(0, 0) }
            awaitView { it.findViewById<android.view.View>(R.id.filters) != null }
            onView(withId(R.id.keyword)).check(matches(withText("trung tam")))
            scenario.onActivity { host ->
                val chips = host.findViewById<android.view.ViewGroup>(R.id.filters)
                assertEquals("Quận 10", (chips.getChildAt(0) as android.widget.TextView).text.toString())
            }
        }
    }
}
