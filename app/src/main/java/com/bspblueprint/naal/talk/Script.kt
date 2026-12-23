package com.bspblueprint.naal.talk

import java.security.MessageDigest

/**
 * How Tamil lines are put together from recordings. A line that was recorded whole is played whole; any other is cut where a
 * speaker would pause, or between a number and the next one, and each piece was recorded once.
 */
object Script {
    private val pause = Regex("(?<=[.,!?]) ")
    private val clock = Regex("^(இப்போது .*மணி) (\\d+ நிமிடம்\\.)$")
    private val date = Regex("^(?:(.*\\D) )?(\\d{1,2} [^\\d ]+) (\\d{4}[.,])$")

    fun pieces(text: String): List<String> = text.trim().split(pause).flatMap { part ->
        (clock.find(part) ?: date.find(part))?.groupValues?.drop(1)?.filter { it.isNotEmpty() } ?: listOf(part)
    }

    /** The silence after a piece, in milliseconds. */
    fun pauseAfter(piece: String) = when (piece.last()) { '.', '!', '?' -> 380; ',' -> 170; else -> 60 }

    /** The name a recording is kept under. */
    fun key(piece: String): String = MessageDigest.getInstance("SHA-1").digest(piece.toByteArray()).take(6).joinToString("") { "%02x".format(it) }
}
