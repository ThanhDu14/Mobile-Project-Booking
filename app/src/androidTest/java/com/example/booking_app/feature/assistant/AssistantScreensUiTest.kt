package com.example.booking_app.feature.assistant

import android.content.Context
import android.content.res.Configuration
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifies DuBai assistant layouts, resources, 48dp touch targets and TalkBack attributes
 * across phone (360dp) and tablet (w600dp) widths in both light and dark modes (T051).
 */
@RunWith(AndroidJUnit4::class)
class AssistantScreensUiTest {

    @Test
    fun allFourScreenAndThemeConfigsRenderAccessibleControls() {
        val baseContext = isolatedFixtureContext()
        val configs = listOf(
            360 to false,
            360 to true,
            600 to false,
            600 to true,
        )

        var lightSurface: Int? = null
        var darkSurface: Int? = null

        for ((widthDp, dark) in configs) {
            val configuration = Configuration(baseContext.resources.configuration).apply {
                screenWidthDp = widthDp
                smallestScreenWidthDp = widthDp
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                    if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            }
            val themed = ContextThemeWrapper(
                baseContext.createConfigurationContext(configuration),
                R.style.Theme_Bookingapp,
            )

            val expectedBubbleDp = if (widthDp >= 600) 480f else 260f
            val actualBubblePx = themed.resources.getDimension(R.dimen.assistant_bubble_max_width)
            assertEquals(
                "assistant_bubble_max_width mismatch at ${widthDp}dp",
                dpF(themed, expectedBubbleDp),
                actualBubblePx,
                1.5f,
            )

            val surface = ContextCompat.getColor(themed, R.color.sn_surface)
            if (dark) darkSurface = surface else lightSurface = surface

            var root: View? = null
            var messageRow: View? = null
            var cardRow: View? = null

            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val inflater = LayoutInflater.from(themed)
                root = inflater.inflate(R.layout.fragment_assistant, null, false)
                messageRow = inflater.inflate(R.layout.item_assistant_message, null, false)
                cardRow = inflater.inflate(R.layout.item_assistant_card, null, false)
            }

            val assistantView = requireNotNull(root)
            val widthSpec = View.MeasureSpec.makeMeasureSpec(dp(themed, widthDp), View.MeasureSpec.EXACTLY)
            val heightSpec = View.MeasureSpec.makeMeasureSpec(dp(themed, 800), View.MeasureSpec.EXACTLY)
            assistantView.measure(widthSpec, heightSpec)
            assistantView.layout(0, 0, assistantView.measuredWidth, assistantView.measuredHeight)

            val minTouchPx = dp(themed, 48)
            val options = assistantView.findViewById<ImageButton>(R.id.options)
            val close = assistantView.findViewById<ImageButton>(R.id.close)
            val send = assistantView.findViewById<MaterialButton>(R.id.send)
            val usage = assistantView.findViewById<TextView>(R.id.usage)
            val error = assistantView.findViewById<TextView>(R.id.error)
            val messages = assistantView.findViewById<View>(R.id.messages)

            assertFalse(options.contentDescription.isNullOrBlank())
            assertFalse(close.contentDescription.isNullOrBlank())
            assertFalse(send.contentDescription.isNullOrBlank())
            assertFalse(messages.contentDescription.isNullOrBlank())
            assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE, usage.accessibilityLiveRegion)
            assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE, error.accessibilityLiveRegion)

            for (id in listOf(
                R.id.options, R.id.close, R.id.send, R.id.search, R.id.bookings,
                R.id.manualSearch, R.id.manualBookings, R.id.retryQuestion, R.id.retryClear,
                R.id.login, R.id.input,
            )) {
                val view = requireNotNull(assistantView.findViewById<View>(id))
                assertTrue(
                    "View $id minHeight < 48dp on ${widthDp}dp dark=$dark",
                    view.minimumHeight >= minTouchPx || view.height >= minTouchPx ||
                        (view.layoutParams?.height ?: 0) >= minTouchPx,
                )
            }
            for (chipId in listOf(
                R.id.guideBooking, R.id.guideQr, R.id.guidePayment,
                R.id.guideMap, R.id.guideCancel, R.id.guideHelp,
            )) {
                val chip = requireNotNull(assistantView.findViewById<Chip>(chipId))
                assertTrue(
                    "Chip $chipId touch target < 48dp on ${widthDp}dp dark=$dark",
                    chip.height >= minTouchPx || (chip.layoutParams?.height ?: 0) >= minTouchPx,
                )
                assertFalse(chip.text.isNullOrBlank())
            }

            val cardAction = requireNotNull(cardRow?.findViewById<MaterialButton>(R.id.action))
            assertTrue("Card action minHeight < 48dp", cardAction.minimumHeight >= minTouchPx)
            assertNotNull(messageRow?.findViewById<View>(R.id.bubble))
            assertNotNull(messageRow?.findViewById<View>(R.id.text))
            assertNotNull(cardRow?.findViewById<View>(R.id.title))
            assertNotNull(cardRow?.findViewById<View>(R.id.detail))
        }

        assertNotNull(lightSurface)
        assertNotNull(darkSurface)
        assertNotEquals("Light and dark assistant surfaces must differ", lightSurface, darkSurface)
    }

    private fun dp(context: Context, value: Int) = dpF(context, value.toFloat()).toInt()

    private fun dpF(context: Context, value: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics)
}
