package com.example.booking_app.feature.search

import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.feature.search.domain.model.HomeVenue
import com.example.booking_app.feature.search.ui.VenueCardFormatter
import org.junit.Assert.*
import org.junit.Test

class VenueCardFormatterTest {
    @Test fun displayAndAccessibilityUseTheSameValues() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val item = HomeVenue("id", "Sân A", "Quận 10", null, 80000L, 4.6, 128, 850.0)
        val base = VenueCardFormatter(context, item)
        assertEquals("từ 80.000 đ/giờ", base.price)
        assertEquals("★ 4,6 (128)", base.rating)
        assertEquals("Sân A, Quận 10 · 850 m, từ 80.000 đ/giờ, ★ 4,6 (128)", base.description)
        val peak = VenueCardFormatter(context, item.copy(distanceMeters = 1200.0,
            window = BookingSearchWindow.parse("20261227", "1900", "2100"), windowPricePerHour = 95000))
        assertEquals("95.000 đ/giờ · 19:00–21:00", peak.price)
        assertEquals("1,2 km", peak.distance)
        val missing = VenueCardFormatter(context, item.copy(minPricePerHour = null, ratingCount = 0, distanceMeters = null))
        assertEquals("Liên hệ", missing.price)
        assertEquals("Chưa có đánh giá", missing.rating)
        assertNull(missing.distance)
    }
}
