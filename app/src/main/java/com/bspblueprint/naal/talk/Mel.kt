package com.bspblueprint.naal.talk

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/** Turns 16 kHz sound into what the listening model reads: 80 bands of loudness, 100 times a second, evened out over the sentence. */
object Mel {
    const val RATE = 16000
    const val BANDS = 80
    private const val SIZE = 512
    private const val HOP = 160
    private const val WINDOW = 400

    private val window = FloatArray(SIZE).also { for (i in 0 until WINDOW) it[i + (SIZE - WINDOW) / 2] = (.5 - .5 * cos(2 * PI * i / (WINDOW - 1))).toFloat() }
    private val turnRe = FloatArray(SIZE / 2) { cos(2 * PI * it / SIZE).toFloat() }
    private val turnIm = FloatArray(SIZE / 2) { -sin(2 * PI * it / SIZE).toFloat() }

    /** For each band, where it starts among the 257 frequencies and how much of each it takes. */
    private val bands: List<Pair<Int, FloatArray>> = run {
        fun mel(hz: Double) = if (hz < 1000) hz * 3 / 200 else 15 + ln(hz / 1000) * 27 / ln(6.4)
        fun hz(mel: Double) = if (mel < 15) mel * 200 / 3 else 1000 * exp((mel - 15) * ln(6.4) / 27)
        val edges = DoubleArray(BANDS + 2) { hz(mel(RATE / 2.0) * it / (BANDS + 1)) }
        List(BANDS) { b ->
            val (low, mid, high) = Triple(edges[b], edges[b + 1], edges[b + 2])
            val w = DoubleArray(SIZE / 2 + 1) { k -> (k * RATE.toDouble() / SIZE).let { f -> minOf((f - low) / (mid - low), (high - f) / (high - mid)).coerceAtLeast(0.0) * 2 / (high - low) } }
            val first = w.indexOfFirst { it > 0 }.coerceAtLeast(0)
            val last = w.indexOfLast { it > 0 }.coerceAtLeast(first)
            first to FloatArray(last - first + 1) { w[first + it].toFloat() }
        }
    }

    fun frames(samples: Int) = samples / HOP

    /** [BANDS] rows of [frames] numbers each. */
    fun of(sound: FloatArray): FloatArray {
        val n = frames(sound.size)
        val out = FloatArray(BANDS * n)
        val re = FloatArray(SIZE)
        val im = FloatArray(SIZE)
        for (t in 0 until n) {
            for (i in 0 until SIZE) {
                val k = t * HOP + i - SIZE / 2
                // high sounds are made a little stronger first
                val v = if (k < 0 || k >= sound.size) 0f else sound[k] - if (k > 0) .97f * sound[k - 1] else 0f
                re[i] = v * window[i]
                im[i] = 0f
            }
            fourier(re, im)
            for ((b, band) in bands.withIndex()) {
                var sum = 0.0
                val (first, w) = band
                for (i in w.indices) { val k = first + i; sum += w[i] * (re[k] * re[k] + im[k] * im[k]).toDouble() }
                out[b * n + t] = ln(sum + 5.9604645e-8).toFloat()
            }
        }
        for (b in 0 until BANDS) {
            var mean = 0.0
            for (t in 0 until n) mean += out[b * n + t]
            mean /= n
            var spread = 0.0
            for (t in 0 until n) spread += (out[b * n + t] - mean).let { it * it }
            val by = sqrt(spread / (n - 1).coerceAtLeast(1)) + 1e-5
            for (t in 0 until n) out[b * n + t] = ((out[b * n + t] - mean) / by).toFloat()
        }
        return out
    }

    private fun fourier(re: FloatArray, im: FloatArray) {
        var j = 0
        for (i in 1 until SIZE) {
            var bit = SIZE shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) { val r = re[i]; re[i] = re[j]; re[j] = r; val m = im[i]; im[i] = im[j]; im[j] = m }
        }
        var size = 2
        while (size <= SIZE) {
            val half = size / 2
            val step = SIZE / size
            for (from in 0 until SIZE step size) for (k in 0 until half) {
                val c = turnRe[k * step]
                val s = turnIm[k * step]
                val a = from + k
                val b = a + half
                val x = re[b] * c - im[b] * s
                val y = re[b] * s + im[b] * c
                re[b] = re[a] - x; im[b] = im[a] - y
                re[a] += x; im[a] += y
            }
            size *= 2
        }
    }
}
