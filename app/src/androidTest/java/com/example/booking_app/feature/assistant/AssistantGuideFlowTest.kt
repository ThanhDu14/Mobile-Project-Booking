package com.example.booking_app.feature.assistant

import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.R
import com.example.booking_app.core.session.*
import com.example.booking_app.feature.assistant.data.JsonAssistantGuideCatalog
import com.example.booking_app.feature.assistant.data.NavigationAssistantReader
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.assistant.ui.AssistantFragment
import com.example.booking_app.feature.assistant.ui.AssistantViewModel
import com.example.booking_app.feature.booking.BookingTestActivity
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@HiltAndroidTest
class AssistantGuideFlowTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Test fun guestFaqBackstackAndModeSwitchEndToEnd() {
        hilt.inject()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val catalog = JsonAssistantGuideCatalog(
            context.assets.open("assistant/guides.vi.json").bufferedReader().use { it.readText() }
        )
        val answer = requireNotNull(catalog.get("QR")).text
        val session = object : SessionManager {
            override val sessionState = MutableStateFlow<SessionState>(SessionState.SignedOut(null))
            override val isGuest = MutableStateFlow(true)
            override fun currentUid() = (sessionState.value as? SessionState.SignedIn)?.uid
            override fun currentAppRole() = currentUid()?.let { AppRole.OWNER }
            override suspend fun refresh(forceTokenRefresh: Boolean) = Unit
            override suspend fun signOut() = error("Unexpected logout")
        }
        val modes = object : AppModeController {
            override val mode = MutableStateFlow(AppMode.PLAYER)
            override fun modeFor(state: SessionState) = mode.value
            override suspend fun switchTo(target: AppMode): Result<AppMode> {
                mode.value = target
                return Result.success(target)
            }
        }
        val parses = AtomicInteger()
        val writes = AtomicInteger()
        val api = object : AssistantApi {
            override suspend fun parse(request: AssistantRequest): Nothing {
                parses.incrementAndGet()
                error("Local FAQ must not invoke Gemini")
            }
            override suspend fun usage(requestId: String?) = AssistantUsage(serviceAvailable = false)
        }
        val history = object : AssistantHistory {
            override suspend fun load(uid: String) = emptyList<AssistantMessage>()
            override suspend fun append(correlation: AssistantCorrelation, message: AssistantMessage): Boolean {
                writes.incrementAndGet()
                return true
            }
            override suspend fun clear(uid: String) = Unit
        }
        val factory = viewModelFactory {
            initializer {
                AssistantViewModel(api, history, NavigationAssistantReader(), AssistantGuideProvider { catalog },
                    session, modes, AssistantHistoryOperationCoordinator())
            }
        }
        lateinit var vm: AssistantViewModel
        val root = Fragment(android.R.layout.simple_list_item_1)
        val detail = Fragment(android.R.layout.simple_list_item_1)
        ActivityScenario.launch(BookingTestActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                vm = ViewModelProvider(host, factory)[AssistantViewModel::class.java]
                val fm = host.supportFragmentManager
                fm.beginTransaction().replace(android.R.id.content, root, "qa-root").commitNow()
                fm.beginTransaction().replace(android.R.id.content, detail, "qa-detail").addToBackStack("detail").commit()
                fm.executePendingTransactions()
                AssistantFragment().showNow(fm, AssistantFragment.TAG)
            }
            runBlocking { withTimeout(5000) { vm.uiState.first { it.guidesReady && it.available } } }
            onView(withId(R.id.guestRow)).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withId(R.id.composer)).check(matches(withEffectiveVisibility(Visibility.GONE)))
            onView(withId(R.id.guideQr)).perform(click())
            onView(withText(answer)).inRoot(isDialog()).check(matches(isDisplayed()))
            pressBack()
            scenario.onActivity { host ->
                val fm = host.supportFragmentManager
                fm.executePendingTransactions()
                assertNull(fm.findFragmentByTag(AssistantFragment.TAG))
                assertEquals(1, fm.backStackEntryCount)
                assertSame(detail, fm.findFragmentById(android.R.id.content))
                AssistantFragment().showNow(fm, AssistantFragment.TAG)
            }
            onView(withText(answer)).inRoot(isDialog()).check(matches(isDisplayed()))
            scenario.recreate()
            scenario.onActivity { host ->
                assertSame(vm, ViewModelProvider(host, factory)[AssistantViewModel::class.java])
            }
            onView(withText(answer)).inRoot(isDialog()).check(matches(isDisplayed()))
            scenario.onActivity {
                session.isGuest.value = false
                session.sessionState.value = SessionState.SignedIn("owner", AppRole.OWNER, true)
            }
            onView(withId(R.id.composer)).check(matches(isDisplayed()))
            onView(withText(answer)).inRoot(isDialog()).check(doesNotExist())
            runBlocking {
                modes.switchTo(AppMode.OWNER).getOrThrow()
                withTimeout(5000) { vm.uiState.first { !it.available } }
            }
            scenario.onActivity { host ->
                val fm = host.supportFragmentManager
                fm.executePendingTransactions()
                assertNull(fm.findFragmentByTag(AssistantFragment.TAG))
                assertTrue(vm.uiState.value.messages.isEmpty())
                assertEquals("qa-detail", fm.findFragmentById(android.R.id.content)?.tag)
            }
            pressBack()
            scenario.onActivity { assertEquals("qa-root", it.supportFragmentManager.findFragmentById(android.R.id.content)?.tag) }
            assertEquals(0, parses.get())
            assertEquals(0, writes.get())
        }
    }
}
