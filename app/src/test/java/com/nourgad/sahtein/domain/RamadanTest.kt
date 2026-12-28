package com.nourgad.sahtein.domain

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RamadanTest {
    private fun day(y: Int, m: Int, d: Int) = LocalDate(y, m, d).toEpochDays().toLong()

    @Test fun cairoTimesOnFirstDay() {
        val t = Ramadan.times(day(2027, 2, 8), Ramadan.city("cairo"), 120)
        assertTrue("fajr ${clockLabel(t.fajr)}", abs(t.fajr - (5 * 60 + 13)) <= 3)
        assertTrue("maghrib ${clockLabel(t.maghrib)}", abs(t.maghrib - (17 * 60 + 40)) <= 3)
    }

    @Test fun riyadhTimes() {
        val t = Ramadan.times(day(2027, 2, 8), Ramadan.city("riyadh"), 180)
        assertTrue(abs(t.fajr - (5 * 60 + 12)) <= 3)
        assertTrue(abs(t.maghrib - (17 * 60 + 45)) <= 3)
    }

    @Test fun ramadanCalendar() {
        assertEquals(1, Ramadan.dayOfRamadan(day(2027, 2, 8)))
        assertEquals(30, Ramadan.dayOfRamadan(day(2027, 3, 9)))
        assertNull(Ramadan.dayOfRamadan(day(2027, 3, 10)))
        assertEquals(41L, Ramadan.daysUntil(day(2026, 12, 29)))
        assertEquals(1, Ramadan.dayOfRamadan(day(2028, 1, 28)))
    }

    @Test fun splitAddsUp() {
        assertEquals(1.0, Ramadan.split.sumOf { it.third }, 1e-9)
        assertEquals("05:07", clockLabel(307))
    }
}
