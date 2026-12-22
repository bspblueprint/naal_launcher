package com.bspblueprint.naal.ui

import android.app.ActivityOptions
import android.graphics.Rect
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect as Bounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bspblueprint.naal.apps.App
import com.bspblueprint.naal.apps.Apps

/** An app with its own icon. Tap to open it; hold for more. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppIcon(app: App, apps: Apps, names: String, ink: Color, onHome: Boolean, onFull: () -> Unit, modifier: Modifier = Modifier) {
    val icon by produceState<ImageBitmap?>(null, app.key, apps.version) { value = apps.icon(app) }
    var bounds by remember { mutableStateOf(Bounds.Zero) }
    var menu by remember { mutableStateOf(false) }
    val view = LocalView.current
    val touch = LocalHapticFeedback.current
    Box(modifier, Alignment.TopCenter) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 74.dp).combinedClickable(
                remember { MutableInteractionSource() }, ripple(bounded = false, radius = 38.dp),
                onLongClick = { touch.performHapticFeedback(HapticFeedbackType.LongPress); menu = true },
            ) {
                val r = Rect(bounds.left.toInt(), bounds.top.toInt(), bounds.right.toInt(), bounds.bottom.toInt())
                apps.open(app, r, ActivityOptions.makeClipRevealAnimation(view, r.left, r.top, r.width(), r.height()).toBundle())
            }.padding(horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(48.dp).onGloballyPositioned { bounds = it.boundsInWindow() }) { icon?.let { Image(it, null, Modifier.size(48.dp)) } }
            val tamil = app.tamil
            val first = if (names == "en" || tamil == null) app.label else tamil
            Txt(first, 13.5f, ink, Modifier.padding(top = 3.dp), FontWeight.W600, line = 1.15f, maxLines = 1, align = TextAlign.Center)
            if (names == "both" && tamil != null) Txt(app.label, 12.5f, ink, line = 1.15f, maxLines = 1, align = TextAlign.Center)
        }
        DropdownMenu(menu, { menu = false }) {
            fun close(then: () -> Unit) { menu = false; then() }
            if (onHome) DropdownMenuItem({ Txt("Remove from home", 16f, Color.Unspecified) }, { close { apps.unpin(app) } })
            else DropdownMenuItem({ Txt("Add to home", 16f, Color.Unspecified) }, { close { if (!apps.pin(app)) onFull() } })
            DropdownMenuItem({ Txt("App info", 16f, Color.Unspecified) }, { close { apps.details(app) } })
            DropdownMenuItem({ Txt("Uninstall", 16f, Color.Unspecified) }, { close { apps.uninstall(app) } })
        }
    }
}
