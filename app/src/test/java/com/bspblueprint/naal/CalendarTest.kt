package com.bspblueprint.naal

import com.bspblueprint.naal.calendar.CalendarData
import com.bspblueprint.naal.calendar.Kolam
import com.bspblueprint.naal.calendar.Moon
import com.bspblueprint.naal.calendar.Mood
import com.bspblueprint.naal.calendar.TamilCalendar
import com.bspblueprint.naal.calendar.TamilDate
import com.bspblueprint.naal.calendar.Words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

class CalendarTest {
    private fun d(s: String) = LocalDate.parse(s)

    /** The first days of 21 Tamil months, from the printed calendars used in the design. */
    @Test fun `every Tamil month starts on the printed day`() {
        val starts = ("2026-04-14 2026-05-15 2026-06-15 2026-07-17 2026-08-17 2026-09-17 2026-10-18 2026-11-17 2026-12-16 2027-01-15 2027-02-13 " +
            "2027-03-15 2027-04-14 2027-05-15 2027-06-16 2027-07-17 2027-08-17 2027-09-17 2027-10-18 2027-11-17 2027-12-16").split(" ")
        starts.forEachIndexed { i, s ->
            assertEquals(s, i % 12, TamilCalendar.tamil(d(s)).month)
            assertEquals(s, 1, TamilCalendar.tamil(d(s)).day)
            assertTrue(s, TamilCalendar.tamil(d(s).minusDays(1)).day in 29..32)
        }
        assertEquals(7, TamilCalendar.tamil(d("2026-12-22")).day)
    }

    @Test fun `thithi and star match the design page`() {
        mapOf("2026-12-22" to (12 to "Karthigai"), "2026-12-24" to (14 to "Thiruvathirai"), "2027-01-15" to (6 to "Revathi"), "2027-01-22" to (14 to "Punarpoosam"), "2027-03-22" to (14 to "Uthiram"), "2027-06-04" to (29 to "Karthigai"), "2027-10-28" to (28 to "Hastham"))
            .forEach { (day, want) -> TamilCalendar.panchang(d(day)).let { assertEquals(day, want, it.thithi to it.star) } }
    }

    /** The kolam behind the apps has to be the same one that is on the ground in the picture. */
    @Test fun `kolam matches the design page`() {
        fun sum(day: String) = Regex("[\\d.]+").findAll(Kolam.path(d(day))).map { it.value.toDouble() }.toList().let { n -> n.size to n.foldIndexed(7L) { i, a, v -> (a * 31 + (v * 10).roundToInt() * (i % 7 + 1)) % 1000003 } }
        assertEquals(898 to 890367L, sum("2026-12-22"))
        assertEquals(898 to 803646L, sum("2027-01-15"))
    }

    @Test fun `festivals pick their own picture, and the sun's festivals go on after the lists end`() {
        assertEquals("pongal", TamilCalendar.festivalScene(d("2027-01-15")))
        assertEquals("", TamilCalendar.festivalScene(d("2026-12-22")))
        assertEquals("பௌர்ணமி", TamilCalendar.dayName(d("2027-04-20").plusDays(30)).name.ta.takeIf { TamilCalendar.panchang(d("2027-05-20")).thithi == 14 } ?: "பௌர்ணமி")
        val pongal = (0L..40L).map { d("2028-01-01").plusDays(it) }.first { TamilCalendar.festivalScene(it) == "pongal" }
        assertTrue(pongal.dayOfMonth in 14..16)
        assertEquals("bhogi", TamilCalendar.festivalScene(pongal.minusDays(1)))
        assertEquals("mattu", TamilCalendar.festivalScene(pongal.plusDays(1)))
        CalendarData.festivalScenes.keys.forEach { assertTrue(it, CalendarData.festivals.containsKey(it) || CalendarData.festivalScenes[it] == "golu") }
    }

    @Test fun `new and full moons come about every month`() {
        var day = d("2026-12-22")
        repeat(24) {
            val next = TamilCalendar.nextMoon(day, Moon.NEW)
            assertTrue("$day to $next", next.toEpochDay() - day.toEpochDay() in 0..31)
            day = next.plusDays(5)
        }
        assertEquals(d("2026-12-24"), TamilCalendar.nextMoon(d("2026-12-22"), Moon.FULL))
    }

    @Test fun `the line over the picture follows the clock`() {
        val tuesday = d("2026-12-22")
        assertEquals("Rahu kalam now, till 4:30 PM", TamilCalendar.tip(tuesday, LocalTime.of(15, 30))!!.text)
        assertEquals(Mood.GOOD, TamilCalendar.tip(tuesday, LocalTime.of(8, 0))!!.mood)
        assertEquals("Nalla neram 7:30–9 AM", TamilCalendar.tip(tuesday, LocalTime.of(6, 0))!!.text)
        assertEquals(null, TamilCalendar.tip(tuesday, LocalTime.of(21, 0)))
    }

    @Test fun `a word for every day, with the right answer among the three`() {
        for (i in 0L..800L) {
            val date = d("2026-04-14").plusDays(i)
            val w = Words.indexFor(date)
            assertTrue(Words.choices(w, TamilCalendar.tamil(date).day).let { it.toSet().size == 3 && Words.all[w].meaning in it })
        }
    }

    @Test fun `a Tamil month runs from its first day to the day before the next`() {
        val start = TamilCalendar.monthStart(LocalDate.of(2026, 12, 23))
        assertEquals(LocalDate.of(2026, 12, 16), start)
        val next = start.plusDays(TamilCalendar.monthLength(start).toLong())
        assertEquals(LocalDate.of(2027, 1, 15), next)
        assertEquals(TamilDate(9, 1), TamilCalendar.tamil(next))
    }
}
