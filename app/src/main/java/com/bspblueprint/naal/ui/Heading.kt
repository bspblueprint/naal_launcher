package com.bspblueprint.naal.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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

/** The top of a panel: its name in both languages, which gets smaller when space is short. [onBack] puts an arrow before it, [onClose] a cross after it. */
@Composable
fun Heading(ta: String, en: String, ink: Color, onClose: (() -> Unit)?, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) =
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        if (onBack != null) Round("Back", onBack) { ArrowIcon(false, ink, Modifier.size(22.dp)) }
        Column(Modifier.weight(1f)) {
            Fit(ta, 24f, ink, weight = FontWeight.W700, family = Baloo, line = 1.2f)
            Fit(en, 18f, ink, weight = FontWeight.W700, family = Baloo, line = 1.2f)
        }
        if (onClose != null) Round("Close", onClose) { CloseIcon(ink, Modifier.size(22.dp)) }
    }

@Composable
fun Round(name: String, onClick: () -> Unit, icon: @Composable () -> Unit) =
    Box(Modifier.size(46.dp).clip(CircleShape).border(2.dp, Gold, CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = name }, Alignment.Center) { icon() }
