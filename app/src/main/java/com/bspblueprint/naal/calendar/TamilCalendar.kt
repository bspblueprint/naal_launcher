package com.bspblueprint.naal.calendar

import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/** A day in the Tamil solar calendar. [month] 0 is Chithirai, 11 is Panguni. */
data class TamilDate(val month: Int, val day: Int)

/** Thithi and star at sunrise in Chennai. [thithi] 0-29: 14 is Pournami, 29 is Amavasai. */
data class Panchang(val thithi: Int, val star: String) {
    val thithiName: Names get() = CalendarData.thithi[if (thithi == 29) 15 else thithi % 15]
}

/** A stretch of the day, in hours: 7.5 is 7:30 AM. */
data class Span(val from: Double, val to: Double) {
    operator fun contains(h: Double) = h >= from && h < to
    val text: String
        get() = if (ap(from) == ap(to)) "${hm(from)}–${hm(to)} ${ap(to)}" else "${hm(from)} ${ap(from)}–${hm(to)} ${ap(to)}"
}

fun hm(h: Double): String {
    val hour = floor(h).toInt()
    val min = ((h - hour) * 60).roundToInt()
    return "${if (hour % 12 == 0) 12 else hour % 12}" + if (min > 0) ":%02d".format(min) else ""
}

fun ap(h: Double) = if (h < 12) "AM" else "PM"

/** The printed weekday tables of Tamil daily calendars, which take sunrise as 6 AM. */
data class DayTimes(val rahu: Span, val yama: Span, val kuligai: Span, val nalla: List<Span>)

/** What the card says about the day, and the small badges on its number. */
data class DayName(val name: Names, val moon: Moon? = null)
enum class Moon { FULL, NEW }

/** The one line that matters right now, over the picture. */
data class Tip(val text: String, val mood: Mood)
enum class Mood { PLAIN, GOOD, WARN }

object TamilCalendar {
    private fun sn(deg: Double) = sin(deg * PI / 180)
    private fun turn(deg: Double) = ((deg % 360) + 360) % 360

    private class Sky(val sun: Double, val moon: Double, val ayanamsa: Double)

    /** Longitudes of the sun and the moon, and the Lahiri ayanamsa. */
    private fun sky(ms: Double): Sky {
        val t = (ms / 864e5 + 2440587.5 - 2451545) / 36525
        val d = t * 36525
        val g = 357.528 + .9856003 * d
        val sun = 280.460 + .9856474 * d + 1.915 * sn(g) + .020 * sn(2 * g)
        val l = 218.3164477 + 481267.88123421 * t
        val dd = 297.8501921 + 445267.1114034 * t
        val m = 357.5291092 + 35999.0502909 * t
        val mp = 134.9633964 + 477198.8675055 * t
        val f = 93.272095 + 483202.0175233 * t
        val moon = l + 6.289 * sn(mp) + 1.274 * sn(2 * dd - mp) + .658 * sn(2 * dd) + .214 * sn(2 * mp) - .186 * sn(m) -
            .114 * sn(2 * f) + .059 * sn(2 * dd - 2 * mp) + .057 * sn(2 * dd - m - mp) + .053 * sn(2 * dd + mp) +
            .046 * sn(2 * dd - m) + .041 * sn(mp - m) - .035 * sn(dd) - .031 * sn(m + mp) - .015 * sn(2 * f - 2 * dd) +
            .011 * sn(mp - 4 * dd)
        return Sky(turn(sun), turn(moon), 23.853 + t * 1.397)
    }

    /** The sign the sun is in at sunset. A Tamil month begins on the day the sun enters its sign before sunset. */
    private fun sign(epochDay: Long): Int {
        val s = sky(epochDay * 864e5 + 12.5 * 36e5)
        return floor(turn(s.sun - s.ayanamsa) / 30).toInt()
    }

    fun tamil(date: LocalDate): TamilDate {
        val day = date.toEpochDay()
        val month = sign(day)
        var n = 1
        while (n < 33 && sign(day - n) == month) n++
        return TamilDate(month, n)
    }

    fun monthStart(date: LocalDate): LocalDate = date.minusDays(tamil(date).day - 1L)

    /** 29 to 32 days. */
    fun monthLength(start: LocalDate): Int {
        val month = tamil(start).month
        return (28..33).first { tamil(start.plusDays(it.toLong())).month != month }
    }

    fun monthName(month: Int) = CalendarData.months[month]
    fun weekday(date: LocalDate) = CalendarData.weekdays[date.dayOfWeek.value % 7]

    private val fullDays = listOf("ஞாயிற்றுக்கிழமை", "திங்கட்கிழமை", "செவ்வாய்க்கிழமை", "புதன்கிழமை", "வியாழக்கிழமை", "வெள்ளிக்கிழமை", "சனிக்கிழமை")
    fun weekdayLong(date: LocalDate) = fullDays[date.dayOfWeek.value % 7]

    /** Sunrise in Chennai is near 6:15 IST, which is 00:45 UTC. */
    fun panchang(date: LocalDate): Panchang {
        val s = sky(date.toEpochDay() * 864e5 + .75 * 36e5)
        return Panchang(
            floor(turn(s.moon - s.sun) / 12).toInt(),
            CalendarData.stars[floor(turn(s.moon - s.ayanamsa) / (360.0 / 27)).toInt()],
        )
    }

    private val times = listOf(
        DayTimes(Span(16.5, 18.0), Span(12.0, 13.5), Span(15.0, 16.5), listOf(Span(7.5, 9.0), Span(15.5, 16.5))),
        DayTimes(Span(7.5, 9.0), Span(10.5, 12.0), Span(13.5, 15.0), listOf(Span(6.5, 7.5), Span(16.5, 18.0))),
        DayTimes(Span(15.0, 16.5), Span(9.0, 10.5), Span(12.0, 13.5), listOf(Span(7.5, 9.0), Span(16.5, 18.0))),
        DayTimes(Span(12.0, 13.5), Span(7.5, 9.0), Span(10.5, 12.0), listOf(Span(9.0, 10.5), Span(16.5, 18.0))),
        DayTimes(Span(13.5, 15.0), Span(6.0, 7.5), Span(9.0, 10.5), listOf(Span(9.0, 10.5), Span(16.5, 18.0))),
        DayTimes(Span(10.5, 12.0), Span(15.0, 16.5), Span(7.5, 9.0), listOf(Span(9.0, 10.5), Span(16.5, 18.0))),
        DayTimes(Span(9.0, 10.5), Span(13.5, 15.0), Span(6.0, 7.5), listOf(Span(7.5, 9.0), Span(16.5, 18.0))),
    )

    fun dayTimes(date: LocalDate) = times[date.dayOfWeek.value % 7]

    /** The festival on this day. After 2027 only the ones that follow the sun can be worked out. */
    fun festival(date: LocalDate): Names? {
        CalendarData.festivals[date.toString()]?.let { return it }
        if (festivalScene(date) == "golu") return Names("நவராத்திரி", "Navaratri")
        return if (date.year > 2027) solarFestival(date)?.first else null
    }

    /** Which festival picture to draw, or "" for an ordinary day. */
    fun festivalScene(date: LocalDate): String =
        CalendarData.festivalScenes[date.toString()] ?: (if (date.year > 2027) solarFestival(date)?.second else null) ?: ""

    private fun solarFestival(date: LocalDate): Pair<Names, String>? {
        val k = tamil(date)
        return when {
            k.month == 0 && k.day == 1 -> Names("தமிழ்ப் புத்தாண்டு", "New Year") to "newyear"
            k.month == 3 && k.day == 18 -> Names("ஆடிப்பெருக்கு", "Aadi Perukku") to "perukku"
            k.month == 8 && tamil(date.plusDays(1)).month == 9 -> Names("போகி", "Bhogi") to "bhogi"
            k.month == 9 && k.day == 1 -> Names("தைப்பொங்கல்", "Thai Pongal") to "pongal"
            k.month == 9 && k.day == 2 -> Names("மாட்டுப் பொங்கல்", "Mattu Pongal") to "mattu"
            k.month == 9 && k.day == 3 -> Names("காணும் பொங்கல்", "Kaanum") to "kaanum"
            else -> null
        }
    }

    /** Is it raining in the picture? Most days of Aippasi, some of Purattasi and Karthigai, never on a festival. */
    fun isWet(date: LocalDate): Boolean {
        if (festivalScene(date).isNotEmpty()) return false
        val v = Rng((date.toEpochDay() * 31).toInt()).next()
        return when (tamil(date).month) { 6 -> v < .75; 5 -> v < .3; 7 -> v < .2; else -> false }
    }

    fun isMuhurtham(date: LocalDate) = date.toString() in CalendarData.muhurtham

    private fun moonDay(p: Panchang): DayName? = when {
        p.thithi == 14 -> DayName(Names("பௌர்ணமி", "Full moon"), Moon.FULL)
        p.thithi == 29 -> DayName(Names("அமாவாசை", "New moon"), Moon.NEW)
        p.thithi % 15 == 10 -> DayName(Names("ஏகாதசி", "Ekadasi"))
        p.thithi % 15 == 5 -> DayName(Names("சஷ்டி", "Sashti"))
        p.thithi % 15 == 12 -> DayName(Names("பிரதோஷம்", "Pradosham"))
        else -> null
    }

    /** What to call the day: its festival, else muhurtham, else the moon, else the season. */
    fun dayName(date: LocalDate): DayName {
        val k = tamil(date)
        val moon = moonDay(panchang(date))
        val name = festival(date)
            ?: (if (isMuhurtham(date)) Names("முகூர்த்த நாள்", "Muhurtham day") else null)
            ?: moon?.name
            ?: (if (k.month == 5 && date.dayOfWeek.value == 6) Names("புரட்டாசி சனிக்கிழமை", "") else null)
            ?: CalendarData.seasons[k.month / 2]
        return DayName(name, moon?.moon)
    }

    /** The first day from [from] on whose moon is new (or full), allowing for a thithi that never sees a sunrise. */
    fun nextMoon(from: LocalDate, moon: Moon): LocalDate {
        val want = if (moon == Moon.NEW) 29 else 14
        for (i in 0L..40L) {
            val d = from.plusDays(i)
            val x = panchang(d).thithi
            if (x == want) return d
            if (x == want - 1 && panchang(d.plusDays(1)).thithi == (want + 1) % 30) return d
        }
        return from
    }

    /** The six parts of the day used by the picture: 0 before dawn, 1 morning, 2 midday, 3 afternoon, 4 evening, 5 midnight. */
    fun part(hour: Int) = when {
        hour < 2 || hour >= 22 -> 5
        hour < 6 -> 0
        hour < 10 -> 1
        hour < 14 -> 2
        hour < 18 -> 3
        else -> 4
    }

    fun tip(date: LocalDate, now: LocalTime?): Tip? {
        val t = dayTimes(date)
        if (now == null) return Tip("Nalla neram " + t.nalla.joinToString { it.text }, Mood.PLAIN)
        val h = now.hour + now.minute / 60.0
        fun till(s: Span) = "till ${hm(s.to)} ${ap(s.to)}"
        if (h in t.rahu) return Tip("Rahu kalam now, ${till(t.rahu)}", Mood.WARN)
        if (h in t.yama) return Tip("Yamagandam now, ${till(t.yama)}", Mood.WARN)
        if (h in t.kuligai) return Tip("Kuligai now, ${till(t.kuligai)}", Mood.PLAIN)
        t.nalla.find { h in it }?.let { return Tip("Nalla neram now, ${till(it)}", Mood.GOOD) }
        t.nalla.find { it.from > h }?.let { return Tip("Nalla neram ${it.text}", Mood.PLAIN) }
        if (t.rahu.from > h) return Tip("Rahu kalam ${t.rahu.text}", Mood.PLAIN)
        return null
    }
}
