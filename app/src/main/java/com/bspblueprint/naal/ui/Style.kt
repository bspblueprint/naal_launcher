package com.bspblueprint.naal.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.bspblueprint.naal.R
import kotlin.math.roundToInt

val Baloo = FontFamily(Font(R.font.baloo_600, FontWeight.W600), Font(R.font.baloo_700, FontWeight.W700), Font(R.font.baloo_800, FontWeight.W800))
val Mukta = FontFamily(Font(R.font.mukta_400, FontWeight.W400), Font(R.font.mukta_500, FontWeight.W500), Font(R.font.mukta_600, FontWeight.W600), Font(R.font.mukta_700, FontWeight.W700))
val Gold = Color(0xFFD9A94A)
private const val BALOO_TALL = 1.564f
private const val MUKTA_TALL = 1.662f

fun css(c: String): Color {
    val h = c.trim().removePrefix("#")
    val full = if (h.length == 3) h.map { "$it$it" }.joinToString("") else h
    return Color(0xFF000000 or full.toLong(16))
}

private val stop = Regex("#[0-9a-fA-F]{3,6}(?:\\s+\\d+%)?")

/** The design's CSS gradients, as Compose brushes. Null where the design has none. */
fun brush(value: String): Brush? {
    if (value.isEmpty() || value == "none") return null
    if (value.startsWith("#")) return SolidColor(css(value))
    val stops = stop.findAll(value).map { it.value.trim().split(Regex("\\s+")) }.toList()
    val at = stops.mapIndexed { i, s -> (s.getOrNull(1)?.removeSuffix("%")?.toFloat()?.div(100) ?: (i.toFloat() / (stops.size - 1))) to css(s[0]) }.toTypedArray()
    return if ("deg" in value) Brush.linearGradient(*at, start = Offset.Zero, end = Offset.Infinite) else Brush.verticalGradient(*at)
}

@Composable
fun Txt(
    text: String, size: Float, color: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.W500, family: FontFamily = Mukta,
    line: Float = 1.3f, maxLines: Int = Int.MAX_VALUE, align: TextAlign? = null, decoration: TextDecoration? = null,
) = Text(
    text, modifier.then(tight(size, family, line)), color = color, maxLines = maxLines, overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
    textAlign = align, textDecoration = decoration, style = type(size, weight, family, line),
)

/** One line that gets smaller when it doesn't fit, so nothing on it is cut off. */
@Composable
fun Fit(text: String, size: Float, color: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.W500, family: FontFamily = Mukta, line: Float = 1.3f, align: TextAlign = TextAlign.Unspecified) = BasicText(
    text, modifier.then(tight(size, family, line)), type(size, weight, family, line).copy(color = color, textAlign = align), maxLines = 1, softWrap = false,
    // not Ellipsis: with it, auto size always ends at the smallest size
    overflow = TextOverflow.Clip, autoSize = TextAutoSize.StepBased((size * .6f).sp, size.sp, .5f.sp),
)

/** Both fonts are taller than their lines. Compose adds the difference above and below every text; the design doesn't. */
private fun tight(size: Float, family: FontFamily, line: Float) = Modifier.layout { m, c ->
    val p = m.measure(c)
    val extra = (((if (family == Baloo) BALOO_TALL else MUKTA_TALL) - line) * size).sp.toPx().coerceAtLeast(0f).roundToInt()
    layout(p.width, (p.height - extra).coerceIn(c.minHeight, maxOf(c.minHeight, p.height))) { p.place(0, -extra / 2) }
}

fun type(size: Float, weight: FontWeight = FontWeight.W500, family: FontFamily = Mukta, line: Float = 1.3f) = TextStyle(
    fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = (size * line).sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** How the light of each part of the day falls on the people, the same way the design lights the street. */
fun daylight(part: Int, wet: Boolean): ColorFilter {
    val (light, haze, much) = when {
        wet && part in 1..3 -> Triple(base[part].first.zip(listOf(.84f, .9f, .98f)) { a, b -> a * b }, 0xFF8FA0B4, .16f)
        else -> base[part]
    }
    // near lamps after dark, people keep some warmth
    val warm = when (part) { 4 -> .42f; 0, 5 -> .34f; else -> 0f }
    val l = light.zip(listOf(1.08f, .86f, .6f)) { a, b -> a + (b - a) * warm }
    val k = much * (1 - warm)
    val h = Color(haze)
    fun row(i: Int, m: Float, add: Float) = FloatArray(5).also { it[i] = m * (1 - k); it[4] = add * 255 * k }
    return ColorFilter.colorMatrix(ColorMatrix(row(0, l[0], h.red) + row(1, l[1], h.green) + row(2, l[2], h.blue) + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
}

private val base: List<Triple<List<Float>, Long, Float>> = listOf(
    Triple(listOf(.56f, .55f, .88f), 0xFF5A4F96, .16f),
    Triple(listOf(1.02f, .97f, .9f), 0xFFFFE3B8, .07f),
    Triple(listOf(1.05f, 1.03f, .98f), 0xFFFFFFFF, .02f),
    Triple(listOf(1.06f, .9f, .72f), 0xFFFF9A48, .08f),
    Triple(listOf(.82f, .6f, .63f), 0xFF4A1F58, .14f),
    Triple(listOf(.3f, .38f, .66f), 0xFF12205A, .2f),
)
