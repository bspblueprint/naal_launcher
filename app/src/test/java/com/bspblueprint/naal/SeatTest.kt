package com.bspblueprint.naal

import com.bspblueprint.naal.apps.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class SeatTest {
    @Test fun `he never covers anything`() {
        val r = Random(5)
        repeat(20_000) { turn ->
            val spots = listOf(12, 16, 20, 24).random(r)
            val taken = (0 until spots).filter { r.nextInt(10) < turn % 11 }.toSet()
            val icons = taken.filter { r.nextBoolean() }.toSet()
            val s = Seat.of(taken, icons, spots, turn)
            if (s.kind == Seat.Kind.FOOT) assertEquals(spots, taken.size)
            else {
                assertTrue(s.cell in 0 until spots && s.cell !in taken)
                if (s.kind == Seat.Kind.STAND) assertTrue(s.cell + 4 < spots && s.cell + 4 !in taken)
                if (s.kind == Seat.Kind.ICON) assertTrue(s.cell + 4 in icons)
            }
        }
    }

    @Test fun `he stands on an empty page, and changes places from visit to visit`() {
        assertEquals(Seat.Kind.STAND, Seat.of(emptySet(), emptySet(), 24, 1).kind)
        val row = (8..11).toSet()
        assertTrue((0..9).map { Seat.of(row, row, 24, it) }.toSet().size > 3)
    }

    @Test fun `the licence in the app is the one of the repository`() = assertEquals(File("../LICENSE").readText(), File("src/main/assets/LICENSE.txt").readText())
}
