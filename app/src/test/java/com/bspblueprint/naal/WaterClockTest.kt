package com.bspblueprint.naal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class WaterClockTest {
    private fun at(t: String) = LocalDateTime.parse("2026-12-22T$t")
    private val day = WaterClock(true, 6 * 60, 21 * 60, 60)

    @Test fun `reminds on the hour, inside the chosen times`() {
        assertEquals(at("10:00"), day.lastDue(at("10:40")))
        assertNull(day.lastDue(at("05:59")))
        assertEquals(at("21:00"), day.lastDue(at("21:05")))
        assertNull(day.lastDue(at("21:30")))
        assertEquals(at("11:00"), day.next(at("10:40")))
        assertEquals(at("06:00").plusDays(1), day.next(at("21:00")))
    }

    @Test fun `one answer is enough until the next time`() {
        assertTrue(day.isDue(at("10:40"), at("09:02")))
        assertFalse(day.isDue(at("10:41"), at("10:40")))
        // answered at 10:55, so 11:00 is let go and he asks again at 12:00
        assertFalse(day.isDue(at("11:05"), at("10:55")))
        assertTrue(day.isDue(at("12:00"), at("10:55")))
        assertTrue(day.isDue(at("12:00"), null))
    }

    @Test fun `times past midnight work`() {
        val night = WaterClock(true, 22 * 60, 2 * 60, 90)
        assertEquals(at("22:00"), night.lastDue(at("23:00")))
        assertEquals(at("01:00"), night.lastDue(at("01:30")))
        assertNull(night.lastDue(at("03:00")))
        assertEquals(at("22:00"), night.next(at("12:00")))
    }

    @Test fun `off means off`() {
        val off = day.copy(on = false)
        assertFalse(off.isDue(at("10:00"), null))
        assertNull(off.next(at("10:00")))
    }
}
