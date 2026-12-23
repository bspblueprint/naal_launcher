package com.bspblueprint.naal.apps

/** Where an app can be: under the street on the first page, on one of the pages after it, or only among all apps. */
sealed interface Place {
    data class Dock(val slot: Int) : Place
    /** [page] counts from 0 for the first page after the street. */
    data class Cell(val page: Int, val cell: Int) : Place
    data object Drawer : Place
}

/**
 * Which app is where, as keys. The apps under the street stand in a row without gaps; on the other pages each keeps its own spot.
 * An app is in one place only, and a page with nothing on it goes away. Nothing here changes in place: each step gives a new one.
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

    private fun tidy() = copy(pages = pages.filter { it.isNotEmpty() })
    private fun put(page: Int, cell: Int, key: String) = copy(pages = List(maxOf(pages.size, page + 1)) { p -> pages.getOrElse(p) { emptyMap() }.let { if (p == page) it + (cell to key) else it } })

    /**
     * Moves an app, or brings one from the drawer. An app that is in the way changes places with it, or steps aside to the nearest
     * free spot when the new one comes from the drawer. Null if there is no room.
     */
    fun move(key: String, to: Place, slots: Int, cells: Int): Desk? {
        val from = find(key)
        if (from == to) return this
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
                    there == null -> placed
                    from is Place.Cell -> placed.put(from.page, from.cell, there)
                    from is Place.Dock -> placed.copy(dock = placed.dock.toMutableList().also { it.add(from.slot, there) })
                    else -> (0 until cells).filter { it !in placed.pages[to.page] }.minByOrNull { kotlin.math.abs(it % 4 - to.cell % 4) + 2 * kotlin.math.abs(it / 4 - to.cell / 4) }?.let { placed.put(to.page, it, there) }
                }
            }
            Place.Drawer -> rest
        }?.tidy()
    }

    /** Adds an app wherever there is room first: under the street, on a later page, or on a new page. */
    fun add(key: String, slots: Int, cells: Int): Desk {
        if (key in this) return this
        if (dock.size < slots) return copy(dock = dock + key)
        for (p in 0..pages.size) (0 until cells).firstOrNull { it !in pages.getOrElse(p) { emptyMap() } }?.let { return put(p, it, key) }
        return this
    }

    /** The same, on a screen where a page holds only this many: those that no longer fit move to the next free spots. */
    fun fit(cells: Int): Desk {
        val out = pages.flatMap { p -> p.filterKeys { it >= cells }.toSortedMap().values }
        if (out.isEmpty()) return this
        var d = copy(pages = pages.map { p -> p.filterKeys { it < cells } }).tidy()
        for (k in out) d = d.add(k, 0, cells)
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
