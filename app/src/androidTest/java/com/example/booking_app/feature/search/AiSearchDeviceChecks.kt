package com.example.booking_app.feature.search

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import android.view.ViewGroup
import com.google.android.material.chip.Chip
import com.example.booking_app.feature.search.domain.CourtSearchSort
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.R
import com.example.booking_app.core.session.RouteDecision
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.session.SessionRouter
import com.example.booking_app.feature.booking.BookingTestActivity
import com.example.booking_app.feature.search.domain.CourtAiApi
import com.example.booking_app.feature.search.ui.CourtSearchViewModel
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.not
import org.junit.Assert.assertEquals
import java.io.File

/** Captures and connectivity tests are opt-in on the disposable demo AVD only. */
internal class AiSearchDeviceChecks(
    internal val scenario: ActivityScenario<BookingTestActivity>,
    private val api: CourtAiApi,
    internal val calls: () -> Int,
) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    internal val disposable = InstrumentationRegistry.getArguments().getString("aiAvd") == "true"

    internal fun nav(host: BookingTestActivity) =
        host.supportFragmentManager.primaryNavigationFragment as NavHostFragment

    internal fun model(host: BookingTestActivity): CourtSearchViewModel =
        ViewModelProvider(requireNotNull(nav(host).childFragmentManager.primaryNavigationFragment))[CourtSearchViewModel::class.java]

    internal fun waitFor(label: String, condition: (BookingTestActivity) -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 15000
        do {
            var done = false
            scenario.onActivity { done = condition(it) }
            if (done) return
            SystemClock.sleep(80)
        } while (SystemClock.elapsedRealtime() < deadline)
        error("Timeout: $label")
    }

    fun capture(label: String) {
        if (!disposable) return
        instrumentation.waitForIdleSync()
        SystemClock.sleep(350)
        val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            File(instrumentation.targetContext.cacheDir, "ai-$label.png").outputStream().use {
                check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            bitmap.recycle()
        }
    }

    internal fun type(text: String) {
        onView(withId(R.id.aiInput)).perform(replaceText(text), closeSoftKeyboard())
    }

    internal fun checkUsage(count: Int) {
        val usage = runBlocking { api.usage() }
        assertEquals(count, usage.used)
        assertEquals(count, usage.attempts)
    }

    fun guest(session: SessionManager, email: String) {
        onView(withId(R.id.keyword)).perform(replaceText("Minh"), closeSoftKeyboard())
        onView(withId(R.id.allFilters)).perform(click())
        onView(withId(R.id.priceRange)).check(matches(isDisplayed()))
        pressBack()
        onView(withId(R.id.aiToggle)).check(matches(withText(R.string.search_ai_login)))
        capture("K26")
        onView(withId(R.id.aiToggle)).perform(click())
        onView(withId(R.id.emailInput)).perform(replaceText(email), closeSoftKeyboard())
        onView(withId(R.id.passwordInput)).perform(replaceText("demo-local-020"), closeSoftKeyboard())
        onView(withId(R.id.loginButton)).perform(click())
        waitFor("K26 sign in") { session.currentUid() == "demo022-guest" }
        // The debug host has no MainActivity observers. Apply its actual routing decision.
        scenario.onActivity {
            val controller = nav(it).navController
            val decision = SessionRouter.afterSignIn(
                requireNotNull(session.currentAppRole()), controller.previousBackStackEntry?.destination?.id == R.id.courtSearchFragment, null,
            )
            check(decision is RouteDecision.PopAuth)
            check(controller.popBackStack(R.id.nav_auth, true))
        }
        waitFor("K26 return") { it.findViewById<View>(R.id.aiToggle)?.isShown == true && !model(it).state.value.guest }
        onView(withId(R.id.keyword)).check(matches(withText("Minh")))
        onView(withId(R.id.aiToggle)).perform(click())
        onView(withId(R.id.aiInput)).check(matches(isDisplayed()))
        checkUsage(0)
    }

    fun outage(airplane: Boolean) {
        check(disposable)
        val automation = instrumentation.uiAutomation
        fun shell(command: String) = android.os.ParcelFileDescriptor.AutoCloseInputStream(
            automation.executeShellCommand(command),
        ).bufferedReader().use { it.readText().trim() }
        if (airplane) checkUsage(0)
        val text = if (airplane) "tìm sân khi mất mạng" else "tìm sân khi dừng máy chủ"
        try {
            if (airplane) {
                shell("cmd connectivity airplane-mode enable")
                shell("svc wifi disable")
                waitFor("K21 airplane") { host ->
                    host.getSystemService(android.net.ConnectivityManager::class.java).activeNetwork == null
                }
                check(shell("settings get global airplane_mode_on") == "1")
            }
            type(text)
            val started = SystemClock.elapsedRealtime()
            onView(withId(R.id.aiSubmit)).perform(click())
            onView(withId(R.id.priceRange)).inRoot(isDialog()).check(matches(isDisplayed()))
            val elapsed = SystemClock.elapsedRealtime() - started
            check(elapsed <= 10000) { "Manual filters took $elapsed ms" }
            pressBack()
            onView(withId(R.id.aiInput)).check(matches(withText(text)))
            onView(withId(R.id.notice)).check(matches(withText(R.string.search_ai_unavailable)))
            assertEquals(1, calls())
        } finally {
            if (airplane) {
                shell("cmd connectivity airplane-mode disable")
                shell("svc wifi enable")
                waitFor("network restored") { host ->
                    host.getSystemService(android.net.ConnectivityManager::class.java).activeNetwork != null
                }
            }
        }
        if (airplane) checkUsage(0)
    }

    fun filters(grantDemoLocation: () -> Unit) {
        fun send(query: String, used: Int) {
            val before = calls()
            type(query)
            onView(withId(R.id.aiSubmit)).perform(click())
            waitFor("parse #${before + 1}") {
                val state = model(it).state.value
                calls() == before + 1 && !state.aiBusy && state.usage?.used == used
            }
        }

        waitFor("K1 initial quota") { model(it).state.value.usage?.remaining == 10 }
        onView(withId(R.id.aiToggle)).check(matches(withText(org.hamcrest.Matchers.containsString("10/10"))))
        scenario.onActivity { host ->
            checkTouchTarget(host.findViewById(R.id.aiToggle))
            val field = host.findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.aiField)
            if (disposable) check(!model(host).state.value.voiceAvailable) { "V5 needs a speech-free AVD" }
            if (model(host).state.value.voiceAvailable) {
                checkTouchTarget(field.findViewById(com.google.android.material.R.id.text_input_start_icon))
            } else {
                check(!field.isStartIconVisible)
            }
        }

        // K28: the only matching venue costs 120k. Relaxing the price must not call AI again.
        send("Quận 10 tối mai 19h-21h có gửi xe dưới 100k", 1)
        waitFor("K28 price offer") {
            val state = model(it).state.value
            state.complete && state.venues.isEmpty() &&
                state.relaxations.any { r -> r.criteria.priceMax == 120000L && r.count == 1 }
        }
        scenario.onActivity { host ->
            val chips = host.findViewById<ViewGroup>(R.id.relaxChips)
            val offer = (0 until chips.childCount).map { chips.getChildAt(it) as Chip }
                .single { it.text.toString() == host.getString(R.string.search_relax_price, "120", 1) }
            checkTouchTarget(offer)
            check(offer.performClick())
        }
        waitFor("K28 matching venue") {
            val state = model(it).state.value
            state.criteria.priceMax == 120000L && state.venues.singleOrNull()?.id == "demo022-price"
        }
        assertEquals(1, calls())
        checkUsage(1)

        send("q10 duoi 100k co gui xe toi mai", 2)
        send("  Q10  DUOI 100K CO GUI XE TOI MAI  ", 2)
        waitFor("K3–K4 cached search") {
            val c = model(it).state.value.criteria
            c.districtId == "q10" && c.priceMax == 100000L && "parking" in c.amenityIds &&
                c.window?.date == model(it).today().plusDays(1) &&
                c.window?.start?.toHhmm() == "1800" && c.window?.end?.toHhmm() == "2200"
        }
        scenario.onActivity { host ->
            val group = host.findViewById<ViewGroup>(R.id.filters)
            val parking = (0 until group.childCount).map { group.getChildAt(it) as Chip }.single { it.text.toString() == "Gửi xe" }
            checkTouchTarget(parking)
            check(parking.performCloseIconClick())
        }
        waitFor("K5 remove chip") {
            val state = model(it).state.value
            state.complete && state.criteria.amenityIds.isEmpty() && state.criteria.districtId == "q10"
        }
        assertEquals(3, calls())
        checkUsage(2)

        // Use tomorrow so K6 can also run after the afternoon slot has passed.
        send("sân Hòa Bình chiều mai", 3)
        onView(withId(R.id.startValue)).inRoot(isDialog()).check(matches(withText("13:00")))
        onView(withId(R.id.endValue)).inRoot(isDialog()).check(matches(withText("17:00")))
        onView(withText(R.string.search_filter_apply)).inRoot(isDialog()).perform(click())
        waitFor("K6 venue name") {
            val c = model(it).state.value.criteria
            c.keyword == "Hòa Bình" && c.window?.start?.toHhmm() == "1300"
        }
        send("sân gần Quận 10 rẻ nhất", 4)
        waitFor("K7 cheapest") {
            val c = model(it).state.value.criteria
            c.districtId == "q10" && c.sort == CourtSearchSort.PRICE_ASC
        }
        send("sân gần tôi tối mai", 5)
        onView(withText(R.string.search_location_rationale)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withText(R.string.common_cancel)).inRoot(isDialog()).perform(click())
        checkUsage(5)
        assertEquals(6, calls())
        if (!disposable) return

        // K8 replay from cache with a synthetic position, never the device's GPS.
        grantDemoLocation()
        send("sân gần tôi tối mai", 5)
        waitFor("K8 nearest") {
            val state = model(it).state.value
            state.complete && state.criteria.sort == CourtSearchSort.NEAREST
        }
        checkUsage(5)
        send("tối mai sân q10 dưới 100k, sđt mình 0912 345 678", 6)
        waitFor("K27 masked") {
            val state = model(it).state.value
            state.complete && state.criteria.districtId == "q10" && state.criteria.priceMax == 100000L
        }
        checkUsage(6)
        assertEquals(8, calls())
    }

    fun quota() {
        checkUsage(0)
        val submit = onView(withId(R.id.aiSubmit))
        for (text in listOf("", "   ", "x".repeat(201), " " + "x".repeat(200))) {
            type(text)
            submit.check(matches(not(isEnabled())))
        }
        scenario.onActivity { host ->
            val counter = host.findViewById<TextView>(com.google.android.material.R.id.textinput_counter)
            check(counter.text.contains("201") && counter.text.contains("200"))
            val color = android.util.TypedValue()
            check(host.theme.resolveAttribute(androidx.appcompat.R.attr.colorError, color, true))
            assertEquals(color.data, counter.currentTextColor)
        }
        assertEquals(0, calls())
        val first = "tối mai 7h-9h sân Quận 10 dưới 100k có gửi xe"
        type(first)
        scenario.onActivity { host -> repeat(5) { host.findViewById<View>(R.id.aiSubmit).performClick() } }
        waitFor("K24 one response") { model(it).state.value.usage?.used == 1 && !model(it).state.value.aiBusy }
        assertEquals(1, calls())
        checkUsage(1)
        scenario.onActivity {
            val criteria = model(it).state.value.criteria
            check(criteria.districtId == "q10" && criteria.priceMax == 100000L && "parking" in criteria.amenityIds)
            check(criteria.window?.start?.toHhmm() == "1900" && criteria.window?.end?.toHhmm() == "2100")
        }
        capture("K2")
        for (n in 2..10) {
            type("tối mai Quận 10 dưới ${100 + n}k")
            submit.perform(click())
            waitFor("K25 turn $n") { model(it).state.value.usage?.used == n && !model(it).state.value.aiBusy }
        }
        checkUsage(10)
        assertEquals(10, calls())
        submit.check(matches(not(isEnabled())))
        onView(withId(R.id.usage)).check(matches(withText(R.string.search_ai_quota)))
        capture("K25")
        onView(withId(R.id.aiManualFilters)).perform(click())
        onView(withId(R.id.priceRange)).inRoot(isDialog()).check(matches(isDisplayed()))
        pressBack()
        checkUsage(10)
    }

    fun rotate() {
        check(disposable || InstrumentationRegistry.getArguments().getString("aiPhone") == "true")
        val text = "tối mai Quận 10 xoay màn hình"
        type(text)
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        waitFor("K29 landscape") {
            it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
                it.findViewById<View>(R.id.aiInput)?.isShown == true
        }
        onView(withId(R.id.aiInput)).check(matches(withText(text)))
        scenario.onActivity {
            it.findViewById<View>(R.id.aiSubmit).performClick()
            check(model(it).state.value.aiBusy)
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        waitFor("K29 portrait") {
            it.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT &&
                it.findViewById<View>(R.id.aiInput)?.isShown == true
        }
        waitFor("K29 result") { model(it).state.value.criteria.districtId == "q10" && !model(it).state.value.aiBusy }
        onView(withId(R.id.aiInput)).check(matches(withText(text)))
        assertEquals(1, calls())
        checkUsage(1)
    }
}
