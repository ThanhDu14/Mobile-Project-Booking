package com.example.booking_app.core.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

/** Khung 1080x2000, nút thu gọn 150px, lề 40px: nút nằm ở x 890..1040, y 1810..1960. */
class AssistantDockPlacementTest {
    private fun lift(
        dockLeft: Int = 890, dockTop: Int = 1810,
        barLeft: Int = 0, barTop: Int = 1760, barRight: Int = 1080,
    ) = AssistantDockPlacement.lift(2000, dockLeft, dockTop, 1040, barLeft, barTop, barRight)

    @Test
    fun `nam tren thanh het be ngang va theo chieu cao cua thanh`() {
        assertEquals(240, lift())
        // Thanh cao thêm khi tóm tắt nhiều khối giờ
        assertEquals(400, lift(barTop = 1600))
    }

    @Test
    fun `nut giua man chi can tranh khi DuBai mo rong toi no`() {
        assertEquals(0, lift(barLeft = 350, barRight = 730, barTop = 1830))
        assertEquals(170, lift(dockLeft = 500, barLeft = 350, barRight = 730, barTop = 1830))
    }

    @Test
    fun `man ngang thap khong day nut ra khoi mep tren`() {
        assertEquals(100, lift(dockTop = 100, barTop = 1700))
        assertEquals(0, lift(dockTop = -5))
    }
}
