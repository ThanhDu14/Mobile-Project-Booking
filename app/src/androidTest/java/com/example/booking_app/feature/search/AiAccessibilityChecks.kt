package com.example.booking_app.feature.search

import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.R
import com.example.booking_app.feature.search.domain.VoiceError
import com.example.booking_app.feature.search.domain.VoiceEvent
import com.example.booking_app.feature.search.domain.VoiceInput
import com.example.booking_app.feature.search.ui.SearchNotice
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val SPOKEN = "tối mai sân quận mười dưới một trăm nghìn"

/** Only used by the disposable AVD. The OS still owns the real permission sheet. */
internal class DemoVoiceInput : VoiceInput {
    private var first = true
    override fun isAvailable() = true
    override fun listen() = flow {
        emit(VoiceEvent.Ready)
        if (first) {
            first = false
            emit(VoiceEvent.Error(VoiceError.NO_MATCH))
        } else {
            emit(VoiceEvent.Partial("tối mai"))
            emit(VoiceEvent.Final(SPOKEN))
        }
    }
}

/** No tap, audio capture, transcript logging, or permission changes from instrumentation. */
internal fun AiSearchDeviceChecks.listenOnPhone() {
    check(!disposable && InstrumentationRegistry.getArguments().getString("manualVoice") == "true")
    waitFor("speech service") { model(it).state.value.voiceAvailable }
    checkUsage(0)
    waitForListener("voice")
    scenario.onActivity {
        val state = model(it).state.value
        check(!state.listening && state.criteria.keyword.isNotBlank())
    }
    assertEquals(0, calls())
    checkUsage(0)
    waitForListener("silence")
    scenario.onActivity { check(model(it).state.value.notice == SearchNotice.VOICE_NO_MATCH) }
    assertEquals(0, calls())
    checkUsage(0)
}

internal fun AiSearchDeviceChecks.permission(deny: Boolean) {
    check(disposable)
    checkUsage(0)
    val mic = onView(org.hamcrest.Matchers.allOf(
        withId(com.google.android.material.R.id.text_input_end_icon),
        isDescendantOfA(withId(R.id.searchField)),
        isDisplayed(),
    ))
    mic.perform(click())
    onView(withText(R.string.search_voice_rationale)).inRoot(isDialog()).check(matches(isDisplayed()))
    onView(withText(R.string.search_voice_continue)).inRoot(isDialog()).perform(click())
    answerAvdPermission(deny)
    if (deny) {
        waitFor("denied") { model(it).state.value.voiceDenied }
        mic.check(matches(withContentDescription(R.string.search_voice_denied_cd)))
        type("gõ bằng tay")
        type("") // ô trống thì micro hiện lại
        mic.perform(click())
        onView(withText(R.string.search_voice_open_settings)).check(matches(isDisplayed()))
        assertEquals(0, calls())
        checkUsage(0)
        return
    }
    waitFor("silence") { model(it).state.value.notice == SearchNotice.VOICE_NO_MATCH }
    onView(withText(R.string.search_voice_no_match)).check(matches(isDisplayed()))
    checkUsage(0)
    mic.perform(click())
    waitFor("dictated text") { model(it).state.value.criteria.keyword == SPOKEN }
    onView(withId(R.id.keyword)).check(matches(withText(SPOKEN)))
    assertEquals(0, calls())
    checkUsage(0)
    submit()
    waitFor("spoken criteria") {
        val c = model(it).state.value.criteria
        c.districtId == "q10" && c.priceMax == 100000L &&
            c.window?.date == model(it).today().plusDays(1) &&
            c.window?.start?.toHhmm() == "1800" && c.window?.end?.toHhmm() == "2200"
    }
    checkUsage(1)
}

internal fun AiSearchDeviceChecks.dropIn() {
    type("tối thứ 7 có buổi vãng lai nào ở Q3 không")
    submit()
    waitFor("K20 navigation") { nav(it).navController.currentDestination?.id == R.id.dropInListFragment }
    scenario.onActivity {
        val args = requireNotNull(nav(it).navController.currentBackStackEntry?.arguments)
        assertEquals("q3", args.getString("aiDistrictIds"))
        assertEquals("EVENING", args.getString("aiTimeSlot"))
        val date = requireNotNull(args.getString("aiDate")).replace("-", "")
        assertEquals(DayOfWeek.SATURDAY, LocalDate.parse(date, DateTimeFormatter.BASIC_ISO_DATE).dayOfWeek)
    }
    assertEquals(1, calls())
    checkUsage(1)
}

internal fun AiSearchDeviceChecks.tablet() {
    check(disposable)
    waitFor("K30 tablet ready") {
        it.resources.configuration.screenWidthDp >= 600 && model(it).state.value.usage?.remaining == 10
    }
    onView(withId(R.id.searchField)).check(matches(isDisplayed()))
    type("kể chuyện cười đi")
    submit()
    waitFor("tablet off topic") { model(it).state.value.notice == SearchNotice.OFF_TOPIC }
    onView(withId(R.id.resultsMessage)).check(matches(withText(R.string.search_result_empty)))
    type("tìm sân Quận 10")
    submit()
    waitFor("K30 clarification") { model(it).state.value.clarification != null }
    onView(withId(R.id.clarifyChoices)).check { view, error ->
        if (error != null) throw error
        val group = view as ViewGroup
        assertEquals(4, group.childCount)
        for (index in 0 until group.childCount) {
            val child = group.getChildAt(index) as TextView
            checkTouchTarget(child)
            check(child.layout.getEllipsisCount(0) == 0)
            check(child.getGlobalVisibleRect(Rect()))
        }
    }
    capture("K30")
    onView(withText(R.string.search_ai_tomorrow)).perform(click())
    waitFor("tablet results") { model(it).state.value.criteria.districtId == "q10" }
    checkUsage(2)
    assertEquals(2, calls())

    // 021 K24: the tablet keeps the live map beside the AI controls.
    type("sân quận 3 tối mai")
    submit()
    waitFor("K24 q3 marker") { host ->
        val state = model(host).state.value
        val provider = host.findViewById<ViewGroup>(R.id.mapHost)?.getChildAt(0)
            ?.accessibilityNodeProvider ?: return@waitFor false
        state.complete && state.criteria.districtId == "q3" &&
            state.venues.singleOrNull()?.id == "demo022-q3" &&
            (1..400).any { provider.createAccessibilityNodeInfo(it)?.contentDescription
                ?.toString()?.startsWith("Sân mẫu Quận 3,") == true }
    }
    checkUsage(3)
    assertEquals(3, calls())
}

internal fun answerAvdPermission(deny: Boolean) {
    check(android.os.Build.HARDWARE in setOf("ranchu", "goldfish"))
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    automation.serviceInfo = automation.serviceInfo.apply {
        flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
    }
    val id = if (deny) "permission_deny_button" else "permission_allow_foreground_only_button"
    val deadline = SystemClock.elapsedRealtime() + 10000
    var clicked = false
    while (!clicked && SystemClock.elapsedRealtime() < deadline) {
        val root = automation.rootInActiveWindow
        if (root?.packageName == "com.android.permissioncontroller") {
            val button = root.findAccessibilityNodeInfosByViewId("com.android.permissioncontroller:id/$id")
                .firstOrNull { it.isVisibleToUser && it.isEnabled }
            clicked = button?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        }
        if (!clicked) SystemClock.sleep(120)
    }
    check(clicked) { "Missing permission action $id" }
}
