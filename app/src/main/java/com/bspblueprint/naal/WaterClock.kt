package com.bspblueprint.naal

import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** When to remind about water: from [start] to [end] (minutes of the day), every [every] minutes. The end may be past midnight. */
data class WaterClock(val on: Boolean, val start: Int, val end: Int, val every: Int) {
    private val length: Int get() = if (start == end) 1439 else (end - start + 1440) % 1440

    /** The latest reminder time at or before [now], if the reminders are running then. */
    fun lastDue(now: LocalDateTime): LocalDateTime? {
        if (!on) return null
        for (back in 0L..1L) {
            val open = now.toLocalDate().minusDays(back).atStartOfDay().plusMinutes(start.toLong())
            val m = ChronoUnit.MINUTES.between(open, now)
            // a reminder that falls exactly at the end still gets ten minutes to be seen
            if (!now.isBefore(open) && m <= length + 10) return open.plusMinutes(minOf(m, length.toLong()) / every * every)
        }
        return null
    }

    /** Is a reminder waiting? [answered] is when the last one was answered. Just after an answer, the next one is let go. */
    fun isDue(now: LocalDateTime, answered: LocalDateTime?): Boolean {
        val slot = lastDue(now) ?: return false
        return answered == null || ChronoUnit.MINUTES.between(answered, slot) >= every / 3
    }

    fun next(now: LocalDateTime): LocalDateTime? {
        if (!on) return null
        for (d in -1L..1L) {
            val open = now.toLocalDate().plusDays(d).atStartOfDay().plusMinutes(start.toLong())
            for (k in 0..length step every) open.plusMinutes(k.toLong()).let { if (it.isAfter(now)) return it }
        }
        return null
    }
}
