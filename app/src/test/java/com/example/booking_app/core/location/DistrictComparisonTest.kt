package com.example.booking_app.core.location

import com.example.booking_app.core.catalog.District
import org.junit.Assert.assertEquals
import org.junit.Test

class DistrictComparisonTest {
    private val catalogue = listOf(
        District("q1", "Quận 1", 1, true),
        District("binh-thanh", "Bình Thạnh", 2, true),
        District("thu-duc", "TP. Thủ Đức", 3, false, aliases = listOf("Tên cũ trong danh mục")),
    )

    @Test fun differentSpellingsAndCodesMatchTheSameCatalogueEntry() {
        assertEquals(DistrictComparison.Match("Quận 1"), compareDistrict("q1", catalogue, listOf("District 01")))
        assertEquals(DistrictComparison.Match("Quận 1"), compareDistrict("q1", catalogue, listOf("q1")))
        assertEquals(DistrictComparison.Match("Bình Thạnh"), compareDistrict("binh-thanh", catalogue, listOf("Quan Binh Thanh")))
    }

    @Test fun reportsMismatchButKeepsLegacyIdsAndUnknownNames() {
        assertEquals(DistrictComparison.Mismatch("Quận 1", "Bình Thạnh"),
            compareDistrict("q1", catalogue, listOf("Quận Bình Thạnh")))
        assertEquals(DistrictComparison.Match("TP. Thủ Đức"),
            compareDistrict("thu-duc", catalogue, listOf("Tên cũ trong danh mục")))
        assertEquals(DistrictComparison.Unavailable("Phường chưa có trong danh mục"),
            compareDistrict("q1", catalogue, listOf("Phường chưa có trong danh mục")))
    }
}
