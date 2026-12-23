package com.bspblueprint.naal.talk

import kotlin.math.sqrt

/**
 * When one spoken line can really be heard. The speech engine hands over the sound before it is played, so this marks each
 * 40 ms of it as speech or silence and then follows the clock. Without it a mouth would move while the engine is still
 * getting ready, and in the silence at the start and end of a line. Times are in milliseconds on any one clock.
 */
class Sound {
    private var perWindow = 0
    private val loud = ArrayList<Boolean>()
    private var top = 0.0
    private var sum = 0.0
    private var samples = 0
    private var low: Int? = null
    private var unknown = false
    private var start: Long? = null

    /** The sound that will follow: 16-bit samples, or something this class can't read. */
    @Synchronized fun format(rate: Int, channels: Int, sixteenBit: Boolean) {
        perWindow = rate * channels * WINDOW / 1000
        unknown = !sixteenBit || perWindow <= 0
    }

    @Synchronized fun add(bytes: ByteArray) {
        if (unknown || perWindow == 0) return
        for (b in bytes) {
            val first = low
            if (first == null) { low = b.toInt() and 0xff; continue }
            low = null
            val v = ((b.toInt() shl 8) or first).toDouble()
            sum += v * v
            if (++samples == perWindow) {
                val level = sqrt(sum / samples)
                top = maxOf(top, level)
                loud += level > maxOf(QUIETEST, top * .1)
                sum = 0.0; samples = 0
            }
        }
    }

    /** The phone began to play the line. */
    @Synchronized fun started(now: Long) { if (start == null) start = now + DELAY }

    /** True while the line can be heard at [now]. A gap shorter than a fifth of a second is part of talking. */
    @Synchronized fun heard(now: Long): Boolean {
        val from = start ?: return false
        if (now < from) return false
        if (unknown || perWindow == 0) return true
        val i = ((now - from) / WINDOW).toInt()
        // nothing more to play yet: the line goes on from here when more sound comes
        if (i >= loud.size) { start = now - loud.size * WINDOW.toLong(); return false }
        if (loud[i]) return true
        val before = (1..GAP).firstOrNull { loud.getOrNull(i - it) == true } ?: return false
        val after = (1..GAP).firstOrNull { loud.getOrNull(i + it) == true } ?: return false
        return before + after <= GAP
    }

    private companion object {
        const val WINDOW = 40
        const val GAP = 5
        /** From the start of a line to the speaker. A mouth that is a little late looks right; one that is early doesn't. */
        const val DELAY = 120L
        const val QUIETEST = 200.0
    }
}
