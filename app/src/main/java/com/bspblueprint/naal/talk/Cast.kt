package com.bspblueprint.naal.talk

import kotlin.math.sqrt

enum class Sex { WOMAN, MAN }

/** One voice of the phone's speech engine. [sex] is null when nothing tells it. */
data class Speaker(val name: String, val sex: Sex?)

/**
 * Who speaks with which voice. Android doesn't say which voices are women's, so that comes from the names of Google's own
 * voices or, for any other voice, from how high it sounds (see [Tone]).
 */
object Cast {
    // the letters after "-x-" in names like ta-in-x-tac-local
    private val women = setOf("tac", "taf", "ahp", "ena", "enc", "tpc", "tpf", "iob", "iog", "sfg", "gba", "gbc", "gbg", "aua", "auc")
    private val men = setOf("tad", "tag", "end", "ene", "tpd", "iom", "iol", "rjs", "gbb", "gbd", "aub", "aud")

    fun sexByName(name: String): Sex? {
        val n = name.lowercase()
        val code = n.substringAfter("-x-", "").take(3)
        return when {
            code in women || "female" in n -> Sex.WOMAN
            code in men || "male" in n -> Sex.MAN
            else -> null
        }
    }

    /** Women speak at about 165 to 255 Hz, men at about 85 to 155. */
    fun sexByTone(hz: Float): Sex = if (hz >= 162) Sex.WOMAN else Sex.MAN

    /** The voice for each person when nobody has chosen one: a woman's for akka, a man's for thatha, and one of his own for the boy if there is one. */
    fun pick(who: Who, all: List<Speaker>): Speaker? {
        val akka = all.firstOrNull { it.sex == Sex.WOMAN } ?: all.firstOrNull { it.sex == null } ?: all.firstOrNull()
        val thatha = all.firstOrNull { it.sex == Sex.MAN } ?: all.firstOrNull { it != akka } ?: akka
        return when (who) {
            Who.AKKA -> akka
            Who.THATHA -> thatha
            Who.BOY -> all.firstOrNull { it != akka && it != thatha } ?: thatha
        }
    }

    /** How much higher or lower each person speaks. Where a phone has only a man's voice, akka's is raised a good deal more. */
    fun pitch(who: Who, sex: Sex?): Float = when (who) {
        Who.AKKA -> if (sex == Sex.WOMAN) 1.05f else 1.4f
        Who.THATHA -> if (sex == Sex.WOMAN) .6f else .72f
        Who.BOY -> if (sex == Sex.WOMAN) 1.3f else 1.45f
    }

    fun rate(who: Who): Float = if (who == Who.THATHA) .86f else 1f
}

/** Finds how high a voice is, from a short piece of its speech. */
object Tone {
    /** The middle pitch in Hz of a sound file as Android's speech engines write it, or null if there is no clear voice in it. */
    fun ofWav(b: ByteArray): Float? {
        if (b.size < 44 || String(b, 0, 4, Charsets.US_ASCII) != "RIFF") return null
        fun two(i: Int) = (b[i].toInt() and 0xff) or (b[i + 1].toInt() shl 8)
        fun four(i: Int) = (two(i) and 0xffff) or (two(i + 2) shl 16)
        val channels = two(22)
        val rate = four(24)
        if (two(34) != 16 || channels < 1 || rate < 8000) return null
        val step = channels * (rate / 8000)
        return of(FloatArray((b.size - 44) / 2 / step) { two(44 + it * step * 2).toFloat() }, rate.toFloat() / (rate / 8000))
    }

    fun of(s: FloatArray, rate: Float): Float? {
        val size = (rate * .04f).toInt()
        val lags = (rate / 400).toInt()..(rate / 70).toInt()
        val found = ArrayList<Float>()
        var at = 0
        while (at + size + lags.last < s.size) {
            fun power(from: Int): Float { var p = 0f; for (i in 0 until size) p += s[from + i] * s[from + i]; return p }
            val here = power(at)
            if (here / size > 300f * 300f) {
                val like = FloatArray(lags.last + 1)
                for (lag in lags) {
                    var x = 0f
                    for (i in 0 until size) x += s[at + i] * s[at + i + lag]
                    like[lag] = x / sqrt(here * power(at + lag) + 1)
                }
                val best = lags.maxOf { like[it] }
                // the first strong peak is the voice; later ones are the same wave counted twice
                if (best > .6f) lags.firstOrNull { l -> like[l] > .88f * best && (l == lags.first || like[l] >= like[l - 1]) && (l == lags.last || like[l] >= like[l + 1]) }?.let { found += rate / it }
            }
            at += size
        }
        return if (found.size < 5) null else found.sorted()[found.size / 2]
    }
}
