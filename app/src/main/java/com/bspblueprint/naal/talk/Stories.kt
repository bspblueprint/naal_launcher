package com.bspblueprint.naal.talk

import android.content.Context
import java.time.LocalDate

/** Something thatha tells. Each part is shown while he says it. */
data class Story(val ta: String, val en: String, val parts: List<String>)

/** Thatha's short daily thagaval, and the longer stories with a moral. All of them were written for Naal. */
class Stories(text: String) {
    private val all: Map<Char, List<Story>> = text.split(Regex("(?m)^# ")).filter { it.isNotBlank() }.map { one ->
        val lines = one.trim().lines()
        val (kind, ta, en) = lines[0].split(" | ")
        kind[0] to Story(ta, en, lines.drop(1).filter { it.isNotBlank() })
    }.groupBy({ it.first }, { it.second })

    val thagaval get() = all['T'].orEmpty()
    val morals get() = all['S'].orEmpty()

    /** The same one all day, and every one of them before the first comes again. */
    fun thagavalOf(date: LocalDate) = thagaval[Math.floorMod(date.toEpochDay() * 7, thagaval.size.toLong()).toInt()]
    fun moralOf(date: LocalDate) = morals[Math.floorMod(date.toEpochDay() * 3, morals.size.toLong()).toInt()]

    companion object {
        private val stop = Regex("(?<=[.!?]) ")

        /** A part, a sentence at a time, as it was recorded. */
        fun sentences(part: String): List<String> = part.split(stop)

        fun load(context: Context) = Stories(context.assets.open("stories.txt").bufferedReader().use { it.readText() })
    }
}
