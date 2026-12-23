package com.bspblueprint.naal

import com.bspblueprint.naal.calendar.TamilCalendar
import com.bspblueprint.naal.lock.LockPicture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class LockTest {
    @Test fun `the lock screen picture is never out of date`() {
        var t = LocalDateTime.of(2026, 12, 31, 0, 0)
        while (t.year < 2027 || t.dayOfYear < 3) {
            val next = LockPicture.nextChange(t)
            assertTrue(next > t)
            // nothing changes until then, and something does then
            fun seen(x: LocalDateTime) = x.toLocalDate() to TamilCalendar.part(x.hour)
            assertEquals(seen(t), seen(next.minusMinutes(1)))
            assertTrue(seen(next) != seen(t))
            t = t.plusMinutes(37)
        }
    }
}
