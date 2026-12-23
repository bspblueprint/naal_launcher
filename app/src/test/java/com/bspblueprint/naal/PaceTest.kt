package com.bspblueprint.naal

import com.bspblueprint.naal.apps.TamilNames
import com.bspblueprint.naal.stage.Pace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaceTest {
    /** Plays 30 pictures on a phone that needs [cost] ms for each; gives back the pictures shown and the time taken. */
    private fun play(cost: Long): Pair<List<Int>, Long> {
        val pace = Pace(30, 30)
        val shown = mutableListOf<Int>()
        var ms = 0L
        var i: Int? = 0
        while (i != null) {
            shown += i
            ms += cost
            val next = pace.next(i, ms)
            ms += pace.wait(next ?: 30, ms)
            i = next
        }
        return shown to ms
    }

    @Test fun `a fast phone shows every picture in one second`() {
        val (shown, ms) = play(4)
        assertEquals((0..29).toList(), shown)
        assertTrue("$ms", ms in 990..1010)
    }

    @Test fun `a slow phone leaves pictures out but takes the same time`() {
        val (shown, ms) = play(110)
        assertTrue("${shown.size}", shown.size in 8..12)
        assertEquals(29, shown.last())
        assertTrue("$ms", ms in 990..1250)
    }

    @Test fun `one picture is over at once`() = assertNull(Pace(1, 30).next(0, 0))

    @Test fun `apps have Tamil names whatever the letters`() {
        assertEquals("கடிகாரம்", TamilNames.of("Clock", "x"))
        assertEquals("ஆப் சந்தை", TamilNames.of(" App  Market ", "x"))
        assertEquals("போன் நகல்", TamilNames.of("Clone Phone", "x"))
        assertNull(TamilNames.of("Something else", "x"))
    }
}
