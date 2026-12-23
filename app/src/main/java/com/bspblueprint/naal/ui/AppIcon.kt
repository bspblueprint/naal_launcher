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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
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
import com.bspblueprint.naal.apps.Place
import com.bspblueprint.naal.apps.Tile

/** One app or widget held by the finger; [app] is null for a widget, which covers [w] by [h] spots. Until it is [moved], letting go opens its menu. */
class Carry(val key: String, val app: App?, val from: Place, val start: Offset, val w: Int = 1, val h: Int = 1) {
    var at by mutableStateOf(start)
    var moved by mutableStateOf(false)
}

/** What the finger is doing with the apps, for the whole home screen. */
class Hands {
    var carry by mutableStateOf<Carry?>(null)
    /** The app and place whose menu is open. */
    var menu by mutableStateOf<Pair<String, Place>?>(null)
    /** The widget whose size is being changed. */
    var sizing by mutableStateOf<Int?>(null)
    var finger = Offset.Zero
    var down = false
    var cameDown = 0f
    var cameDownAt = 0L
    /** How fast the finger has gone since it came down, in pixels a second, more than zero towards the next page. */
    var speed = 0f

    fun hold(app: App, from: Place) { if (down) carry = Carry(app.key, app, from, finger) else menu = app.key to from }
    fun hold(tile: Tile, from: Place) { if (down) carry = Carry(tile.key, null, from, finger, tile.w, tile.h) else menu = tile.key to from }
}

/** An app with its own icon. Tap to open it; hold it to move it, or let go for more. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppIcon(app: App, apps: Apps, names: String, ink: Color, hands: Hands, place: Place, onHome: Boolean, onAdd: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val icon by produceState<ImageBitmap?>(null, app.key, apps.version) { value = apps.icon(app) }
    var bounds by remember { mutableStateOf(Bounds.Zero) }
    val menu = hands.menu == app.key to place
    val away = hands.carry?.let { it.moved && it.key == app.key && it.from == place } == true
    val view = LocalView.current
    val touch = LocalHapticFeedback.current
    Box(modifier.alpha(if (away) .25f else 1f), Alignment.TopCenter) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 74.dp).combinedClickable(
                remember { MutableInteractionSource() }, ripple(bounded = false, radius = 38.dp),
                onLongClick = { touch.performHapticFeedback(HapticFeedbackType.LongPress); hands.hold(app, place) },
            ) {
                val r = Rect(bounds.left.toInt(), bounds.top.toInt(), bounds.right.toInt(), bounds.bottom.toInt())
                apps.open(app, r, ActivityOptions.makeClipRevealAnimation(view, r.left, r.top, r.width(), r.height()).toBundle())
            }.padding(horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(48.dp).onGloballyPositioned { bounds = it.boundsInWindow() }) { icon?.let { Image(it, null, Modifier.size(48.dp)) } }
            val tamil = app.tamil
            val first = if (names == "en" || tamil == null) app.label else tamil
            Fit(first, 13.5f, ink, Modifier.padding(top = 3.dp), FontWeight.W600, line = 1.15f, align = TextAlign.Center)
            if (names == "both" && tamil != null) Fit(app.label, 12.5f, ink, line = 1.15f, align = TextAlign.Center)
        }
        DropdownMenu(menu, { hands.menu = null }) {
            fun close(then: () -> Unit) { hands.menu = null; then() }
            if (onHome) DropdownMenuItem({ Txt("Remove from home", 16f, Color.Unspecified) }, { close(onRemove) })
            else DropdownMenuItem({ Txt("Add to home", 16f, Color.Unspecified) }, { close(onAdd) })
            DropdownMenuItem({ Txt("App info", 16f, Color.Unspecified) }, { close { apps.details(app) } })
            DropdownMenuItem({ Txt("Uninstall", 16f, Color.Unspecified) }, { close { apps.uninstall(app) } })
        }
    }
}
