package com.bspblueprint.naal.apps

/**
 * Where the boy goes on a page of apps. He stands in two free spots over each other, sits on top of an app whose spot above is
 * free, sits in a single free spot, or, on a full page, sits at the bottom next to the month's name. He never covers an app.
 */
data class Seat(val kind: Kind, val cell: Int = 0) {
    enum class Kind { STAND, ICON, FREE, FOOT }

    companion object {
        /** [taken] are the spots with something in them and [icons] those with an app. Another [turn] picks another seat. */
        fun of(taken: Set<Int>, icons: Set<Int>, spots: Int, turn: Int): Seat {
            val free = (0 until spots).filter { it !in taken }
            val stands = free.filter { it + 4 < spots && it + 4 !in taken }
            val tops = free.filter { it + 4 in icons }
            fun pick(from: List<Int>): Int { val low = from.maxOf { it / 4 }; return from.filter { it / 4 >= low - 1 }.let { it[Math.floorMod(turn * 3 + 2, it.size)] } }
            return when {
                // on an empty page he keeps to the sides, since the words are in the middle
                taken.isEmpty() -> Seat(Kind.STAND, spots - 8 + if (turn % 2 == 0) 3 else 0)
                tops.isNotEmpty() && (turn % 2 == 0 || stands.isEmpty()) -> Seat(Kind.ICON, pick(tops))
                stands.isNotEmpty() -> Seat(Kind.STAND, stands.maxOf { it / 4 }.let { low -> stands.filter { it / 4 == low } }.let { it[Math.floorMod(turn * 3 + 2, it.size)] })
                free.isNotEmpty() -> Seat(Kind.FREE, pick(free))
                else -> Seat(Kind.FOOT)
            }
        }
    }
}
