package com.bspblueprint.naal

import com.bspblueprint.naal.apps.Desk
import com.bspblueprint.naal.apps.Place.Cell
import com.bspblueprint.naal.apps.Place.Dock
import com.bspblueprint.naal.apps.Place.Drawer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DeskTest {
    private val eight = ('a'..'h').map { it.toString() }

    @Test fun `an app dropped past the last page makes a new one, and a page left empty goes away`() {
        val d = Desk(eight).move("c", Cell(0, 5), 8, 24)!!
        assertEquals(eight - "c", d.dock)
        assertEquals(listOf(mapOf(5 to "c")), d.pages)
        assertEquals(Desk(listOf("c") + (eight - "c")), d.move("c", Dock(0), 8, 24))
        assertEquals(listOf(mapOf(3 to "c")), d.move("c", Cell(1, 3), 8, 24)!!.pages)
    }

    @Test fun `apps in the way change places or step aside`() {
        val d = Desk(eight, listOf(mapOf(0 to "x", 1 to "y")))
        assertEquals(mapOf(0 to "y", 1 to "x"), d.move("x", Cell(0, 1), 8, 24)!!.pages[0])
        val full = d.move("x", Dock(2), 8, 24)!!
        assertEquals("x", full.dock[2]); assertEquals("c", full.pages[0][0]); assertEquals(8, full.dock.size)
        val swapped = d.move("b", Cell(0, 0), 8, 24)!!
        assertEquals("x", swapped.dock[1]); assertEquals("b", swapped.pages[0][0])
        val new = d.move("z", Cell(0, 0), 8, 24)!!
        assertEquals("z", new.pages[0][0]); assertTrue("x" in new); assertEquals(3, new.pages[0].size)
        assertNull(d.move("z", Dock(0), 8, 24))
        assertNull(Desk(eight, listOf((0..3).associateWith { "p$it" })).move("z", Cell(0, 0), 8, 4))
    }

    @Test fun `adding finds room by itself`() {
        assertEquals(Dock(1), Desk(listOf("a")).add("z", 8, 24).find("z"))
        assertEquals(Cell(0, 1), Desk(eight, listOf(mapOf(0 to "x"))).add("z", 8, 24).find("z"))
        assertEquals(Cell(1, 0), Desk(eight, listOf((0..3).associateWith { "p$it" })).add("z", 8, 4).find("z"))
    }

    @Test fun `no app is ever lost or doubled, whatever is moved where`() {
        val r = Random(7)
        var d = Desk(eight, listOf(mapOf(0 to "x", 7 to "y"), mapOf(3 to "z")))
        repeat(4000) {
            val before = (d.dock + d.pages.flatMap { it.values }).toSet()
            val key = before.random(r)
            val to = if (r.nextInt(3) == 0) Dock(r.nextInt(8)) else Cell(r.nextInt(d.pages.size + 1), r.nextInt(12))
            d = d.move(key, to, 8, 12)!!
            val after = d.dock + d.pages.flatMap { it.values }
            assertEquals(before, after.toSet()); assertEquals(before.size, after.size)
            assertTrue(d.dock.size <= 8 && d.pages.none { it.isEmpty() })
        }
    }

    @Test fun `the layout comes back as it was kept`() {
        val d = Desk(eight, listOf(mapOf(2 to "com.a/.B#0", 9 to "com.c/.D#10"), mapOf(0 to "com.e/.F G#0")))
        assertEquals(d.pages, Desk.pages(d.write()))
        assertEquals(emptyList<Map<Int, String>>(), Desk.pages(""))
        assertEquals(emptyList<Map<Int, String>>(), d.move("com.e/.F G#0", Drawer, 8, 24)!!.without { it.startsWith("com.") }.pages)
    }

    @Test fun `apps that no longer fit a smaller page find a new spot`() {
        val d = Desk(eight, listOf(mapOf(0 to "x", 21 to "y"))).fit(16)
        assertEquals(mapOf(0 to "x", 1 to "y"), d.pages[0])
    }
}
