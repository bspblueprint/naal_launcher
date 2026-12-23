package com.bspblueprint.naal.apps

/** Where an app can be: under the street on the first page, on one of the pages after it, or only among all apps. */
sealed interface Place {
    data class Dock(val slot: Int) : Place
    /** [page] counts from 0 for the first page after the street. */
    data class Cell(val page: Int, val cell: Int) : Place
    data object Drawer : Place
}

/** A widget on a page of apps: Android's number for it, and how many spots it covers. Its spot is the top left one. */
data class Tile(val id: Int, val w: Int, val h: Int) {
    /** Kept among the apps' keys, which never start like this. */
    val key get() = "#$id/${w}x$h"

    fun covers(cell: Int): List<Int> = (0 until h).flatMap { y -> (0 until w).map { x -> cell + y * 4 + x } }

    companion object {
        private val shape = Regex("#(\\d+)/(\\d)x(\\d)")
        fun of(key: String): Tile? = if (!key.startsWith("#")) null else shape.matchEntire(key)?.destructured?.let { (id, w, h) -> Tile(id.toInt(), w.toInt(), h.toInt()) }
    }
}

/**
 * Which app is where, as keys. The apps under the street stand in a row without gaps; on the other pages each keeps its own spot.
 * Widgets stand on the pages among them, and cover more than one spot. An app is in one place only, and a page with nothing on it goes away. Nothing here changes in place: each step gives a new one.
 */
data class Desk(val dock: List<String> = emptyList(), val pages: List<Map<Int, String>> = emptyList()) {
    operator fun contains(key: String) = find(key) != null

    fun find(key: String): Place? {
        dock.indexOf(key).let { if (it >= 0) return Place.Dock(it) }
        pages.forEachIndexed { p, page -> page.entries.firstOrNull { it.value == key }?.let { return Place.Cell(p, it.key) } }
        return null
    }

    fun without(key: String) = Desk(dock - key, pages.map { p -> p.filterValues { it != key } }).tidy()
    fun without(gone: (String) -> Boolean) = Desk(dock.filterNot(gone), pages.map { p -> p.filterValues { !gone(it) } }).tidy()

    /** All widgets on the pages. */
    val tiles: List<Tile> get() = pages.flatMap { p -> p.values.mapNotNull(Tile::of) }

    /** The spots of a page that something stands on. */
    fun taken(page: Int): Set<Int> = pages.getOrNull(page).orEmpty().flatMap { (cell, key) -> Tile.of(key)?.covers(cell) ?: listOf(cell) }.toSet()

    /** The free spot nearest to this one. */
    private fun near(page: Int, cell: Int, cells: Int): Int? {
        val taken = taken(page)
        return (0 until cells).filter { it !in taken }.minByOrNull { kotlin.math.abs(it % 4 - cell % 4) + 2 * kotlin.math.abs(it / 4 - cell / 4) }
    }

    /** Puts a widget there, new, moved or with another size. Apps in its way step aside. Null if they can't, or if another widget is there. */
    fun place(tile: Tile, page: Int, cell: Int, cells: Int): Desk? {
        val rows = cells / 4
        val t = tile.copy(w = tile.w.coerceIn(1, 4), h = tile.h.coerceIn(1, rows))
        val at = minOf(cell / 4, rows - t.h) * 4 + minOf(cell % 4, 4 - t.w)
        val rest = Desk(dock, pages.map { p -> p.filterValues { Tile.of(it)?.id != tile.id } })
        val mine = t.covers(at).toSet()
        val under = rest.pages.getOrNull(page).orEmpty().filter { (c, k) -> (Tile.of(k)?.covers(c) ?: listOf(c)).any { it in mine } }
        if (under.values.any { Tile.of(it) != null }) return null
        var d = Desk(dock, rest.pages.mapIndexed { p, all -> if (p == page) all - under.keys else all }).put(page, at, t.key)
        for ((c, k) in under) d = d.put(page, d.near(page, c, cells) ?: return null, k)
        return d.tidy()
    }

    /** Puts a widget where there is room for all of it, on this page or a later one. */
    fun room(tile: Tile, page: Int, cells: Int): Desk {
        val t = tile.copy(w = tile.w.coerceIn(1, 4), h = tile.h.coerceIn(1, cells / 4))
        for (p in page.coerceIn(0, pages.size)..pages.size) {
            val taken = taken(p)
            (0 until cells).firstOrNull { it % 4 + t.w <= 4 && it / 4 + t.h <= cells / 4 && t.covers(it).none { c -> c in taken } }?.let { return place(t, p, it, cells) ?: this }
        }
        return this
    }

    private fun tidy() = copy(pages = pages.filter { it.isNotEmpty() })
    private fun put(page: Int, cell: Int, key: String) = copy(pages = List(maxOf(pages.size, page + 1)) { p -> pages.getOrElse(p) { emptyMap() }.let { if (p == page) it + (cell to key) else it } })

    /**
     * Moves an app, or brings one from the drawer. An app that is in the way changes places with it, or steps aside to the nearest
     * free spot when the new one comes from the drawer. Null if there is no room.
     */
    fun move(key: String, to: Place, slots: Int, cells: Int): Desk? {
        val from = find(key)
        if (from == to) return this
        Tile.of(key)?.let { t -> return when (to) { is Place.Cell -> place(t, to.page, to.cell, cells); Place.Drawer -> without(key); is Place.Dock -> null } }
        val rest = Desk(dock - key, pages.map { p -> p.filterValues { it != key } })
        return when (to) {
            is Place.Dock -> {
                val full = rest.dock.size >= slots && from !is Place.Dock
                val at = to.slot.coerceIn(0, rest.dock.size)
                when {
                    !full -> rest.copy(dock = rest.dock.take(at) + key + rest.dock.drop(at))
                    from is Place.Cell -> {
                        val slot = to.slot.coerceIn(0, slots - 1)
                        rest.copy(dock = rest.dock.toMutableList().also { it[slot] = key }).put(from.page, from.cell, rest.dock[slot])
                    }
                    else -> null
                }
            }
            is Place.Cell -> {
                val there = rest.pages.getOrNull(to.page)?.get(to.cell)
                val placed = rest.put(to.page, to.cell, key)
                when {
                    // a widget stays, and the app goes beside it
                    there == null && to.cell !in rest.taken(to.page) -> placed
                    there == null || Tile.of(there) != null -> rest.near(to.page, to.cell, cells)?.let { rest.put(to.page, it, key) }
                    from is Place.Cell -> placed.put(from.page, from.cell, there)
                    from is Place.Dock -> placed.copy(dock = placed.dock.toMutableList().also { it.add(from.slot, there) })
                    else -> placed.near(to.page, to.cell, cells)?.let { placed.put(to.page, it, there) }
                }
            }
            Place.Drawer -> rest
        }?.tidy()
    }

    /** Adds an app wherever there is room first: under the street, on a later page, or on a new page. */
    fun add(key: String, slots: Int, cells: Int): Desk {
        if (key in this) return this
        if (dock.size < slots) return copy(dock = dock + key)
        for (p in 0..pages.size) taken(p).let { taken -> (0 until cells).firstOrNull { it !in taken } }?.let { return put(p, it, key) }
        return this
    }

    /** The same, on a screen where a page holds only this many: those that no longer fit move to the next free spots. */
    fun fit(cells: Int): Desk {
        fun over(cell: Int, key: String) = (Tile.of(key)?.covers(cell) ?: listOf(cell)).any { it >= cells }
        val out = pages.flatMapIndexed { p, page -> page.toSortedMap().filter { over(it.key, it.value) }.map { p to it.value } }
        if (out.isEmpty()) return this
        var d = copy(pages = pages.map { p -> p.filterNot { over(it.key, it.value) } }).tidy()
        for ((p, k) in out) Tile.of(k)?.let { d = d.room(it, p, cells) }
        for ((_, k) in out) if (Tile.of(k) == null) d = d.add(k, 0, cells)
        d = d.tidy()
        return d
    }

    fun write(): String = pages.flatMapIndexed { p, page -> page.toSortedMap().map { "$p ${it.key} ${it.value}" } }.joinToString("\n")

    companion object {
        fun pages(text: String): List<Map<Int, String>> {
            val all = text.split("\n").mapNotNull { l -> l.split(" ", limit = 3).takeIf { it.size == 3 }?.let { (p, c, k) -> Triple(p.toIntOrNull() ?: return@let null, c.toIntOrNull() ?: return@let null, k) } }
            return List((all.maxOfOrNull { it.first } ?: -1) + 1) { p -> all.filter { it.first == p }.associate { it.second to it.third } }.filter { it.isNotEmpty() }
        }
    }
}
