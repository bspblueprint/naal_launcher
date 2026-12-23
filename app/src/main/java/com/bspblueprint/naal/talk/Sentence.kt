package com.bspblueprint.naal.talk

import kotlin.math.sqrt

/**
 * Collects one spoken sentence from the microphone's sound, 30 ms at a time. It learns how noisy the room is, starts a little
 * before the first word, and is over after nearly a second of quiet.
 */
class Sentence {
    enum class State { WAITING, SPEAKING, DONE, NOTHING }

    private val pieces = ArrayList<FloatArray>()
    private var room = -1.0
    private var loud = 0
    private var quiet = 0
    private var spoken = 0
    private var total = 0
    var state = State.WAITING; private set

    fun add(piece: ShortArray, size: Int = piece.size): State {
        if (state == State.DONE || state == State.NOTHING || size == 0) return state
        total++
        val sound = FloatArray(size) { piece[it] / 32768f }
        val level = sqrt(sound.sumOf { (it * it).toDouble() } / size)
        // the room's own noise: goes down at once and up only slowly
        room = if (room < 0) level else if (level < room) room * .7 + level * .3 else room * .995 + level * .005
        val speech = level > maxOf(.006, room.coerceAtMost(.05) * 2.8)
        pieces += sound
        when (state) {
            State.WAITING -> {
                loud = if (speech) loud + 1 else 0
                if (loud >= START) { state = State.SPEAKING; spoken = loud }
                else {
                    if (pieces.size > BEFORE) pieces.removeAt(0)
                    if (total > PATIENCE) state = State.NOTHING
                }
            }
            else -> {
                spoken++
                quiet = if (speech) 0 else quiet + 1
                if (quiet >= END || spoken >= LONGEST) state = State.DONE
            }
        }
        return state
    }

    /** The sentence, from -1 to 1, without most of the quiet at its end. */
    fun sound(): FloatArray {
        val keep = pieces.dropLast((quiet - 8).coerceAtLeast(0))
        val out = FloatArray(keep.sumOf { it.size })
        var at = 0
        for (p in keep) { p.copyInto(out, at); at += p.size }
        return out
    }

    companion object {
        /** Samples in 30 ms. */
        const val PIECE = 480
        private const val START = 3
        private const val BEFORE = 12
        private const val END = 28
        private const val LONGEST = 270
        private const val PATIENCE = 200
    }
}
