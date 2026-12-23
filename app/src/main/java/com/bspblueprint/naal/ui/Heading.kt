package com.bspblueprint.naal.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The top of a panel: its name in both languages, which gets smaller when space is short, and round buttons that keep their size. */
@Composable
fun Heading(ta: String, en: String, ink: Color, onClose: () -> Unit, modifier: Modifier = Modifier, buttons: @Composable RowScope.() -> Unit = {}) =
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            for ((text, size) in listOf(ta to 24f, en to 18f)) BasicText(
                text, style = type(size, FontWeight.W700, Baloo, 1.3f).copy(color = ink), maxLines = 1, softWrap = false,
                autoSize = TextAutoSize.StepBased((size * .55f).sp, size.sp, 1.sp),
            )
        }
        buttons()
        Round("Close", onClose) { CloseIcon(ink, Modifier.size(22.dp)) }
    }

@Composable
fun Round(name: String, onClick: () -> Unit, icon: @Composable () -> Unit) =
    Box(Modifier.size(46.dp).clip(CircleShape).border(2.dp, Gold, CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = name }, Alignment.Center) { icon() }
