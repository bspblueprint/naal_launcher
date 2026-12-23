package com.bspblueprint.naal.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser

/** Line icons in the design's own hand, on a 24 x 24 grid. */
@Composable
private fun LineIcon(d: String, color: Color, modifier: Modifier, fill: Boolean = false) {
    val path = remember(d) { PathParser().parsePathString(d).toPath() }
    Canvas(modifier) {
        val k = size.minDimension / 24
        scale(k, k, androidx.compose.ui.geometry.Offset.Zero) {
            if (fill) drawPath(path, color) else drawPath(path, color, style = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun KalasamIcon(modifier: Modifier) = LineIcon("M8 10h8l1.5 2.5a6.5 6.5 0 1 1 -11 0zM12 3.5a3 3 0 0 0 -3 3h6a3 3 0 0 0 -3 -3M7 7q5 3 10 0", Color(0xFFC98A12), modifier, true)

@Composable
fun CloseIcon(color: Color, modifier: Modifier) = LineIcon("M6 6l12 12M18 6l-12 12", color, modifier)

@Composable
fun ArrowIcon(right: Boolean, color: Color, modifier: Modifier) = LineIcon(if (right) "M9 5l7 7l-7 7" else "M15 5l-7 7l7 7", color, modifier)

@Composable
fun CalendarIcon(color: Color, modifier: Modifier) = LineIcon("M5 6h14v14h-14zM5 10.5h14M9 3.5v4M15 3.5v4M9 14h.01M12 14h.01M15 14h.01M9 17h.01M12 17h.01", color, modifier)

@Composable
fun SettingsIcon(color: Color, modifier: Modifier) = LineIcon("M4 7h9M17 7h3M4 17h3M11 17h9M15 5v4M9 15v4", color, modifier)
