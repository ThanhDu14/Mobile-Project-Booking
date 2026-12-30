package com.example.booking_app.feature.search.ui.map

import com.example.booking_app.feature.search.domain.model.HomeVenue
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkerDescriptionsTest {
    @Test fun markerStateAndActionAreSpoken() {
        val item = HomeVenue("a", "Sân Hòa Bình", null, null, null, 4.5, 10, 1200.0)
        assertEquals("Sân Hòa Bình, 1,2 km, 4,5 sao, đang chọn", MarkerDescriptions.venue(item, true))
        assertEquals("Sân Hòa Bình, chưa có đánh giá",
            MarkerDescriptions.venue(item.copy(distanceMeters = null, ratingCount = 0), false))
        assertEquals("Cụm 8 sân, chạm hai lần để phóng to", MarkerDescriptions.cluster(8, false))
        assertEquals("Cụm 2 sân, chạm hai lần để xem sân", MarkerDescriptions.cluster(2, true))
    }
}
