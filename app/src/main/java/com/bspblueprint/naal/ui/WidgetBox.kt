package com.bspblueprint.naal.ui

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.apps.Offer
import com.bspblueprint.naal.apps.Place
import com.bspblueprint.naal.apps.Tile
import com.bspblueprint.naal.apps.Widgets
import kotlin.math.roundToInt

/** The edges of a widget that can be pulled. */
private enum class Edge(val x: Int, val y: Int, val at: Alignment) { LEFT(-1, 0, Alignment.CenterStart), RIGHT(1, 0, Alignment.CenterEnd), TOP(0, -1, Alignment.TopCenter), BOTTOM(0, 1, Alignment.BottomCenter) }

/** Another app's widget on a page. It works by itself; hold it to move it, or let go for more. */
@Composable
fun WidgetBox(tile: Tile, place: Place.Cell, rows: Int, w: Dp, h: Dp, look: Look, widgets: Widgets, store: Store, hands: Hands, modifier: Modifier) {
    val now by rememberUpdatedState(tile to place)
    val touch = LocalHapticFeedback.current
    val name = remember(tile.id) { widgets.info(tile.id)?.let { widgets.name(it) } }
    val away = hands.carry?.let { it.moved && it.key == tile.key } == true
    /** Moves the edges by whole spots, if the page allows it. */
    fun size(from: Pair<Tile, Place.Cell>, edge: Edge, by: Int) {
        val (t, p) = from
        val left = p.cell % 4 + if (edge == Edge.LEFT) by else 0
        val top = p.cell / 4 + if (edge == Edge.TOP) by else 0
        val across = t.w + edge.x * by
        val down = t.h + edge.y * by
        if (left < 0 || top < 0 || across < 1 || down < 1 || left + across > 4 || top + down > rows) return
        store.desk.place(Tile(t.id, across, down), p.page, top * 4 + left, rows * 4)?.let { store.desk = it }
    }
    Box(
        modifier.alpha(if (away) .25f else 1f).semantics {
            contentDescription = "${name ?: "Missing"} widget"
            customActions = listOf(
                CustomAccessibilityAction("Wider") { size(now, Edge.RIGHT, 1); true }, CustomAccessibilityAction("Narrower") { size(now, Edge.RIGHT, -1); true },
                CustomAccessibilityAction("Taller") { size(now, Edge.BOTTOM, 1); true }, CustomAccessibilityAction("Shorter") { size(now, Edge.BOTTOM, -1); true },
                CustomAccessibilityAction("Remove") { widgets.remove(now.first); true },
            )
        }.pointerInput(tile.id) {
            // seen before the widget itself, which would keep the touch for its own buttons
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val over = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    while (true) {
                        val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed || (c.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    }
                }
                if (over == null && hands.sizing != tile.id) { touch.performHapticFeedback(HapticFeedbackType.LongPress); hands.hold(now.first, now.second) }
            }
        },
    ) {
        if (name != null) AndroidView({ c -> widgets.view(tile.id) ?: android.view.View(c) }, Modifier.fillMaxSize().padding(2.dp))
        else Box(Modifier.fillMaxSize().padding(6.dp).background(css(look.word), RoundedCornerShape(16.dp)).clickable { widgets.remove(tile) }.padding(10.dp), Alignment.Center) {
            Txt("This widget’s app is not on the phone any more. Tap to remove it.", 14f, css(look.wordText), align = TextAlign.Center)
        }
        LaunchedEffect(tile, w, h) { widgets.sized(tile.id, (w * tile.w).value.toInt() - 4, (h * tile.h).value.toInt() - 4) }
        DropdownMenu(hands.menu == tile.key to place, { hands.menu = null }) {
            DropdownMenuItem({ Txt("Change size", 16f, Color.Unspecified) }, { hands.menu = null; hands.sizing = tile.id })
            DropdownMenuItem({ Txt("Remove widget", 16f, Color.Unspecified) }, { hands.menu = null; widgets.remove(tile) })
        }
        if (hands.sizing == tile.id) Box(Modifier.fillMaxSize().border(2.dp, Gold, RoundedCornerShape(14.dp)).pointerInput(Unit) { detectDragGestures { c, _ -> c.consume() } }) {
            for (e in Edge.entries) Knob(e, w, h, { now }) { from, by -> size(from, e, by) }
        }
    }
}

/** A handle on an edge: pull it, and the widget grows or shrinks by whole spots. */
@Composable
private fun BoxScope.Knob(edge: Edge, w: Dp, h: Dp, now: () -> Pair<Tile, Place.Cell>, onSize: (Pair<Tile, Place.Cell>, Int) -> Unit) =
    Box(
        Modifier.align(edge.at).size(44.dp).semantics { contentDescription = "Pull the ${edge.name.lowercase()} edge" }.pointerInput(edge, w, h) {
            var from = now()
            var pulled = Offset.Zero
            var last = 0
            detectDragGestures({ from = now(); pulled = Offset.Zero; last = 0 }) { c, d ->
                c.consume()
                pulled += d
                val by = if (edge.x != 0) (pulled.x / w.toPx()).roundToInt() else (pulled.y / h.toPx()).roundToInt()
                if (by != last) { last = by; onSize(from, by) }
            }
        },
        Alignment.Center,
    ) { Box(Modifier.size(18.dp).background(Gold, CircleShape).border(2.dp, Color.White, CircleShape)) }

/** All widgets of the phone's apps. Tap an app to see its widgets, and a widget to put it on the page. */
@Composable
fun WidgetsPanel(look: Look, widgets: Widgets, span: (AppWidgetProviderInfo) -> Pair<Int, Int>, onPick: (AppWidgetProviderInfo, Pair<Int, Int>) -> Unit, onClose: () -> Unit) =
    Panel(look, "விட்ஜெட்டுகள்", "Widgets", onClose) {
        val offers by produceState<List<Offer>?>(null) { value = widgets.offers() }
        var open by remember { mutableStateOf<String?>(null) }
        val ink = css(look.wordText)
        val shape = RoundedCornerShape(14.dp)
        if (offers == null) Txt("Looking for widgets…", 16f, css(look.panelText))
        else if (offers!!.isEmpty()) Txt("None of the apps on this phone has a widget.", 16f, css(look.panelText))
        for (o in offers.orEmpty()) Card(look) {
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { open = if (open == o.packageName) null else o.packageName }, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Txt(o.app, 17f, css(look.wordTitle), Modifier.weight(1f), FontWeight.W700)
                Txt(if (o.widgets.size == 1) "1 widget" else "${o.widgets.size} widgets", 14f, ink)
            }
            if (open == o.packageName) for (info in o.widgets) {
                val size = remember(info) { span(info) }
                val preview by produceState<ImageBitmap?>(null, info) { value = widgets.preview(info) }
                Row(
                    Modifier.fillMaxWidth().background(css(look.button), shape).border(1.2.dp, Gold, shape).clickable { onPick(info, size) }.padding(12.dp),
                    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                ) {
                    // many previews are white, for the dark page they will stand on
                    Box(Modifier.size(96.dp, 76.dp).background(css(look.panel), RoundedCornerShape(10.dp)).padding(6.dp), Alignment.Center) { preview?.let { Image(it, null, Modifier.widthIn(max = 84.dp).heightIn(max = 64.dp)) } }
                    Column(Modifier.weight(1f)) {
                        Txt(widgets.name(info), 15.5f, ink, weight = FontWeight.W700)
                        Txt("${size.first} × ${size.second}", 14f, ink)
                    }
                }
            }
        }
    }
