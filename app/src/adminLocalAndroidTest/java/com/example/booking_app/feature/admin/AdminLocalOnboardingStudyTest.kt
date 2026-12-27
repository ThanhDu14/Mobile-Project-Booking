package com.example.booking_app.feature.admin

import android.app.Activity
import android.app.Instrumentation
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.provider.MediaStore
import android.view.View
import androidx.core.net.toUri
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.RootMatchers.isPlatformPopup
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.espresso.util.TreeIterables
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.MainActivity
import com.example.booking_app.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import javax.inject.Inject

@HiltAndroidTest
class AdminLocalOnboardingStudyTest {
    @get:Rule val hilt = HiltAndroidRule(this)
    @Inject lateinit var auth: FirebaseAuth
    @Inject lateinit var firestore: FirebaseFirestore

    @Test fun tenVirtualApplicantsSubmit() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("virtualOnboarding") == "true")
        hilt.inject()
        assertEquals("demo-admin-repair", auth.app.options.projectId)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val resolver = context.contentResolver
        val image = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "TEST-onboarding.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        }
        val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, image))
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        checkNotNull(resolver.openOutputStream(uri)).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bitmap.recycle()
        var passed = 0
        try {
            for (trial in 1..10) {
                val uid = "handoff-applicant-$trial"
                auth.signInWithEmailAndPassword("$uid@example.test", "Test123456").await()
                try {
                    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                        waitFor(withId(R.id.tab_home))
                        var started = 0L
                        scenario.onActivity {
                            started = SystemClock.elapsedRealtime()
                            val host = it.supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
                            host.navController.navigate("smashnow://owner/apply?mode=new".toUri())
                        }
                        waitFor(allOf(withId(R.id.venueName), isEnabled()))
                        fill(R.id.venueName, "TEST Virtual Venue $trial")
                        fill(R.id.address, "TEST Su Van Hanh $trial")
                        fill(R.id.venuePhone, "0900000000")
                        fill(R.id.courtCount, (1 + trial % 4).toString())
                        fill(R.id.representativeName, "TEST Applicant $trial")
                        fill(R.id.representativePhone, "0900000000")
                        onView(withId(R.id.district)).perform(scrollTo(), click())
                        onView(withText("TEST District")).inRoot(isPlatformPopup()).perform(click())
                        onView(withId(R.id.changePin)).perform(scrollTo(), click())
                        onView(withId(R.id.latitude)).inRoot(isDialog()).perform(scrollTo(), replaceText("10.77"), closeSoftKeyboard())
                        onView(withId(R.id.longitude)).inRoot(isDialog()).perform(scrollTo(), replaceText("106.66"), closeSoftKeyboard())
                        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())
                        Intents.init()
                        try {
                            val selected = Intent().setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            Intents.intending(hasAction(Intent.ACTION_GET_CONTENT)).respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, selected))
                            onView(withId(R.id.addPhoto)).perform(scrollTo(), click())
                            waitFor(allOf(withId(R.id.addPhoto), isEnabled()))
                            onView(withId(R.id.addDocument)).perform(scrollTo(), click())
                            waitFor(allOf(withId(R.id.addDocument), isEnabled()))
                        } finally {
                            Intents.release()
                        }
                        onView(withId(R.id.reviewButton)).perform(click())
                        waitFor(withId(R.id.submitButton))
                        onView(withId(R.id.submitButton)).perform(click())
                        waitFor(allOf(withId(R.id.statusTitle), withText(R.string.owner_status_pending)))
                        val elapsed = SystemClock.elapsedRealtime() - started
                        val profile = firestore.document("users/$uid").get(Source.SERVER).await()
                        assertEquals("PENDING", profile.getString("ownerStatus"))
                        if (elapsed <= 300_000) passed++
                        println("VirtualOnboarding trial=$trial result=PENDING elapsed_ms=$elapsed")
                        if (trial == 1) {
                            val screenshot = instrumentation.uiAutomation.takeScreenshot()
                            File(context.getExternalFilesDir(null), "virtual-onboarding-pending.png").outputStream().use {
                                screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
                            }
                            screenshot.recycle()
                        }
                    }
                } finally {
                    auth.signOut()
                }
            }
            assertEquals(10, passed)
        } finally {
            resolver.delete(uri, null, null)
        }
    }

    private fun fill(id: Int, text: String) {
        onView(withId(id)).perform(scrollTo(), replaceText(text), closeSoftKeyboard())
    }

    private fun waitFor(matcher: Matcher<View>) {
        onView(isRoot()).perform(object : ViewAction {
            override fun getConstraints(): Matcher<View> = isRoot()
            override fun getDescription() = "Wait for onboarding control $matcher"
            override fun perform(controller: UiController, root: View) {
                val deadline = SystemClock.elapsedRealtime() + 15_000
                do {
                    if (TreeIterables.breadthFirstViewTraversal(root).any { it.isShown && matcher.matches(it) }) return
                    controller.loopMainThreadForAtLeast(50)
                } while (SystemClock.elapsedRealtime() < deadline)
                throw AssertionError("Missing onboarding control $matcher")
            }
        })
    }
}
