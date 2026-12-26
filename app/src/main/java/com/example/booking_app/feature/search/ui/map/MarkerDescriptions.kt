package com.example.booking_app.feature.search.ui.map

import com.example.booking_app.core.location.DistanceFormatter
import com.example.booking_app.feature.search.domain.model.HomeVenue
import java.util.Locale

internal object MarkerDescriptions {
    fun venue(item: HomeVenue, selected: Boolean): String = listOfNotNull(
        item.name,
        item.distanceMeters?.let(DistanceFormatter::format),
        if (item.ratingCount == 0) "chưa có đánh giá"
        else String.format(Locale.ROOT, "%.1f sao", item.ratingAvg).replace('.', ','),
        "đang chọn".takeIf { selected },
    ).joinToString(", ")

    fun cluster(count: Int, maximumZoom: Boolean) = "Cụm $count sân, " +
        if (maximumZoom) "chạm hai lần để xem sân" else "chạm hai lần để phóng to"
}
