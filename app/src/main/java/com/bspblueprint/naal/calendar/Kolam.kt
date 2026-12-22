package com.bspblueprint.naal.calendar

import java.time.LocalDate
import kotlin.math.max

/** The design's small random number maker, kept exact so the app and the picture agree. */
internal class Rng(private var s: Int) {
    fun next(): Double {
        s += 0x6D2B79F5
        var t = (s xor (s ushr 15)) * (1 or s)
        t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
        return ((t xor (t ushr 14)).toLong() and 0xffffffffL) / 4294967296.0
    }
}

/** One unbroken line around every dot, a new pattern for each date. The same line is on the ground in the picture. */
object Kolam {
    private const val X = 14
    private const val Y = 16

    /** SVG path data in a 160 x 160 box. */
    fun path(date: LocalDate): String {
        val r = Rng((date.toEpochDay() * 7919).toInt())
        var p: List<IntArray>? = null
        for (k in 0 until 3000) {
            val m = IntArray((X + 1) * (Y + 1))
            val den = .14 + .2 * r.next()
            for (y in 1 until Y) for (x in 1..X / 2) if ((x + y) % 2 != 0 && r.next() < den) {
                val t = if ((x % 2 == 0) == (r.next() < .65)) 1 else 2
                m[y * (X + 1) + x] = t
                m[y * (X + 1) + X - x] = t
            }
            p = trace(m)
            if (p.size == X * Y) break
            p = null
        }
        val q = p ?: trace(IntArray((X + 1) * (Y + 1)))
        fun px(a: IntArray) = a[0] * 10 + 10.0
        fun py(a: IntArray) = a[1] * 10.0
        fun mid(i: Int): String {
            val a = q[i % q.size]
            val b = q[(i + 1) % q.size]
            return "${(px(a) + px(b)) / 2} ${(py(a) + py(b)) / 2}"
        }
        return buildString {
            append("M").append(mid(q.size - 1))
            q.forEachIndexed { i, a -> append("Q${px(a)} ${py(a)} ${mid(i)}") }
        }
    }

    val dots: List<Pair<Float, Float>> = (0 until 8).flatMap { y -> (0 until 7).map { x -> (2 * x + 1) * 10f + 10f to (2 * y + 1) * 10f } }

    private fun trace(m: IntArray): List<IntArray> {
        val p = ArrayList<IntArray>(max(16, X * Y))
        var x = 1
        var y = 0
        var a = 1
        var b = 1
        do {
            p.add(intArrayOf(x, y))
            x += a
            y += b
            if (x == 0 || x == X) a = -a
            else if (y == 0 || y == Y) b = -b
            else when (m[y * (X + 1) + x]) {
                1 -> a = -a
                2 -> b = -b
            }
        } while (!(x == 1 && y == 0) && p.size <= X * Y)
        return p
    }
}
