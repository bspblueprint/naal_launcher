package com.bspblueprint.naal.saver

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import com.bspblueprint.naal.calendar.TamilCalendar
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/** What moves in the street: birds, butterflies and falling leaves by day, rain on the wet days, fireflies and stars after dark. */
enum class Moving { BIRDS, BUTTERFLIES, LEAVES, RAIN, FIREFLIES, STARS }

fun moving(part: Int, wet: Boolean): Set<Moving> {
    val dark = part == 0 || part >= 4
    return when {
        wet && dark -> setOf(Moving.RAIN)
        wet -> setOf(Moving.RAIN, Moving.LEAVES)
        part == 4 -> setOf(Moving.FIREFLIES, Moving.LEAVES)
        dark -> setOf(Moving.FIREFLIES, Moving.STARS)
        else -> setOf(Moving.BIRDS, Moving.BUTTERFLIES, Moving.LEAVES)
    }
}

/** Drawn over the street, 25 times a second and only while the screen saver is open. Everything follows from the time alone, so nothing has to be kept. */
@Composable
fun Life(date: LocalDate, part: Int, modifier: Modifier = Modifier) {
    val what = remember(date, part) { moving(part, TamilCalendar.isWet(date)) }
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        while (true) { delay(40); t = (System.nanoTime() - start) / 1e9f }
    }
    // its own layer, so the street below isn't drawn again each time
    Canvas(modifier.graphicsLayer { clip = true }) {
        if (Moving.STARS in what) stars(t)
        if (Moving.BIRDS in what) birds(t)
        if (Moving.LEAVES in what) leaves(t)
        if (Moving.BUTTERFLIES in what) { butterfly(t, 0, Color(0xFFFFC93C)); butterfly(t, 1, Color(0xFFFF8A5C)) }
        if (Moving.FIREFLIES in what) fireflies(t)
        if (Moving.RAIN in what) rain(t)
    }
}

/** A fixed number from 0 to 1 for each [i] and [k]. */
private fun any(i: Int, k: Int): Float { val v = sin(i * 12.9898 + k * 78.233) * 43758.5453; return (v - floor(v)).toFloat() }
private fun wave(x: Float) = sin(x * 2 * PI).toFloat()

/** Five of them cross the sky in 15 seconds, then it is empty for a while, and the next ones come from the other side. */
private fun DrawScope.birds(t: Float) {
    val round = 23f
    val gone = t % round / 15f
    if (gone > 1f) return
    val left = (t / round).toInt() % 2 == 1
    val u = size.height / 100
    for (i in 0 until 5) {
        val along = -.15f + 1.3f * gone - (i + 1) / 2 * .035f
        val x = size.width * if (left) 1 - along else along
        val y = u * (9 + (i + 1) / 2 * (if (i % 2 == 0) 3.2f else -2.6f) + 2 * wave(t / 6 + i * .2f))
        val flap = 1.5f * wave(t * 1.7f + any(i, 1))
        val wing = u * 2.7f
        for (side in intArrayOf(-1, 1)) {
            val elbow = Offset(x + side * wing * .5f, y - u * (1.1f + flap * .5f))
            drawLine(BIRD, Offset(x, y), elbow, u * .42f, StrokeCap.Round)
            drawLine(BIRD, elbow, Offset(x + side * wing, y - u * flap), u * .34f, StrokeCap.Round)
        }
    }
}

private fun DrawScope.leaves(t: Float) {
    val u = size.height / 100
    for (i in 0 until 7) {
        val round = 9f + 5 * any(i, 2)
        val go = (t / round + any(i, 3)) % 1f
        val turn = ((t / round + any(i, 3))).toInt()
        val x = size.width * (.55f + .45f * any(i + turn * 7, 4)) - size.width * .28f * go + u * 5 * wave(t / 3.1f + any(i, 5))
        val y = size.height * (.12f + .84f * go)
        val fade = minOf(1f, go * 8, (1 - go) * 8)
        rotate(70 * wave(t / 2.3f + any(i, 6)), Offset(x, y)) {
            drawOval(if (i % 3 == 0) Color(0xFFD9A441) else Color(0xFF6E9B3A), Offset(x - u * 1.5f, y - u * .7f), Size(u * 3, u * 1.4f), alpha = .9f * fade)
        }
    }
}

private fun DrawScope.butterfly(t: Float, i: Int, color: Color) {
    val u = size.height / 100
    val x = size.width * (.56f + i * .1f + .24f * wave(t / 19 + any(i, 7)) + .05f * wave(t / 3.7f))
    val y = size.height * (.62f + .14f * wave(t / 13 + any(i, 8)) + .035f * wave(t / 1.9f + i * .3f))
    val open = .25f + .75f * abs(wave(t * 2.2f + i * .4f))
    for (side in intArrayOf(-1, 1)) {
        val w = u * 3.1f * open
        drawOval(color, Offset(if (side < 0) x - w else x, y - u * 2.8f), Size(w, u * 3.2f))
        drawOval(color, Offset(if (side < 0) x - w * .8f else x, y), Size(w * .8f, u * 2f), alpha = .85f)
    }
    drawLine(Color(0xFF3A2416), Offset(x, y - u * 1.5f), Offset(x, y + u * 1.2f), u * .38f, StrokeCap.Round)
}

private fun DrawScope.fireflies(t: Float) {
    val u = size.height / 100
    for (i in 0 until 12) {
        val x = size.width * (.06f + .88f * any(i, 9) + .06f * wave(t / (9 + 4 * any(i, 10)) + any(i, 11)))
        val y = size.height * (.42f + .48f * any(i, 12) + .07f * wave(t / (7 + 4 * any(i, 13)) + any(i, 14)))
        val glow = (wave(t / (2.4f + 2 * any(i, 15)) + any(i, 16)) * .75f + .4f).coerceIn(0f, 1f)
        if (glow <= 0f) continue
        val c = Offset(x, y)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFF4FF9A), Color(0x55D8F05A), Color.Transparent), c, u * 2.6f), u * 2.6f, c, alpha = glow)
    }
}

private fun DrawScope.stars(t: Float) {
    val u = size.height / 100
    for (i in 0 until 9) drawCircle(
        Color.White, u * (.25f + .25f * any(i, 17)), Offset(size.width * (.6f + .24f * any(i, 18)), u * (2 + 16 * any(i, 19))),
        alpha = .15f + .85f * abs(wave(t / (5 + 4 * any(i, 20)) + any(i, 21))),
    )
}

private fun DrawScope.rain(t: Float) {
    val u = size.height / 100
    for (i in 0 until 70) {
        val near = .6f + .4f * any(i, 22)
        val go = (t * (1.1f + .6f * near) + any(i, 23)) % 1f
        val y = size.height * (go * 1.1f - .05f)
        val x = size.width * 1.1f * any(i, 24) - size.height * .16f * go
        drawLine(Color(0xFFE4F0FF), Offset(x, y), Offset(x - u * 1f * near, y + u * 6 * near), u * .32f * near, StrokeCap.Round, alpha = .75f * near)
    }
    // rings where the drops land
    for (i in 0 until 9) {
        val round = 1.1f + .7f * any(i, 25)
        val go = (t / round + any(i, 26)) % 1f
        val turn = (t / round + any(i, 26)).toInt()
        val c = Offset(size.width * any(i + turn * 9, 27), size.height * (.86f + .12f * any(i + turn * 9, 28)))
        val r = u * (1 + 4 * go)
        drawOval(Color(0xFFE4F0FF), Offset(c.x - r, c.y - r * .3f), Size(r * 2, r * .6f), alpha = .45f * (1 - go), style = Stroke(u * .3f))
    }
}

private val BIRD = Color(0xFF2B3440)
