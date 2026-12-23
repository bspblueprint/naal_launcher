package com.bspblueprint.naal.ui

import android.appwidget.AppWidgetProviderInfo
import android.widget.Toast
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.apps.App
import com.bspblueprint.naal.apps.Apps
import com.bspblueprint.naal.apps.Place
import com.bspblueprint.naal.apps.Seat
import com.bspblueprint.naal.apps.Tile
import com.bspblueprint.naal.apps.Widgets
import com.bspblueprint.naal.calendar.CalendarData
import com.bspblueprint.naal.calendar.Kolam
import com.bspblueprint.naal.calendar.TamilCalendar
import com.bspblueprint.naal.scene.Scene
import com.bspblueprint.naal.scene.ScenePainter
import com.bspblueprint.naal.stage.Frames
import com.bspblueprint.naal.stage.Perch
import com.bspblueprint.naal.stage.Stage
import com.bspblueprint.naal.talk.Act
import com.bspblueprint.naal.talk.Room
import com.bspblueprint.naal.update.UpdateState
import com.bspblueprint.naal.update.Updater
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

enum class Panel { NONE, WORDS, SETTINGS, WIDGETS }

/** The pages from left to right: the month, the street with the clock and the sheet, and after it the pages of apps. */
private const val MONTH = 0
private const val STREET = Stage.STREET
private const val APPS = 2
private enum class Drag { NONE, DRAWER, TEAR }

/** The whole home screen: clock, tear-off calendar, the street, the apps, and the panels that slide over them. */
@Composable
fun Home(
    store: Store, apps: Apps, widgets: Widgets, updater: Updater, stage: Stage, frames: Frames, painter: ScenePainter, now: LocalDateTime, resumed: Boolean,
    homePressed: Flow<Unit>, settingsAsked: MutableSharedFlow<Unit>, onSay: (String) -> Unit, onBoy: () -> Unit, onAct: suspend (Act) -> Boolean,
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

    // there is always a page for apps, and an empty one more at the end while an app is being carried
    val hands = remember { Hands() }
    val desk = remember(store.home, store.pagesNow) { store.desk }
    val pager = rememberPagerState(STREET) { APPS + maxOf(1, store.desk.pages.size + if (hands.carry?.moved == true) 1 else 0) }
    val spots = remember { Spots() }
    // the month is worked out once the street has settled, so that neither the start nor the first swipe is held up
    val monthReady by produceState(false) { delay(4000); value = true }

    val turn = PagerDefaults.flingBehavior(pager, snapPositionalThreshold = .3f)
    val quick = with(LocalDensity.current) { 500.dp.toPx() }
    /**
     * On a busy phone the last part of a quick swipe arrives late, and the pager takes that for a finger that had stopped, and
     * turns back. So the speed is then that of the whole swipe, from where the finger came down to where it was lifted.
     */
    val turning = remember(turn, quick) {
        object : TargetedFlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float, onRemainingDistanceUpdated: (Float) -> Unit): Float {
                val whole = hands.speed
                val v = if (abs(initialVelocity) < quick && abs(whole) > quick) whole else initialVelocity
                android.util.Log.d("Touch", "fling $initialVelocity whole $whole quick $quick at ${pager.currentPage}+${pager.currentPageOffsetFraction}")
                return with(turn) { performFling(v, onRemainingDistanceUpdated) }.also { android.util.Log.d("Touch", "fling left $it at ${pager.currentPage}+${pager.currentPageOffsetFraction}") }
            }
        }
    }

    fun slide(to: Float) = scope.launch { drawer.animateTo(to, tween(280, easing = FastOutSlowInEasing)) }
    fun closeAll() { panel = Panel.NONE; slide(0f); ahead = 0; hands.menu = null; hands.sizing = null; if (pager.currentPage != STREET) scope.launch { pager.animateScrollToPage(STREET) } }

    LaunchedEffect(pager.settledPage) { android.util.Log.d("Touch", "settled on ${pager.settledPage}") }
    LaunchedEffect(Unit) { homePressed.collect { closeAll() } }
    LaunchedEffect(Unit) { settingsAsked.collect { panel = Panel.SETTINGS; settingsAsked.resetReplayCache() } }
    LaunchedEffect(pager.settledPage) { hands.sizing = null }
    // he comes along to every page
    val showing = resumed && panel == Panel.NONE && drawer.value < .02f
    LaunchedEffect(showing, pager.settledPage) { if (showing) stage.shown(pager.settledPage) else stage.hidden() }
    LaunchedEffect(Unit) {
        stage.act = { a ->
            when (a) {
                // these end what he is doing, so they don't wait for him
                is Act.Go -> { when (a.to) { Room.CALENDAR -> scope.launch { pager.animateScrollToPage(MONTH) }; Room.PAGES -> scope.launch { pager.animateScrollToPage(APPS) }; Room.APPS -> slide(1f); Room.SETTINGS -> panel = Panel.SETTINGS }; true }
                is Act.Black -> { store.black = a.on; true }
                else -> onAct(a)
            }
        }
    }
    val view = LocalView.current
    DisposableEffect(stage.telling) {
        view.keepScreenOn = stage.telling // a story lasts longer than the screen would
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(now) { if (showing) stage.minute() }
    // Back never leaves the home screen
    BackHandler { if (hands.sizing != null) hands.sizing = null else if (panel != Panel.NONE) panel = Panel.NONE else if (drawer.value > 0f) slide(0f) else if (pager.currentPage != STREET) scope.launch { pager.animateScrollToPage(STREET) } else ahead = 0 }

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

    val context = LocalContext.current
    /** Where an empty spot was held, which opens the menu of the home screen. */
    var held by remember { mutableStateOf<Offset?>(null) }
    val hold = { if (hands.carry == null) held = hands.finger }
    fun tell(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    fun add(app: App) {
        store.desk = store.desk.add(app.key, spots.slots, spots.cells)
        (store.desk.find(app.key) as? Place.Cell)?.let { tell("Added to page ${it.page + 2}") }
    }
    // Naal's settings no longer have a button up there
    LaunchedEffect(drawer.value > .98f) { if (drawer.value > .98f && !store.settingsTold) { store.settingsTold = true; tell("Naal’s settings: hold an empty spot on the home screen.") } }
    widgets.placed = { page ->
        if (page == null) tell("This widget couldn’t be added.") else scope.launch { pager.animateScrollToPage(page + APPS) }
    }
    fun drop(c: Carry) {
        val to = spots.at(c, pager.currentPage) ?: return
        if (to == Place.Drawer && c.from == Place.Drawer) return
        if (to == Place.Drawer) Tile.of(c.key)?.let { widgets.remove(it); return }
        val next = store.desk.move(c.key, to, spots.slots, spots.cells)
        if (next == null) { tell(if (to is Place.Dock) "Widgets go on the pages to the right." else "There is no room here. Take it to the edge of the screen for another page."); return }
        store.desk = next
        // a page before this one may have gone away
        (next.find(c.key) as? Place.Cell)?.let { if (it.page + APPS != pager.currentPage) scope.launch { pager.scrollToPage(it.page + APPS) } }
    }
    // the spot under the finger; it changes far less often than the finger moves
    val target by remember { derivedStateOf { hands.carry?.takeIf { it.moved }?.let { spots.at(it, pager.currentPage) } } }
    val edge by remember {
        derivedStateOf {
            val c = hands.carry
            when { c == null || !c.moved || drawer.value > .5f -> 0; c.at.x < spots.edge -> -1; c.at.x > spots.width - spots.edge -> 1; else -> 0 }
        }
    }
    val touch = LocalHapticFeedback.current
    LaunchedEffect(edge) {
        while (edge != 0) {
            delay(450)
            val to = pager.currentPage + edge
            if (to !in STREET until pager.pageCount) break
            touch.performHapticFeedback(HapticFeedbackType.LongPress)
            pager.animateScrollToPage(to)
            delay(450)
        }
    }

    val plain = LocalDensity.current.density
    Box(
        Modifier.fillMaxSize().background(brush(look.bg) ?: SolidColor(css(look.ink))).onGloballyPositioned { height = it.size.height.toFloat().coerceAtLeast(1f); spots.width = it.size.width.toFloat(); spots.edge = 34 * plain }
            .pointerInput(Unit) {
                // an app that is held follows the finger from here, whatever page or panel is under it
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        val c = e.changes.firstOrNull() ?: continue
                        hands.finger = c.position
                        if (c.pressed && !c.previousPressed) { hands.cameDown = c.position.x; hands.cameDownAt = c.uptimeMillis }
                        hands.speed = (hands.cameDown - c.position.x) * 1000 / (c.uptimeMillis - hands.cameDownAt).coerceAtLeast(1)
                        hands.down = e.changes.any { it.pressed }
                        android.util.Log.d("Touch", "root ${e.type} ${c.position.x.toInt()} t ${c.uptimeMillis} late ${android.os.SystemClock.uptimeMillis() - c.uptimeMillis} hist ${c.historical.size} page ${pager.currentPage}+${pager.currentPageOffsetFraction} scroll ${pager.isScrollInProgress}")
                        val held = hands.carry ?: continue
                        held.at = c.position
                        if (!held.moved && (c.position - held.start).getDistance() > viewConfiguration.touchSlop) { held.moved = true; if (drawer.value > 0f) slide(0f); if (pager.currentPage < STREET) scope.launch { pager.scrollToPage(STREET) } }
                        e.changes.forEach { it.consume() }
                        if (!hands.down) { if (held.moved) drop(held) else hands.menu = held.key to held.from; hands.carry = null }
                    }
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (panel != Panel.NONE || drawer.value > .02f || fall.isRunning || pager.currentPage == MONTH) return@awaitEachGesture
                    var kind = Drag.NONE
                    val first: PointerInputChange = awaitTouchSlopOrCancellation(down.id) { c, over ->
                        kind = when {
                            abs(over.y) < abs(over.x) -> Drag.NONE
                            // a list in a widget moves up and down by itself
                            over.y < 0 -> if (pager.currentPage >= APPS && widgets.scrolls(down.position.x, down.position.y)) Drag.NONE else Drag.DRAWER
                            pager.currentPage == STREET && sheetArea.contains(down.position) -> Drag.TEAR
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
                Column(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onLongPress = { hold() }) }) {
                    val carry = hands.carry?.takeIf { it.moved }
                    if (carry != null) Bin(carry.from != Place.Drawer, target == Place.Drawer, look, Modifier.height(if (short) 60.dp else 72.dp).onGloballyPositioned { spots.top = it.boundsInRoot().bottom })
                    else Row(Modifier.fillMaxWidth().height(if (short) 60.dp else 72.dp).padding(start = 18.dp, end = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Txt("${if (now.hour % 12 == 0) 12 else now.hour % 12}:%02d".format(now.minute), if (short) 36f else 41f, ink, weight = FontWeight.W700, family = Baloo, line = 1f, maxLines = 1)
                            Column(Modifier.padding(start = 10.dp)) {
                                Txt(CalendarData.hours[part].ta, 14.5f, ink, weight = FontWeight.W600, line = 1.2f, maxLines = 1)
                                Txt(CalendarData.hours[part].en, 14.5f, ink, weight = FontWeight.W600, line = 1.2f, maxLines = 1)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            if (ahead > 0) Pill("இன்று", css(look.word), css(look.wordTitle)) { ahead = 0 }
                            if (updater.state is UpdateState.Found || updater.state is UpdateState.Asking) Pill("Update", css(look.tab), css(look.tabText)) { updater.first = true; panel = Panel.SETTINGS }
                            if (store.wordOfDay) Pill(if (store.learned.size == 1) "1 word" else "${store.learned.size} words", css(look.tab), css(look.tabText)) { panel = Panel.WORDS }
                        }
                    }
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        spots.slots = if (short) 4 else 8
                        HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 2, flingBehavior = turning) { page ->
                            if (page == MONTH) Box(Modifier.fillMaxSize()) {
                                MonthPage(look, today, date, monthReady || pager.isScrollInProgress, pager.settledPage == MONTH, TAB + DOTS)
                                Guest(stage, MONTH, FULL, store.black, onBoy)
                            }
                            else if (page >= APPS) AppPage(page - APPS, desk.pages.getOrElse(page - APPS) { emptyMap() }, look, date, apps, widgets, store, hands, spots, target, stage, onBoy, hold, { panel = Panel.WIDGETS }) { slide(1f) }
                            else Column(Modifier.fillMaxSize()) {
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
                                Dock(look, date, scene, apps, store, hands, spots, target)
                            }
                        }
                        Foot(look, date, pager.currentPage, pager.pageCount, Modifier.align(Alignment.BottomCenter), { scope.launch { pager.animateScrollToPage(it) } }, { panel = Panel.SETTINGS }) { slide(1f) }
                    }
                }
            }
        }
        // the panels follow the phone's text size, up to where four apps still fit side by side
        CompositionLocalProvider(LocalDensity provides Density(plain, min(1.3f, LocalDensity.current.fontScale))) {
        if (drawer.value > 0f) Box(Modifier.fillMaxSize().graphicsLayer { translationY = (1 - drawer.value) * size.height }) {
            Drawer(apps, store, look, hands, ::add, drawer.value > .02f, scroll) { slide(0f) }
        }
        AnimatedVisibility(panel != Panel.NONE, enter = slideInVertically(tween(280)) { it }, exit = slideOutVertically(tween(260)) { it }) {
            // keep showing the same panel while it slides away
            var last by remember { mutableStateOf(panel) }
            if (panel != Panel.NONE) last = panel
            when (last) {
                Panel.WORDS -> WordsPanel(store, look) { panel = Panel.NONE }
                Panel.WIDGETS -> WidgetsPanel(look, widgets, { spots.span(it, widgets) }, { info, (w, h) ->
                    panel = Panel.NONE
                    slide(0f)
                    widgets.add(info, w, h, (pager.currentPage - APPS).coerceAtLeast(0), spots.cells)
                }) { panel = Panel.NONE }
                else -> SettingsPanel(store, updater, stage.voice, look, now, { stage.next = Stage.Next.WATER; closeAll() }, { panel = Panel.WIDGETS }) { panel = Panel.NONE }
            }
        }
        }
        held?.let { p ->
            Box(Modifier.offset { IntOffset(p.x.roundToInt(), p.y.roundToInt()) }) {
                DropdownMenu(true, { held = null }) {
                    DropdownMenuItem({ Txt("Naal settings", 16f, Color.Unspecified) }, { held = null; panel = Panel.SETTINGS })
                    DropdownMenuItem({ Txt("Add a widget", 16f, Color.Unspecified) }, { held = null; panel = Panel.WIDGETS })
                    DropdownMenuItem({ Txt("Open all apps", 16f, Color.Unspecified) }, { held = null; slide(1f) })
                }
            }
        }
        hands.carry?.takeIf { it.moved }?.let { c ->
            val icon by produceState<ImageBitmap?>(null, c.key) { value = c.app?.let { apps.icon(it) } ?: Tile.of(c.key)?.let { widgets.picture(it.id) } }
            if (c.app == null) icon?.let { Image(it, null, Modifier.size((it.width / plain).dp, (it.height / plain).dp).graphicsLayer { translationX = c.at.x - size.width / 2; translationY = c.at.y - size.height / 2; alpha = .85f }) }
            else icon?.let { Image(it, null, Modifier.size(60.dp).graphicsLayer { translationX = c.at.x - size.width / 2; translationY = c.at.y - size.height * .7f; shadowElevation = 0f }) }
        }
    }
}

/** Where things are on the screen while an app is carried, in pixels of the home screen. */
private class Spots {
    var width = 1f
    var edge = 1f
    /** Below this the pages begin; above it an app is let go to take it off the home screen. */
    var top = 0f
    /** How many apps fit under the street, and on a page. */
    var slots = Store.HOME_SLOTS
    var cells = 24
    var dock = Rect.Zero
    var rows = 1
    val grids = HashMap<Int, Rect>()

    /** How many spots this widget asks for on these pages. */
    fun span(info: AppWidgetProviderInfo, widgets: Widgets): Pair<Int, Int> {
        val r = grids.values.firstOrNull() ?: Rect(0f, 0f, width, width * 1.5f)
        return widgets.span(info, r.width / 4, r.height / (cells / 4), cells / 4)
    }

    /** A widget is held by its middle, and its place is that of its top left spot. */
    fun at(c: Carry, page: Int): Place? {
        val r = grids[page - APPS]?.takeIf { c.app == null } ?: return at(c.at, page)
        if (c.at.y < top) return Place.Drawer
        val rows = cells / 4
        val x = ((c.at.x - r.left) / r.width * 4 - c.w / 2f).roundToInt().coerceIn(0, 4 - c.w)
        val y = ((c.at.y - r.top) / r.height * rows - c.h / 2f).roundToInt().coerceIn(0, (rows - c.h).coerceAtLeast(0))
        return Place.Cell(page - APPS, y * 4 + x)
    }

    private fun at(p: Offset, page: Int): Place? {
        fun cell(r: Rect, rows: Int) = ((p.y - r.top) / r.height * rows).toInt().coerceIn(0, rows - 1) * 4 + ((p.x - r.left) / r.width * 4).toInt().coerceIn(0, 3)
        if (p.y < top) return Place.Drawer
        if (page < APPS) return if (page == STREET && p.y in dock.top..dock.bottom) Place.Dock(cell(dock, rows)) else null
        val r = grids[page - APPS] ?: return null
        return if (p.y <= r.bottom) Place.Cell(page - APPS, cell(r, cells / 4)) else null
    }
}

/** How high the month's tab is, and the dots over it. */
private val TAB = 44.dp
private val DOTS = 13.dp

/** The day's own kolam behind the apps, and under the street a soft reflection of it. */
@Composable
private fun BoxScope.Ground(date: LocalDate, scene: Scene?, black: Boolean) {
    val path = remember(date) { PathParser().parsePathString(Kolam.path(date)).toPath() }
    if (!black && scene != null) scene.let { Image(it.reflection, null, Modifier.matchParentSize().alpha(.36f), contentScale = ContentScale.FillBounds) }
    // kept as a picture: these many small curves are slow to draw again each time something above them moves
    Canvas(Modifier.matchParentSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val k = (if (scene != null) 300.dp.toPx() else size.width * .94f) / 172
        translate(size.width / 2 - 86 * k, size.height / 2 - 92 * k) {
            scale(k, k, Offset.Zero) {
                translate(6f, 6f) {
                    drawPath(path, Gold, alpha = if (black) .16f else .3f, style = Stroke(1.6f))
                    for ((x, y) in Kolam.dots) drawCircle(Gold, 1.9f, Offset(x, y), alpha = if (black) .16f else .3f)
                }
            }
        }
    }
}

/** The spot a carried app would go to. */
private fun Modifier.aim(on: Boolean) = if (on) background(Gold.copy(alpha = .28f), RoundedCornerShape(16.dp)).border(1.5.dp, Gold, RoundedCornerShape(16.dp)) else this

/** The apps under the street. */
@Composable
private fun Dock(look: Look, date: LocalDate, scene: Scene?, apps: Apps, store: Store, hands: Hands, spots: Spots, aim: Place?) {
    val ink = css(look.panelText)
    Box(Modifier.fillMaxWidth().background(css(look.panel)).clipToBounds()) {
        Ground(date, scene, store.black)
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = TAB + DOTS), horizontalAlignment = Alignment.CenterHorizontally) {
            val home = store.home.orEmpty().mapNotNull { apps.byKey[it] }.take(spots.slots)
            val rows = ((home.size + 3) / 4).coerceAtLeast(1)
            Column(Modifier.fillMaxWidth().padding(10.dp, 12.dp, 10.dp, 5.dp).onGloballyPositioned { spots.dock = it.boundsInRoot(); spots.rows = rows }, Arrangement.spacedBy(7.dp)) {
                for (row in 0 until rows) if (home.isNotEmpty()) Row(Modifier.fillMaxWidth()) {
                    for (i in row * 4 until row * 4 + 4) {
                        val a = home.getOrNull(i)
                        val here = Modifier.weight(1f).aim(aim == Place.Dock(i))
                        if (a != null) AppIcon(a, apps, store.names, ink, hands, Place.Dock(i), true, {}, { store.desk = store.desk.without(a.key) }, here) else Box(here.height(if (aim == Place.Dock(i)) 74.dp else 1.dp))
                    }
                }
                if (home.isEmpty()) Txt("Swipe up for all apps, then hold one to add it here.", 15f, ink, Modifier.padding(10.dp, 22.dp))
            }
        }
    }
}

/** A page of apps and widgets after the street, on the month's color. Each stays in the spot where it was put. */
@Composable
private fun AppPage(page: Int, cells: Map<Int, String>, look: Look, date: LocalDate, apps: Apps, widgets: Widgets, store: Store, hands: Hands, spots: Spots, aim: Place?, stage: Stage, onBoy: () -> Unit, onHold: () -> Unit, onWidget: () -> Unit, onAll: () -> Unit) {
    val ink = css(look.panelText)
    Box(Modifier.fillMaxSize().background(css(look.panel)).clipToBounds()) {
        Ground(date, null, store.black)
        BoxWithConstraints(Modifier.fillMaxSize().navigationBarsPadding().padding(10.dp, 10.dp, 10.dp, TAB + DOTS + 4.dp).onGloballyPositioned { spots.grids[page] = it.boundsInRoot() }) {
            val rows = (maxHeight / 92.dp).toInt().coerceIn(3, 6)
            LaunchedEffect(rows) { spots.cells = rows * 4; val d = store.desk; d.fit(rows * 4).let { if (it != d) store.desk = it } }
            val w = maxWidth / 4
            val h = maxHeight / rows
            fun spot(cell: Int, across: Int = 1, down: Int = 1) = Modifier.offset(w * (cell % 4), h * (cell / 4)).size(w * across, h * down)
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onLongPress = { onHold() }) { hands.sizing = null } })
            (aim as? Place.Cell)?.takeIf { it.page == page }?.let { a -> hands.carry?.let { Box(spot(a.cell, it.w, it.h).aim(true)) } }
            for ((cell, key) in cells) {
                val place = Place.Cell(page, cell)
                val tile = Tile.of(key)
                if (tile != null) key(tile.id) { WidgetBox(tile, place, rows, w, h, look, widgets, store, hands, spot(cell, tile.w, tile.h)) }
                else apps.byKey[key]?.let { a -> key(key) { Box(spot(cell), Alignment.Center) { AppIcon(a, apps, store.names, ink, hands, place, true, {}, { store.desk = store.desk.without(a.key) }) } } }
            }
            if (cells.isEmpty()) Column(Modifier.align(Alignment.Center).padding(horizontal = 24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                if (hands.carry?.moved == true) Txt("Let go here to put it on this page", 16f, ink, weight = FontWeight.W600, align = TextAlign.Center)
                else {
                    Txt("Your apps go here. Open all apps, hold one, and drag it to where you want it.", 16f, ink, weight = FontWeight.W600, align = TextAlign.Center)
                    Pill("Open all apps", css(look.tab), css(look.tabText), onClick = onAll)
                    Pill("Add a widget", css(look.tab), css(look.tabText), onClick = onWidget)
                }
            }
        }
        val taken = remember(cells, apps.byKey) {
            val icons = cells.filterValues { it in apps.byKey }.keys
            icons to icons + cells.flatMap { (cell, key) -> Tile.of(key)?.let { t -> (0 until t.h).flatMap { y -> (0 until t.w).map { x -> cell + y * 4 + x } } }.orEmpty() }
        }
        Guest(stage, page + APPS, taken, store.black, onBoy)
    }
}

/** No free spot at all: he sits at the bottom. */
private val FULL = emptySet<Int>() to (0 until 40).toSet()

/** The boy on a page other than the street, in a spot where he covers nothing. [cells] are the spots with an app, and all that are taken. */
@Composable
private fun Guest(stage: Stage, page: Int, cells: Pair<Set<Int>, Set<Int>>, black: Boolean, onBoy: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize().navigationBarsPadding()) {
    val wide = maxWidth.value
    val high = maxHeight.value
    val grid = high - 14 - (TAB + DOTS).value
    val rows = (grid / 92).toInt().coerceIn(3, 6)
    val w = (wide - 20) / 4
    val h = grid / rows
    val visit = stage.visit(page)
    val seat = remember(cells, rows, visit) { Seat.of(cells.second, cells.first, rows * 4, visit) }
    val x = if (seat.kind == Seat.Kind.FOOT) (wide * .12f).coerceAtLeast(36f) else 10 + w * (seat.cell % 4 + .5f)
    val top = 10 + h * (seat.cell / 4)
    val (feet, size) = when (seat.kind) {
        Seat.Kind.STAND -> top + 2 * h - 6 to minOf(2.25f * h, 2.7f * w, 215f)
        Seat.Kind.ICON -> top + h + ((h - 74) / 2).coerceAtLeast(0f) + 5 to minOf(h / .6f, 1.9f * w, 165f)
        Seat.Kind.FREE -> top + h - 8 to minOf(h / .6f, 1.9f * w, 165f)
        Seat.Kind.FOOT -> high - 5 to 104f
    }
    val reach = when (seat.kind) {
        Seat.Kind.STAND -> Rect(x - w / 2, top, x + w / 2, top + 2 * h)
        Seat.Kind.FOOT -> Rect(x - 32, high - 62, x + 32, high)
        else -> Rect(x - w / 2, top, x + w / 2, top + h)
    }
    val left = x > wide / 2
    val other = if (left) wide * .25f else wide * .74f
    SideEffect {
        val world = size / 1.3f
        stage.perches[page] = Perch(seat.kind != Seat.Kind.STAND, x / world + .42f, (wide - x) / world + .42f)
        if (stage.page == page) { stage.guestLeft = left; stage.guestStart = (if (left) other else wide - other) / (world * 1.15f) + .42f }
    }
    // something was put where he was
    var before by remember { mutableStateOf(visit to seat) }
    LaunchedEffect(visit, seat) { val moved = before.first == visit && before.second != seat; before = visit to seat; if (moved) stage.moved(page) }
    if (stage.page == page) People(stage, x, other, feet, size, null, black, true, onBoy, reach)
}

/** The month's tab, which opens all apps, and a dot for each page. */
@Composable
private fun Foot(look: Look, date: LocalDate, page: Int, pages: Int, modifier: Modifier, onPage: (Int) -> Unit, onSettings: () -> Unit, onAll: () -> Unit) {
    val tamil = remember(date) { TamilCalendar.tamil(date) }
    val month = TamilCalendar.monthName(tamil.month)
    val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    val ink = css(look.panelText)
    Column(modifier.navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.height(DOTS).semantics {
                contentDescription = when (page) { MONTH -> "Month page"; STREET -> "Home page"; else -> "Apps page ${page - APPS + 1} of ${pages - APPS}" }
                // for people who can't swipe between the pages
                customActions = listOf("Tamil month calendar" to MONTH, "Home page" to STREET, "Apps page" to APPS).filter { it.second != page }.map { (name, to) -> CustomAccessibilityAction(name) { onPage(to); true } } +
                    CustomAccessibilityAction("Naal settings") { onSettings(); true }
            }, Arrangement.spacedBy(7.dp), Alignment.CenterVertically,
        ) {
            repeat(pages) { Box(Modifier.size(if (it == page) 8.dp else 6.dp).background(if (it == page) Gold else ink.copy(alpha = .5f), CircleShape)) }
        }
        Box(Modifier.height(TAB), Alignment.BottomCenter) {
            Txt(
                "${month.ta} • ${month.en}", 17f, css(look.tabText),
                Modifier.background(css(look.tab), shape).border(1.5.dp, Gold, shape).clickable(onClickLabel = "All apps", onClick = onAll).padding(26.dp, 6.dp, 26.dp, 8.dp),
                FontWeight.W700, Baloo, maxLines = 1,
            )
        }
    }
}

/** Takes the place of the clock while an app is carried. */
@Composable
private fun Bin(remove: Boolean, on: Boolean, look: Look, modifier: Modifier) =
    Box(modifier.fillMaxWidth().padding(14.dp, 6.dp), Alignment.Center) {
        val shape = RoundedCornerShape(22.dp)
        Txt(
            if (remove) "Take off the home screen" else "Leave it out", 15.5f, if (on) Color.White else css(look.tabText),
            Modifier.fillMaxWidth().background(if (on) Color(0xFFB3261E) else css(look.tab), shape).border(1.5.dp, Gold, shape).padding(14.dp, 11.dp), FontWeight.W700, align = TextAlign.Center, maxLines = 1,
        )
    }
