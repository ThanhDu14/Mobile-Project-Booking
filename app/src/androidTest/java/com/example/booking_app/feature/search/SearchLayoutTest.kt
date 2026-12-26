package com.example.booking_app.feature.search

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.R
import com.google.android.material.chip.Chip
import com.google.android.material.slider.RangeSlider
import com.google.android.material.color.MaterialColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.roundToInt

class SearchLayoutTest {
    @Test fun phoneAndWideFiltersAndCards() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val base = instrumentation.targetContext
        if (base.resources.configuration.smallestScreenWidthDp >= 600 &&
            InstrumentationRegistry.getArguments().getString("tablet") == "true") {
            val intent = android.content.Intent(base, android.app.Activity::class.java)
            androidx.test.core.app.ActivityScenario.launch<android.app.Activity>(intent).use { scenario ->
                scenario.onActivity { host ->
                    assertEquals(2, host.resources.getInteger(R.integer.search_grid_span))
                    val sheet = com.google.android.material.bottomsheet.BottomSheetDialog(host)
                    sheet.setContentView(R.layout.bottom_sheet_court_search_filter)
                    sheet.findViewById<RangeSlider>(R.id.priceRange)!!.setValues(50000f, 100000f)
                    sheet.findViewById<View>(R.id.apply)!!.setOnClickListener { sheet.dismiss() }
                    sheet.show()
                    sheet.behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
                }
                androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(R.id.apply))
                    .perform(androidx.test.espresso.action.ViewActions.click())
            }
        }
        val intent = android.content.Intent(base, android.app.Activity::class.java)
        androidx.test.core.app.ActivityScenario.launch<android.app.Activity>(intent).use { scenario ->
            for (width in listOf(360, 600)) {
                for (night in listOf(false, true)) {
                    val config = Configuration(base.resources.configuration).apply {
                        screenWidthDp = width
                        screenHeightDp = 860
                        densityDpi = 160
                        uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                            if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
                    }
                    val context = ContextThemeWrapper(base.createConfigurationContext(config), R.style.Theme_Bookingapp)
                    val columns = context.resources.getInteger(R.integer.search_grid_span)
                    assertEquals(if (width >= 600) 2 else 1, columns)
                    for ((label, layout) in listOf(
                        "filter" to R.layout.bottom_sheet_court_search_filter,
                        "card" to R.layout.item_search_venue,
                        "controls" to R.layout.view_court_search_controls,
                    )) {
                        lateinit var root: View
                        val w = if (label == "card") width / columns else width
                        scenario.onActivity { host ->
                            root = LayoutInflater.from(context).inflate(layout, FrameLayout(context), false)
                            if (label == "filter") {
                                root.findViewById<TextView>(R.id.district).text = "Quận 10"
                                root.findViewById<TextView>(R.id.start).text = context.getString(R.string.search_choose_start, "19:00")
                                root.findViewById<TextView>(R.id.end).text = context.getString(R.string.search_choose_end, "21:00")
                                root.findViewById<RangeSlider>(R.id.priceRange).setValues(50000f, 100000f)
                                for ((id, items) in listOf(R.id.days to listOf("Hôm nay", "Mai", "Thứ hai"),
                                    R.id.amenities to listOf("Gửi xe", "Phòng tắm"))) {
                                    val group = root.findViewById<android.view.ViewGroup>(id)
                                    for (item in items) group.addView(Chip(context).apply { text = item })
                                }
                            }
                            if (label == "card") {
                                root.findViewById<TextView>(R.id.name).text = "Sân cầu lông Hòa Bình"
                                root.findViewById<TextView>(R.id.district).text = "Quận 10 · 1 km"
                                root.findViewById<TextView>(R.id.rating).text = "4,5 (20)"
                                root.findViewById<TextView>(R.id.price).text = "80.000 đ/giờ"
                                root.findViewById<View>(R.id.favorite).visibility = View.VISIBLE
                            }
                            host.setContentView(root, FrameLayout.LayoutParams(w, if (label == "filter") 860 else -2))
                        }
                        instrumentation.waitForIdleSync()
                        scenario.onActivity {
                            if (label != "controls") {
                                val button = root.findViewById<View>(if (label == "filter") R.id.apply else R.id.favorite)
                                val minimum = (48 * context.resources.displayMetrics.density).roundToInt()
                                assertTrue("$label $width ${button.width} x ${button.height}",
                                    button.width >= minimum && button.height >= minimum)
                            }
                            val bitmap = Bitmap.createBitmap(w, root.height, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(MaterialColors.getColor(root, com.google.android.material.R.attr.colorSurface))
                            root.draw(Canvas(bitmap))
                            File(base.cacheDir, "search-$label-$width-$night.png").outputStream().use {
                                assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                            }
                            bitmap.recycle()
                        }
                    }
                }
            }
        }
    }
}
