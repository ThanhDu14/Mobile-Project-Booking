package com.example.booking_app.feature.admin

import android.view.View
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.espresso.util.TreeIterables
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.MainActivity
import com.example.booking_app.R
import com.example.booking_app.feature.booking_management.domain.GenerateQrCodeUseCase
import com.google.firebase.auth.FirebaseAuth
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.containsString
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@HiltAndroidTest
class AdminLocalOwnerCheckInTest {
    @get:Rule val hilt = HiltAndroidRule(this)
    @Inject lateinit var auth: FirebaseAuth

    @Test fun typedCodeAndDecodedQrResolveSameOrderAndWriteOnce() = runBlocking {
        hilt.inject()
        assertEquals("demo-admin-repair", auth.app.options.projectId)
        auth.signInWithEmailAndPassword("ui-checkin-owner@example.test", "Test123456").await()
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                waitFor(withId(R.id.actionScanQrCard))
                onView(withId(R.id.actionScanQrCard)).perform(click())
                verify("  #sn2812  ")
                waitFor(withText(containsString("Mã đặt sân bị trùng")))

                onView(withId(R.id.checkInVenue)).perform(scrollTo(), click())
                onView(withText("CHECKIN Venue A")).perform(click())
                verify("SN2812")
                waitFor(withText("Đơn đặt sân SN2812"))
                waitFor(withText(containsString("Sân kiểm thử A")))

                if (InstrumentationRegistry.getArguments().getString("physicalQr") == "true") {
                    scanDemoQrWithCamera()
                } else {
                    verify(decodedQrCredential(DEMO_QR))
                }
                waitFor(withText("Đơn đặt sân SN2812"))
                waitFor(withText(containsString("Sân kiểm thử A")))
                onView(withId(R.id.confirmPaymentButton)).perform(scrollTo(), click())
                waitFor(withText("Đã check-in đơn SN2812"))
                capture("short-code-success.png")

                verify("SN2812")
                waitFor(withText("Đơn đặt sân đã được check-in trước đó"))
                capture("short-code-repeat.png")
            }
        } finally {
            auth.signOut()
        }
    }

    private fun verify(value: String) {
        onView(withId(R.id.bookingCode)).perform(scrollTo(), replaceText(value), closeSoftKeyboard())
        onView(withId(R.id.submitCheckIn)).perform(scrollTo(), click())
    }

    private fun scanDemoQrWithCamera() {
        onView(withId(R.id.scanQr)).perform(scrollTo(), click())
        Log.i("OwnerCheckInCamera", "Waiting for optical scan of the demo QR")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val fieldId = "${instrumentation.targetContext.packageName}:id/bookingCode"
        val qrReady = instrumentation.targetContext.getString(R.string.owner_checkin_qr_ready)
        val deadline = SystemClock.elapsedRealtime() + 180_000
        do {
            val field = instrumentation.uiAutomation.rootInActiveWindow
                ?.findAccessibilityNodeInfosByViewId(fieldId)?.firstOrNull()
            if (field?.text?.toString() == qrReady) {
                Log.i("OwnerCheckInCamera", "Camera returned a QR to the check-in form")
                onView(withId(R.id.submitCheckIn)).perform(scrollTo(), click())
                return
            }
            SystemClock.sleep(250)
        } while (SystemClock.elapsedRealtime() < deadline)
        throw AssertionError("No optical scan result for the demo booking")
    }

    private fun capture(name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val run = InstrumentationRegistry.getArguments().getString("captureVariant") ?: "phone-light"
        val directory = File(instrumentation.targetContext.getExternalFilesDir(null), "admin-validation/$run")
        directory.mkdirs()
        val image = instrumentation.uiAutomation.takeScreenshot()
        File(directory, name).outputStream().use { stream ->
            image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)
        }
        image.recycle()
    }

    private fun decodedQrCredential(token: String): String {
        val qr = GenerateQrCodeUseCase()(token)
        val pixels = IntArray(qr.width * qr.height) { i ->
            if (qr.isSet(i % qr.width, i / qr.width)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(qr.width, qr.height, pixels)))
        return QRCodeReader().decode(bitmap).text
    }

    private fun waitFor(matcher: Matcher<View>) {
        onView(isRoot()).perform(object : ViewAction {
            override fun getConstraints(): Matcher<View> = isRoot()
            override fun getDescription(): String = "Wait for $matcher"
            override fun perform(uiController: UiController, view: View) {
                val visible = allOf(matcher, isDisplayed())
                val deadline = android.os.SystemClock.elapsedRealtime() + 20_000
                do {
                    if (TreeIterables.breadthFirstViewTraversal(view).any(visible::matches)) return
                    uiController.loopMainThreadForAtLeast(50)
                } while (android.os.SystemClock.elapsedRealtime() < deadline)
                throw AssertionError("Timed out waiting for $matcher")
            }
        })
    }

    private companion object {
        const val DEMO_QR = "ui-checkin-demo-token"
    }
}
