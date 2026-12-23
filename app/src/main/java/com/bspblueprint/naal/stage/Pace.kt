package com.bspblueprint.naal.stage

/**
 * Keeps a run of [count] pictures to real time at [fps]. When the phone is slow, pictures are left out,
 * so a wave takes the same time on every phone. The last picture is always shown.
 */
class Pace(private val count: Int, private val fps: Int) {
    /** The picture to show after [shown], [ms] after the start; null when the run is over. */
    fun next(shown: Int, ms: Long): Int? = if (shown >= count - 1) null else maxOf(shown + 1, (ms * fps / 1000).toInt()).coerceAtMost(count - 1)

    /** How long to wait, [ms] after the start, before picture [i] is due. Never zero, so the rest of the phone always gets a turn. */
    fun wait(i: Int, ms: Long): Long = (i * 1000L / fps - ms).coerceAtLeast(1)
}
