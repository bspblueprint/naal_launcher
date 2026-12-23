package com.bspblueprint.naal

import com.bspblueprint.naal.apps.Desk
import com.bspblueprint.naal.apps.Place.Cell
import com.bspblueprint.naal.apps.Place.Dock
import com.bspblueprint.naal.apps.Place.Drawer
import com.bspblueprint.naal.apps.Tile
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
        var d = Desk(eight, listOf(mapOf(0 to "x", 7 to "y"), mapOf(3 to "z"), mapOf(0 to "#1/2x2", 6 to "#2/2x1")))
        repeat(6000) {
            val before = (d.dock + d.pages.flatMap { it.values }).toSet()
            val key = before.random(r)
            Tile.of(key)?.let { t ->
                val next = d.place(if (r.nextBoolean()) t else t.copy(w = 1 + r.nextInt(4), h = 1 + r.nextInt(3)), r.nextInt(d.pages.size + 1), r.nextInt(12), 12) ?: return@repeat
                assertEquals(before.filter { Tile.of(it) == null }.toSet() + next.tiles.map { it.key }, (next.dock + next.pages.flatMap { it.values }).toSet()); assertEquals(2, next.tiles.size)
                d = next
                return@repeat
            }
            val to = if (r.nextInt(3) == 0) Dock(r.nextInt(8)) else Cell(r.nextInt(d.pages.size + 1), r.nextInt(12))
            d = d.move(key, to, 8, 12) ?: return@repeat
            val after = d.dock + d.pages.flatMap { it.values }
            assertEquals(before, after.toSet()); assertEquals(before.size, after.size)
            assertTrue(d.dock.size <= 8 && d.pages.none { it.isEmpty() })
            for ((i, p) in d.pages.withIndex()) assertEquals(d.taken(i).size, p.entries.sumOf { (c, k) -> (Tile.of(k)?.covers(c) ?: listOf(c)).size })
        }
    }

    @Test fun `the layout comes back as it was kept`() {
        val d = Desk(eight, listOf(mapOf(2 to "com.a/.B#0", 9 to "com.c/.D#10"), mapOf(0 to "com.e/.F G#0")))
        assertEquals(d.pages, Desk.pages(d.write()))
        assertEquals(emptyList<Map<Int, String>>(), Desk.pages(""))
        assertEquals(emptyList<Map<Int, String>>(), d.move("com.e/.F G#0", Drawer, 8, 24)!!.without { it.startsWith("com.") }.pages)
    }

    private val clock = Tile(5, 3, 2)

    @Test fun `apps step aside for a widget, and another widget doesn't`() {
        val d = Desk(eight, listOf(mapOf(0 to "x", 5 to "y")))
        val w = d.place(clock, 0, 0, 24)!!
        assertEquals(clock.key, w.pages[0][0]); assertTrue("x" in w && "y" in w); assertEquals(8, w.taken(0).size)
        assertEquals(mapOf(1 to clock.key), Desk().place(clock, 0, 3, 24)!!.pages[0]) // kept inside the page
        assertNull(w.place(Tile(6, 1, 1), 0, 6, 24))
        assertNull(w.move(clock.key, Dock(0), 8, 24))
        assertEquals(mapOf(12 to clock.key), Desk().place(clock, 0, 0, 24)!!.move(clock.key, Cell(0, 12), 8, 24)!!.pages[0])
        val big = w.place(clock.copy(w = 4, h = 3), 0, 0, 24)!!
        assertEquals(listOf(clock.copy(w = 4, h = 3)), big.tiles); assertEquals(14, big.taken(0).size)
        assertEquals(1, w.move("z", Cell(0, 5), 8, 24)!!.tiles.size)
        assertEquals(d.pages[0].values.toSet(), w.move(clock.key, Drawer, 8, 24)!!.pages[0].values.toSet())
    }

    @Test fun `a new widget goes where all of it fits`() {
        assertEquals(mapOf(4 to clock.key, 1 to "x"), Desk(eight, listOf(mapOf(1 to "x"))).room(clock, 0, 24).pages[0])
        assertEquals(clock.key, Desk(eight, listOf((0..23 step 5).associateWith { "p$it" })).room(Tile(5, 3, 2).copy(w = 4), 0, 24).let { it.pages[1][0]!!.replace("4x", "3x") })
        val small = Desk(eight, listOf(mapOf(16 to clock.key, 0 to "x"))).fit(16)
        assertEquals(listOf(clock), small.tiles); assertTrue(small.taken(0).all { it < 16 } && "x" in small)
        assertEquals(Desk.pages(small.write()), small.pages)
    }

    @Test fun `no app is ever lost or doubled a smaller page find a new spot`() {
        val d = Desk(eight, listOf(mapOf(0 to "x", 21 to "y"))).fit(16)
        assertEquals(mapOf(0 to "x", 1 to "y"), d.pages[0])
    }
}
