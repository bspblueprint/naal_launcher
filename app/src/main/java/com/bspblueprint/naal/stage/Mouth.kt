package com.bspblueprint.naal.stage

/**
 * Which picture of a talking clip to show. The clip goes round while the voice can be heard. In a pause it goes on to
 * the nearest picture with the mouth closed and stays there. Before the first word there is no picture: the person just stands.
 */
class Mouth(private val count: Int) {
    var picture: Int? = null; private set

    /** Moves on by [steps] pictures. */
    fun move(steps: Int, heard: Boolean): Int? {
        val now = picture
        picture = when {
            count == 0 -> null
            now == null -> if (heard) 0 else null
            heard -> (now + steps) % count
            else -> close(now, steps * 2)
        }
        return picture
    }

    private fun close(from: Int, steps: Int): Int {
        // how far to the nearest closed mouth, going on or going back
        val away = (0..count / 2).firstOrNull { shut((from + it) % count) || shut((from - it).mod(count)) } ?: return from
        val way = if (shut((from + away) % count)) 1 else -1
        return (from + way * minOf(steps, away)).mod(count)
    }

    /** All three people talk with the same twelve mouths, two pictures each; the first and the sixth are closed. */
    private fun shut(i: Int) = i * 12 / count == 0 || i * 12 / count == 5
}
