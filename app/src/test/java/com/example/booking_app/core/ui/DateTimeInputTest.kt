package com.example.booking_app.core.ui

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DateTimeInputTest {
    @Test fun validatesCalendarDatesAndStrict24HourTime() {
        assertEquals(LocalDate.of(2028, 2, 29), FormDateTime.date("29/02/2028"))
        assertNull(FormDateTime.date("29/02/2026"))
        assertNull(FormDateTime.date("31/04/2026"))
        assertNull(FormDateTime.date("2026-11-30"))
        assertEquals(LocalTime.of(8, 30), FormDateTime.time("08:30"))
        assertNull(FormDateTime.time("24:00"))
        assertNull(FormDateTime.time("08:60"))
    }

    @Test fun voucherLocalTimeKeepsTheBackendInstant() {
        val instant = Instant.parse("2026-11-29T17:30:00Z")
        val local = instant.atZone(FormDateTime.vietnamZone)
        val date = FormDateTime.date(local.format(FormDateTime.dateFormat))!!
        val time = FormDateTime.time(local.format(FormDateTime.timeFormat))!!
        assertEquals("30/11/2026", date.format(FormDateTime.dateFormat))
        assertEquals("00:30", time.format(FormDateTime.timeFormat))
        assertEquals(instant, date.atTime(time).atZone(FormDateTime.vietnamZone).toInstant())
    }
}
