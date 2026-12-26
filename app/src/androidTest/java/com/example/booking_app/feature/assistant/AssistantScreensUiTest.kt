package com.example.booking_app.feature.assistant

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.feature.assistant.domain.AssistantCard
import com.example.booking_app.feature.assistant.ui.bindAssistantComposer
import com.example.booking_app.databinding.FragmentAssistantBinding
import com.example.booking_app.feature.assistant.domain.AssistantMessage
import com.example.booking_app.feature.assistant.ui.AssistantMessageAdapter
import com.example.booking_app.feature.assistant.domain.AssistantPhase
import com.example.booking_app.feature.assistant.ui.AssistantUiState
import com.example.booking_app.feature.assistant.ui.renderAssistantStatus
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
                fontScale = InstrumentationRegistry.getArguments().getString("assistantFontScale")?.toFloat() ?: fontScale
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
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                assistantView.findViewById<TextView>(R.id.usage).text = themed.getString(R.string.assistant_usage, 20, 20)
                assistantView.measure(widthSpec, heightSpec)
                assistantView.layout(0, 0, assistantView.measuredWidth, assistantView.measuredHeight)
                for (id in listOf(R.id.options, R.id.close, R.id.send)) {
                    val button = assistantView.findViewById<View>(id)
                    val icon = Bitmap.createBitmap(button.width, button.height, Bitmap.Config.ARGB_8888)
                    button.draw(Canvas(icon))
                    // Sample only the centre, excluding the rounded edge and any shadow.
                    val radius = dp(themed, 12)
                    var low = 1f
                    var high = 0f
                    for (x in -radius..radius) for (y in -radius..radius) {
                        val pixel = icon.getPixel(button.width / 2 + x, button.height / 2 + y)
                        val luminance = Color.luminance(androidx.core.graphics.ColorUtils.compositeColors(pixel, surface))
                        low = minOf(low, luminance)
                        high = maxOf(high, luminance)
                    }
                    icon.recycle()
                    assertTrue("Invisible ${themed.resources.getResourceEntryName(id)} at ${widthDp}dp dark=$dark",
                        (high + 0.05f) / (low + 0.05f) >= 3f)
                }
                // Exercise layout constraints separately from Fragment state transitions.
                val b = FragmentAssistantBinding.bind(assistantView)
                b.usage.text = themed.getString(R.string.assistant_usage, 19, 20)
                val minTouch = themed.resources.getDimensionPixelSize(R.dimen.touch_min)
                assertTrue(minTouch >= dp(themed, 48))
                fun checkTargets(vararg views: View) {
                    for (view in views) {
                        assertTrue("Target ${view.id} is ${view.width}x${view.height} at ${widthDp}dp, need $minTouch, view min ${view.minimumHeight}",
                            view.isVisible && view.width >= minTouch && view.height >= minTouch)
                    }
                }
                // Re-measure the same UI with 320dp occupied by an on-screen keyboard.
                val shortHeight = dp(themed, 480)
                fun snapshot(suffix: String) {
                    assistantView.measure(widthSpec, View.MeasureSpec.makeMeasureSpec(shortHeight, View.MeasureSpec.EXACTLY))
                    assistantView.layout(0, 0, assistantView.measuredWidth, shortHeight)
                    assertTrue("Clipped composer $widthDp $suffix", b.composer.bottom <= shortHeight)
                    checkTargets(b.input, b.send)
                    if (b.manualActions.isVisible) {
                        checkTargets(b.manualSearch, b.manualBookings, b.retryQuestion)
                        assertTrue(b.statusScroll.height >= minTouch)
                        val panel = b.statusScroll.parent as View
                        assertTrue(panel.top + b.statusScroll.bottom <= b.topicScroll.top)
                        b.statusScroll.scrollTo(0, b.retryQuestion.bottom)
                        assertTrue(b.retryQuestion.bottom <= b.statusScroll.scrollY + b.statusScroll.height)
                        b.statusScroll.scrollTo(0, 0)
                    }
                    assistantView.measure(widthSpec, heightSpec)
                    assistantView.layout(0, 0, assistantView.measuredWidth, assistantView.measuredHeight)
                    assertTrue(b.messages.height > 0 && b.composer.bottom <= assistantView.height)
                    if (InstrumentationRegistry.getArguments().getString("dubaiCapture") != "true") return
                    check(baseContext.packageName == "com.example.booking_app.adminlocal")
                    val bitmap = Bitmap.createBitmap(assistantView.width, assistantView.height, Bitmap.Config.ARGB_8888)
                    assistantView.draw(Canvas(bitmap))
                    val mode = if (dark) "dark" else "light"
                    baseContext.openFileOutput("dubai-$widthDp-$mode$suffix.png", Context.MODE_PRIVATE).use {
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                    bitmap.recycle()
                }
                snapshot("")
                checkTargets(b.options, b.close, b.search, b.bookings, b.guideBooking, b.guideQr,
                    b.guidePayment, b.guideMap, b.guideCancel, b.guideHelp)
                assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE, b.loadingText.accessibilityLiveRegion)
                val sends = mutableListOf<String>()
                b.bindAssistantComposer { sends.add(it) }
                b.input.setText("Tìm sân")
                b.send.isEnabled = false
                b.input.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_SEND)
                assertTrue(sends.isEmpty())
                assertEquals("Tìm sân", b.input.text.toString())
                b.send.isEnabled = true
                b.input.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_SEND)
                assertEquals(listOf("Tìm sân"), sends)
                assertTrue(b.input.text.isNullOrEmpty())
                b.empty.isVisible = false
                b.messages.layoutManager = LinearLayoutManager(themed)
                fun showMessage(fromUser: Boolean, text: String) {
                    val adapter = AssistantMessageAdapter { error("Layout test only") }
                    b.messages.adapter = adapter
                    adapter.submitList(listOf(AssistantMessage(conversationId = "demo", fromUser = fromUser, text = text)))
                }
                showMessage(true, "Tìm sân ở Quận 12")
                val player = AssistantUiState(guest = false)
                b.renderAssistantStatus(player.copy(phase = AssistantPhase.SUBMITTING))
                b.send.isEnabled = false
                snapshot("-loading")
                assertTrue(b.loadingText.height > 0 && b.loadingText.text.isNotBlank())
                b.send.isEnabled = true
                val blocked = setOf(R.string.assistant_auth_v2, R.string.assistant_service_limit,
                    R.string.assistant_personal_limit)
                for (notice in blocked + listOf(R.string.assistant_network_v2, R.string.assistant_busy_v2,
                    R.string.assistant_timeout_v2)) {
                    val retry = notice !in blocked
                    b.renderAssistantStatus(player.copy(phase = AssistantPhase.FAILED, notice = notice,
                        retryText = if (retry) "Tìm sân ở Quận 12" else null))
                    assertEquals(themed.getString(notice), b.error.text.toString())
                    assertTrue(b.error.isVisible && b.manualActions.isVisible && !b.loadingRow.isVisible)
                    assertEquals(retry, b.retryQuestion.isVisible)
                    if (notice == R.string.assistant_timeout_v2) {
                        snapshot("-timeout")
                        assertTrue(b.retryQuestion.height >= dp(themed, 48))
                        assertTrue(b.error.height > 0 && b.error.bottom <= b.manualActions.top)
                    }
                    b.renderAssistantStatus(player.copy(phase = AssistantPhase.READY))
                    assertFalse(b.error.isVisible || b.manualActions.isVisible || b.retryQuestion.isVisible)
                }
                showMessage(false, "Tìm thấy hai cơ sở ở Quận 12.")
                snapshot("-result")
                assertEquals(1, b.messages.childCount)
                assertTrue(b.messages.getChildAt(0).bottom <= b.messages.height)
                val clicks = mutableListOf<AssistantAction>()
                val adapter = AssistantMessageAdapter { clicks.add(it) }
                val cards = listOf("Cơ sở thử A", "Cơ sở thử B").mapIndexed { i, title ->
                    AssistantCard(title, "Sân thử", AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = "v$i"))
                }
                val manual = AssistantAction(AssistantActionKind.OPEN_SEARCH)
                adapter.submitList(listOf(AssistantMessage(conversationId = "demo", fromUser = false,
                    text = "Kết quả tìm sân", cards = cards, actions = listOf(manual))))
                val holder = adapter.createViewHolder(b.messages, 0)
                adapter.bindViewHolder(holder, 0)
                holder.itemView.measure(widthSpec, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                holder.itemView.layout(0, 0, holder.itemView.measuredWidth, holder.itemView.measuredHeight)
                for ((i, card) in cards.withIndex()) {
                    val button = holder.binding.cards.getChildAt(i).findViewById<MaterialButton>(R.id.action)
                    checkTargets(button)
                    assertTrue(button.contentDescription.toString().contains(card.title))
                    assertTrue(button.performClick())
                }
                val more = holder.binding.actions.getChildAt(0)
                checkTargets(more)
                assertTrue(more.performClick())
                assertEquals(cards.map { it.action } + manual, clicks)
            }

            val minTouchPx = dp(themed, 48)
            val options = assistantView.findViewById<ImageButton>(R.id.options)
            val close = assistantView.findViewById<ImageButton>(R.id.close)
            val send = assistantView.findViewById<ImageButton>(R.id.send)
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

    @Test
    fun guestStateKeepsGuideSurfaceAndHidesRetryOrBusinessActions() {
        val context = isolatedFixtureContext()
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val themed = ContextThemeWrapper(context, R.style.Theme_Bookingapp)
            val root = LayoutInflater.from(themed).inflate(R.layout.fragment_assistant, null, false)
            val binding = FragmentAssistantBinding.bind(root)
            val state = AssistantUiState(guest = true, phase = AssistantPhase.FAILED,
                notice = R.string.assistant_auth_v2, retryText = "Tìm sân", retryEnabled = true)
            binding.renderAssistantStatus(state)
            assertTrue(binding.error.isVisible)
            assertFalse(binding.manualActions.isVisible)
            assertFalse(binding.retryQuestion.isVisible)
            assertTrue(binding.guideQr.isVisible && binding.guideHelp.isVisible)
        }
    }

    private fun dp(context: Context, value: Int) = dpF(context, value.toFloat()).toInt()

    private fun dpF(context: Context, value: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics)
}
