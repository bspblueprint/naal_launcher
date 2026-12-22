package com.bspblueprint.naal.talk

import android.content.Context
import java.time.LocalDate

/** A Thirukkural couplet with its meaning in Tamil (Kalaignar's urai) and English (Drew and Lazarus). */
data class Kural(val number: Int, val line1: String, val line2: String, val tamil: String, val english: String)

class Kurals(lines: Sequence<String>) {
    private val all: List<Kural> = lines.map { it.split("\t") }.filter { it.size == 5 }
        .map { Kural(it[0].toInt(), it[1], it[2], it[3], it[4]) }.toList()
    val size get() = all.size
    fun byNumber(n: Int): Kural? = all.getOrNull(n - 1)

    /** The same couplet all day; a stride with no common factor with 1330 visits every couplet before repeating. */
    fun ofTheDay(date: LocalDate): Kural = all[Math.floorMod(date.toEpochDay() * 367, all.size.toLong()).toInt()]
    fun other(): Kural = all.random()

    companion object {
        fun load(context: Context) = context.assets.open("kural.tsv").bufferedReader().use { Kurals(it.lineSequence().toList().asSequence()) }
    }
}
