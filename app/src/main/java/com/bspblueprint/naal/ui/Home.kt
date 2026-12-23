package com.bspblueprint.naal.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.apps.Apps
import com.bspblueprint.naal.calendar.CalendarData
import com.bspblueprint.naal.calendar.Kolam
import com.bspblueprint.naal.calendar.TamilCalendar
import com.bspblueprint.naal.scene.Scene
import com.bspblueprint.naal.scene.ScenePainter
import com.bspblueprint.naal.stage.Frames
import com.bspblueprint.naal.stage.Stage
import com.bspblueprint.naal.update.UpdateState
import com.bspblueprint.naal.update.Updater
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.min

enum class Panel { NONE, WORDS, MONTH, SETTINGS }
private enum class Drag { NONE, DRAWER, TEAR }

/** The whole home screen: clock, tear-off calendar, the street, the apps, and the panels that slide over them. */
@Composable
fun Home(
    store: Store, apps: Apps, updater: Updater, stage: Stage, frames: Frames, painter: ScenePainter, now: LocalDateTime, resumed: Boolean,
    homePressed: Flow<Unit>, onSay: (String) -> Unit, onBoy: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val today = now.toLocalDate()
    // one state for good, since the gestures below hold on to it; a new day starts again from today
    var ahead by remember { mutableIntStateOf(0) }
    LaunchedEffect(today) { ahead = 0 }
    val date = today.plusDays(ahead.toLong())
    val look = lookOf(remember(date) { TamilCalendar.tamil(date).month }, store.black)
    val part = TamilCalendar.part(now.hour)

    val drawer = remember { Animatable(0f) }
    var panel by remember { mutableStateOf(Panel.NONE) }
    val fall = remember { Animatable(0f) }
    var pull by remember { mutableStateOf(Offset.Zero) }
    var height by remember { mutableFloatStateOf(1f) }
    var sheetArea by remember { mutableStateOf(Rect.Zero) }
    var scene by remember { mutableStateOf<Scene?>(null) }

    fun slide(to: Float) = scope.launch { drawer.animateTo(to, tween(280, easing = FastOutSlowInEasing)) }
    fun closeAll() { panel = Panel.NONE; slide(0f); ahead = 0 }

    LaunchedEffect(Unit) { homePressed.collect { closeAll() } }
    val showing = resumed && panel == Panel.NONE && drawer.value < .02f
    LaunchedEffect(showing) { if (showing) stage.shown() else stage.hidden() }
    LaunchedEffect(now) { if (showing) stage.minute() }
    // Back never leaves the home screen
    BackHandler { if (panel != Panel.NONE) panel = Panel.NONE else if (drawer.value > 0f) slide(0f) else ahead = 0 }

    val scroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (drawer.value >= 1f || available.y >= 0 || source != NestedScrollSource.UserInput) return Offset.Zero
                scope.launch { drawer.snapTo((drawer.value - available.y / height).coerceAtMost(1f)) }
                return Offset(0f, available.y)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0 || source != NestedScrollSource.UserInput) return Offset.Zero
                scope.launch { drawer.snapTo((drawer.value - available.y / height).coerceAtLeast(0f)) }
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drawer.value >= 1f) return Velocity.Zero
                slide(if (drawer.value < .78f || available.y > 900) 0f else 1f)
                return available
            }
        }
    }

    val plain = LocalDensity.current.density
    Box(
        Modifier.fillMaxSize().background(brush(look.bg) ?: SolidColor(css(look.ink))).onGloballyPositioned { height = it.size.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (panel != Panel.NONE || drawer.value > .02f || fall.isRunning) return@awaitEachGesture
                    var kind = Drag.NONE
                    val first: PointerInputChange = awaitTouchSlopOrCancellation(down.id) { c, over ->
                        kind = when {
                            abs(over.y) < abs(over.x) -> Drag.NONE
                            over.y < 0 -> Drag.DRAWER
                            sheetArea.contains(down.position) -> Drag.TEAR
                            else -> Drag.NONE
                        }
                        if (kind != Drag.NONE) c.consume()
                    } ?: return@awaitEachGesture
                    if (kind == Drag.NONE) return@awaitEachGesture
                    val speed = VelocityTracker()
                    speed.addPosition(down.uptimeMillis, down.position)
                    speed.addPosition(first.uptimeMillis, first.position)
                    // a quick flick can arrive as one big step, so it counts from where the finger came down
                    val start = first.position - down.position
                    if (kind == Drag.DRAWER) scope.launch { drawer.snapTo((drawer.value - start.y / height).coerceIn(0f, 1f)) }
                    else pull = Offset(start.x * .4f, start.y.coerceAtLeast(0f))
                    val finished = drag(first.id) { c ->
                        speed.addPosition(c.uptimeMillis, c.position)
                        val d = c.positionChange()
                        c.consume()
                        if (kind == Drag.DRAWER) scope.launch { drawer.snapTo((drawer.value - d.y / height).coerceIn(0f, 1f)) }
                        else pull = Offset(pull.x + d.x * .4f, (pull.y + d.y).coerceAtLeast(0f))
                    }
                    // the lift can be further along than the last move, when the phone is busy
                    val end = currentEvent.changes.firstOrNull { it.id == first.id }?.position ?: down.position
                    val v = speed.calculateVelocity().y / density
                    if (kind == Drag.DRAWER) slide(if (finished && ((down.position.y - end.y) / height > .22f || v < -400)) 1f else 0f)
                    else {
                        val go = finished && ((end.y - down.position.y) / density > 90 || v > 600)
                        scope.launch {
                            fall.snapTo(0f)
                            if (go) { fall.animateTo(1f, tween(420, easing = FastOutLinearInEasing)); ahead += 1 }
                            pull = Offset.Zero
                            fall.snapTo(0f)
                        }
                    }
                }
            },
    ) {
        // the home screen is laid out like a printed page, so it keeps its own text size; the panels follow the phone's
        CompositionLocalProvider(LocalDensity provides Density(plain, 1f)) {
            BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
                val short = maxHeight < 720.dp
                val ink = css(look.ink)
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().height(if (short) 60.dp else 72.dp).padding(start = 18.dp, end = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Txt("${if (now.hour % 12 == 0) 12 else now.hour % 12}:%02d".format(now.minute), if (short) 36f else 41f, ink, weight = FontWeight.W700, family = Baloo, line = 1f, maxLines = 1)
                            Column(Modifier.padding(start = 10.dp)) {
                                Txt(CalendarData.hours[part].ta, 14.5f, ink, weight = FontWeight.W600, line = 1.2f, maxLines = 1)
                                Txt(CalendarData.hours[part].en, 14.5f, ink, weight = FontWeight.W600, line = 1.2f, maxLines = 1)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            if (ahead > 0) Pill("இன்று", css(look.word), css(look.wordTitle)) { ahead = 0 }
                            if (updater.state is UpdateState.Found) Pill("Update", css(look.tab), css(look.tabText)) { updater.first = true; panel = Panel.SETTINGS }
                            if (store.wordOfDay) Pill(if (store.learned.size == 1) "1 word" else "${store.learned.size} words", css(look.tab), css(look.tabText)) { panel = Panel.WORDS }
                            Round("Tamil month calendar", { panel = Panel.MONTH }) { CalendarIcon(ink, Modifier.size(22.dp)) }
                        }
                    }
                    val card = if (short) 148 else 156
                    Box(Modifier.fillMaxWidth().padding(14.dp, 8.dp, 14.dp, 10.dp).height((card + if (store.wordOfDay) 128 else 0).dp).onGloballyPositioned { sheetArea = it.boundsInRoot() }) {
                        Sheet(date.plusDays(1), store, card, false, onSay)
                        Sheet(date, store, card, pull.y > 14 * plain, onSay, Modifier.graphicsLayer {
                            transformOrigin = TransformOrigin(.5f, 0f)
                            val k = fall.value
                            translationX = pull.x + (50.dp.toPx() - pull.x) * k
                            translationY = pull.y + (820.dp.toPx() - pull.y) * k
                            val turn = min(12f, pull.y / plain * .06f) * if (pull.x < 0) -1 else 1
                            rotationZ = turn + (24f - turn) * k
                            alpha = 1f - .4f * k
                        })
                    }
                    Box(Modifier.fillMaxWidth().weight(1f).background(Gold).padding(vertical = 2.5.dp)) {
                        Picture(date, part, TamilCalendar.tip(date, if (ahead == 0) now.toLocalTime() else null), stage, frames, painter, store.black, { scene = it }, onBoy, Modifier.fillMaxSize())
                    }
                    Dock(look, date, scene, apps, store, if (short) 4 else 8) { slide(1f) }
                }
            }
        }
        // the panels follow the phone's text size, up to where four apps still fit side by side
        CompositionLocalProvider(LocalDensity provides Density(plain, min(1.3f, LocalDensity.current.fontScale))) {
        if (drawer.value > 0f) Box(Modifier.fillMaxSize().graphicsLayer { translationY = (1 - drawer.value) * size.height }) {
            Drawer(apps, store, look, drawer.value > .02f, scroll, { slide(0f) }) { panel = Panel.SETTINGS }
        }
        AnimatedVisibility(panel != Panel.NONE, enter = slideInVertically(tween(280)) { it }, exit = slideOutVertically(tween(260)) { it }) {
            // keep showing the same panel while it slides away
            var last by remember { mutableStateOf(panel) }
            if (panel != Panel.NONE) last = panel
            when (last) {
                Panel.WORDS -> WordsPanel(store, look) { panel = Panel.NONE }
                Panel.MONTH -> MonthPanel(look, today, date) { panel = Panel.NONE }
                else -> SettingsPanel(store, updater, stage.voice, look, now, { stage.next = Stage.Next.WATER; closeAll() }) { panel = Panel.NONE }
            }
        }
        }
    }
}

/** The apps, over a soft reflection of the street and the day's own kolam. */
@Composable
private fun Dock(look: Look, date: LocalDate, scene: Scene?, apps: Apps, store: Store, count: Int, onAll: () -> Unit) {
    val ink = css(look.panelText)
    val path = remember(date) { PathParser().parsePathString(Kolam.path(date)).toPath() }
    Box(Modifier.fillMaxWidth().background(css(look.panel)).clipToBounds()) {
        if (!store.black) scene?.let { Image(it.reflection, null, Modifier.matchParentSize().alpha(.36f), contentScale = ContentScale.FillBounds) }
        // kept as a picture: these many small curves are slow to draw again each time something above them moves
        Canvas(Modifier.matchParentSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            val k = 300.dp.toPx() / 172
            translate(size.width / 2 - 86 * k, size.height / 2 - 92 * k) {
                scale(k, k, Offset.Zero) {
                    translate(6f, 6f) {
                        drawPath(path, Gold, alpha = if (store.black) .16f else .3f, style = Stroke(1.6f))
                        for ((x, y) in Kolam.dots) drawCircle(Gold, 1.9f, Offset(x, y), alpha = if (store.black) .16f else .3f)
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            val home = apps.home().take(count)
            Column(Modifier.fillMaxWidth().padding(10.dp, 12.dp, 10.dp, 5.dp), Arrangement.spacedBy(7.dp)) {
                for (row in home.chunked(4)) Row(Modifier.fillMaxWidth()) {
                    for (a in row) AppIcon(a, apps, store.names, ink, true, {}, Modifier.weight(1f))
                    repeat(4 - row.size) { Box(Modifier.weight(1f).size(1.dp)) }
                }
                if (home.isEmpty()) Txt("Swipe up for all apps, then hold one to add it here.", 15f, ink, Modifier.padding(10.dp, 22.dp))
            }
            val tamil = remember(date) { TamilCalendar.tamil(date) }
            val month = TamilCalendar.monthName(tamil.month)
            val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            Txt(
                "${month.ta} • ${month.en}", 17f, css(look.tabText),
                Modifier.padding(top = 3.dp).background(css(look.tab), shape).border(1.5.dp, Gold, shape).clickable(onClickLabel = "All apps", onClick = onAll).padding(26.dp, 6.dp, 26.dp, 8.dp),
                FontWeight.W700, Baloo,
            )
        }
    }
}
