package com.example.booking_app.feature.payment

import android.content.Context
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import androidx.core.view.descendants
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.R
import org.junit.Test
import kotlin.math.roundToInt

class PaymentScreensTest {
    @Test fun paymentTransferAndReceiptOnPhoneAndWideScreen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val failures = mutableSetOf<String>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for (width in listOf(360, 600)) for (night in listOf(Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES)) {
                val config = Configuration(context.resources.configuration).apply {
                    smallestScreenWidthDp = width
                    screenWidthDp = width
                    uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
                }
                val theme = ContextThemeWrapper(context.createConfigurationContext(config), R.style.Theme_Bookingapp)
                val density = theme.resources.displayMetrics.density
                fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec((dp * density).roundToInt(), View.MeasureSpec.EXACTLY)
                val minimum = (48 * density).roundToInt()
                for (layout in listOf(R.layout.fragment_payment, R.layout.fragment_payment_transfer, R.layout.fragment_payment_receipt)) {
                    val root = LayoutInflater.from(theme).inflate(layout, null) as android.view.ViewGroup
                    if (layout == R.layout.fragment_payment_transfer) {
                        check(!root.findViewById<View>(R.id.ivQr).contentDescription.isNullOrBlank())
                        root.findViewById<android.widget.TextView>(R.id.tvAccountNumber).text = "0123456789012345678"
                        root.findViewById<android.widget.TextView>(R.id.tvAccountHolder).text = "NGUYEN THI MINH ANH"
                    }
                    // Measure hidden retry/alternative actions too.
                    root.descendants.forEach { it.visibility = View.VISIBLE }
                    root.measure(exact(width), exact(800))
                    root.layout(0, 0, root.measuredWidth, root.measuredHeight)
                    root.descendants.filter { it.isClickable && it.id != View.NO_ID }.forEach {
                        if (it.width < minimum || it.height < minimum) {
                            failures += "$width/$night ${theme.resources.getResourceEntryName(it.id)} ${it.width}x${it.height} < $minimum"
                        }
                    }
                }
            }
        }
        check(failures.isEmpty()) { failures.joinToString() }
    }
}
