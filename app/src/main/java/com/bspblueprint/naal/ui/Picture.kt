package com.bspblueprint.naal.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.bspblueprint.naal.calendar.Mood
import com.bspblueprint.naal.calendar.TamilCalendar
import com.bspblueprint.naal.calendar.Tip
import com.bspblueprint.naal.scene.Scene
import com.bspblueprint.naal.scene.ScenePainter
import com.bspblueprint.naal.stage.Bubble
import com.bspblueprint.naal.stage.Frames
import com.bspblueprint.naal.stage.Lamp
import com.bspblueprint.naal.stage.Perch
import com.bspblueprint.naal.stage.Stage
import com.bspblueprint.naal.talk.Who
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

private const val WIDE = 1000f
private const val HIGH = 551f
/** The people's pictures are 1.3 units of their 3D world wide, with the feet this far down. */
private const val WORLD = 1.3f
private const val FEET = .921f

private val skies = listOf(
    listOf(0xFF1C1F55, 0xFFD9789A, 0xFFB98A6A), listOf(0xFF4F9FD8, 0xFFFFE9B8, 0xFFC9A070), listOf(0xFF1F7FD6, 0xFFBFE6FA, 0xFFC9A070),
    listOf(0xFF4F8FC0, 0xFFFFD58A, 0xFFB98A5A), listOf(0xFF2A1A58, 0xFFE8586A, 0xFF7A4A4A), listOf(0xFF040820, 0xFF1F3270, 0xFF2A2A44),
)

/** The street for this day and hour, the boy who lives in it, and what he says. */
@Composable
fun Picture(
    date: LocalDate, part: Int, tip: Tip?, stage: Stage, frames: Frames, painter: ScenePainter, black: Boolean,
    onScene: (Scene) -> Unit, onBoy: () -> Unit, modifier: Modifier = Modifier,
) = BoxWithConstraints(modifier) {
    val density = LocalDensity.current
    val w = maxWidth.value
    val h = maxHeight.value
    val unit = max(h / HIGH, w / WIDE)
    var scene by remember { mutableStateOf<Scene?>(null) }
    val scale = ((unit * density.density * 10).roundToInt() / 10f).coerceIn(1f, 2.4f)
    LaunchedEffect(date, part, scale) { painter.get(date, part, scale)?.let { scene = it; onScene(it) }; stage.streetReady = true }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(skies[part].map { Color(it) })))
    Crossfade(scene, animationSpec = tween(800), label = "scene") { s ->
        if (s != null) Image(s.image, null, Modifier.fillMaxSize().clipToBounds(), BiasAlignment(.12f, 0f), ContentScale.Crop)
    }

    // where people stand, in dp, using the same crop as the picture
    val top = (HIGH - h / unit) / 2
    val feet = (524 - top) * unit
    val canvas = (285 * unit).coerceIn(150f, max(150f, h))
    val world = canvas / WORLD
    val boyAt = max(w * .25f, canvas * .33f)
    val guestAt = w * .71f
    val wet = remember(date) { TamilCalendar.isWet(date) }
    val light = remember(part, wet) { daylight(part, wet) }
    val lampOff by produceState<ImageBitmap?>(null) { value = frames.one("lampoff") }
    val lampLit by produceState<ImageBitmap?>(null) { value = frames.one("lampon") }
    val bedImage by produceState<ImageBitmap?>(null) { value = frames.one("bed") }

    val here = stage.page == Stage.STREET
    SideEffect {
        stage.room = ((w * .72f - boyAt) / world).coerceAtLeast(.2f)
        stage.perches[Stage.STREET] = Perch(false, boyAt / world + .42f, (w - boyAt) / world + .42f)
        if (here) { stage.guestLeft = false; stage.guestStart = (w - guestAt) / (world * 1.15f) + .42f }
    }
    Canvas(Modifier.fillMaxSize().graphicsLayer { clip = true }) {
        fun at(image: ImageBitmap?, filter: ColorFilter?, alpha: Float = 1f) { if (image != null && alpha > 0f) person(image, boyAt.dp.toPx(), feet.dp.toPx(), canvas.dp.toPx(), filter, alpha, false) }
        if (here) at(bedImage, light, stage.bed)
        if (stage.lamp != Lamp.NONE) {
            at(if (stage.lamp == Lamp.LIT) lampLit else lampOff, if (stage.lamp == Lamp.LIT) null else light)
            if (stage.lamp == Lamp.LIT) {
                val c = Offset((boyAt + .372f * world).dp.toPx(), (feet - .1f * world).dp.toPx())
                val r = (.55f * world).dp.toPx()
                drawCircle(Brush.radialGradient(listOf(Color(0x99FFB347), Color(0x33FF9A3C), Color.Transparent), c, r), r, c, blendMode = BlendMode.Screen)
            }
        }
    }
    if (here) People(stage, boyAt, guestAt, feet, canvas, light, black, false, onBoy)
    if ((!here || stage.bubble == null) && tip != null) {
        val back = when (tip.mood) { Mood.WARN -> Color(0xEB9A1C16); Mood.GOOD -> Color(0xEB1E6A35); Mood.PLAIN -> Color(0xD91B1420) }
        Txt(tip.text, 13.5f, Color.White, Modifier.padding(8.dp).background(back, RoundedCornerShape(14.dp)).padding(11.dp, 4.dp), FontWeight.W600)
    }
}

/**
 * The boy in his spot, whoever came to answer, and what they say. [over] puts the words just above their heads, for the pages of
 * apps; on the street they fill the sky. All numbers are in dp of the box this stands in.
 */
@Composable
fun BoxWithConstraintsScope.People(stage: Stage, boyAt: Float, guestAt: Float, feet: Float, canvas: Float, light: ColorFilter?, black: Boolean, over: Boolean, onBoy: () -> Unit, reach: Rect? = null) {
    val world = canvas / WORLD
    // drawing reads the frame, and the people have a layer of their own, so a moving person redraws nothing else
    Canvas(Modifier.fillMaxSize().graphicsLayer { clip = true }) {
        stage.boy.image?.let { person(it, (boyAt + stage.boy.x * world).dp.toPx(), feet.dp.toPx(), canvas.dp.toPx(), light, 1f, stage.boy.mirrored) }
        stage.guestWho?.let { who -> stage.guest.image?.let { person(it, (guestAt + stage.guest.x * world * 1.15f).dp.toPx(), feet.dp.toPx(), (canvas * grown(who)).dp.toPx(), light, 1f, stage.guest.mirrored) } }
    }
    // the boy can be tapped wherever he is; on a page of apps only in his own free spot, so that no app is covered
    val quiet = remember { MutableInteractionSource() }
    Box(
        (if (reach != null) Modifier.offset(reach.left.dp, reach.top.dp).size(reach.width.dp, reach.height.dp)
        else Modifier.offset { IntOffset((boyAt + stage.boy.x * world - canvas * .32f).dp.roundToPx(), (feet - canvas * .88f).dp.roundToPx()) }.size((canvas * .64f).dp, (canvas * .92f).dp))
            .clickable(quiet, null, onClick = onBoy).semantics { contentDescription = "Talk to him" },
    )
    stage.bubble?.let { b -> SpeechBubble(b, black, stage, feet - canvas * grown(b.who) * .82f, if (b.who == Who.BOY) boyAt + stage.boy.x * world else guestAt, over) }
}

private fun grown(who: Who) = when (who) { Who.BOY -> 1f; Who.THATHA -> 1.2f; else -> 1.12f }

private fun DrawScope.person(image: ImageBitmap, x: Float, feet: Float, size: Float, filter: ColorFilter?, alpha: Float, mirrored: Boolean) {
    val s = size.roundToInt()
    scale(if (mirrored) -1f else 1f, 1f, Offset(x, feet)) {
        drawImage(
            image, IntOffset.Zero, IntSize(image.width, image.height), IntOffset((x - size / 2).roundToInt(), (feet - size * FEET).roundToInt()), IntSize(s, s),
            alpha = alpha, colorFilter = filter, filterQuality = FilterQuality.Low,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeechBubble(b: Bubble, black: Boolean, stage: Stage, head: Float, speaker: Float, over: Boolean) {
    val paper = if (black) Color(0xFF141414) else Color(0xFFFFFAF0)
    val ink = if (black) Color(0xFFF3EEE4) else Color(0xFF3A1420)
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.layout { m, c ->
            // it ends above the speaker's head, so a long answer grows up over the date card and not down over the face
            val p = m.measure(c.copy(minHeight = 0, maxHeight = Constraints.Infinity))
            val y = head.dp.roundToPx() - p.height
            layout(p.width, if (over) c.maxHeight else minOf(p.height, c.maxHeight)) { p.place(0, if (over) maxOf(0, y) else minOf(0, y)) }
        }.fillMaxWidth().padding(8.dp).drawBehind {
            val x = (speaker - 8).dp.toPx().coerceIn(24.dp.toPx(), size.width - 24.dp.toPx())
            drawPath(Path().apply { moveTo(x - 11.dp.toPx(), size.height - 2); lineTo(x + 11.dp.toPx(), size.height - 2); lineTo(x + 3.dp.toPx(), size.height + 13.dp.toPx()); close() }, paper)
        }.shadow(5.dp, shape).background(paper, shape).clickable(enabled = b.kind == Bubble.Kind.TALK) { stage.close() }
            .padding(13.dp, 9.dp, 13.dp, 11.dp).semantics { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(4.dp),
    ) {
        Txt(b.title, 17.5f, ink, weight = FontWeight.W700, family = Baloo, line = 1.25f)
        if (b.body.isNotEmpty()) Txt(b.body, if (b.body.length > 220) 13.5f else 15f, ink, Modifier.heightIn(max = 210.dp).verticalScroll(rememberScrollState()), line = 1.32f)
        if (b.note.isNotEmpty()) Txt(b.note, 13.5f, if (black) Color(0xFFFF9B8F) else Color(0xFF9A1C16), weight = FontWeight.W600, line = 1.25f)
        if (b.kind == Bubble.Kind.WATER) Row(Modifier.padding(top = 4.dp).widthIn(max = 300.dp), Arrangement.spacedBy(8.dp)) {
            Pill("I drank", Color(0xFF1E6A35), Color.White, Modifier.weight(1f), Color(0xFF1E6A35)) { stage.answer(true) }
            Pill("Not now", paper, if (black) Color(0xFFFFD97A) else Color(0xFF6B3A1A), Modifier.weight(1f), Color(0xFFB98A5A)) { stage.answer(false) }
        }
        if (b.chips.isNotEmpty()) FlowRow(Modifier.padding(top = 4.dp), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) {
            for (c in b.chips) Box(
                Modifier.background(if (black) Color(0xFF2B2B2B) else Color(0xFFFBE9BD), RoundedCornerShape(20.dp)).border(1.2.dp, Gold, RoundedCornerShape(20.dp)).clickable { stage.ask(c) }.padding(13.dp, 10.dp),
            ) { Txt(c, 14f, ink, weight = FontWeight.W600, line = 1.2f) }
        }
    }
}
