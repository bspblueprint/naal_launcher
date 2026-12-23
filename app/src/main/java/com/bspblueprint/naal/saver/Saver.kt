package com.bspblueprint.naal.saver

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.calendar.TamilCalendar
import com.bspblueprint.naal.scene.ScenePainter
import com.bspblueprint.naal.stage.Frames
import com.bspblueprint.naal.stage.Stage
import com.bspblueprint.naal.talk.Brain
import com.bspblueprint.naal.talk.Ear
import com.bspblueprint.naal.talk.Voice
import com.bspblueprint.naal.ui.Baloo
import com.bspblueprint.naal.ui.Picture
import com.bspblueprint.naal.ui.Txt
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val long = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)
private val soft = Color(0xFFD9D4C8)
private val gold = Color(0xFFFFD36E)

/**
 * The screen saver: the time, the Tamil date and the street for this hour, on black. Everything moves a little each minute, so nothing
 * stays long in one place on the screen, and the boy does a small thing every few minutes. He never speaks and never listens here.
 */
@Composable
fun Saver(store: Store, frames: Frames, painter: ScenePainter, voice: Voice, ear: Ear) {
    val scope = rememberCoroutineScope()
    val stage = remember { Stage(scope, store, frames, voice, ear, Brain { error("the screen saver answers nothing") }) }
    val now by produceState(LocalDateTime.now()) { while (true) { delay(60_000 - System.currentTimeMillis() % 60_000 + 30); value = LocalDateTime.now() } }
    DisposableEffect(Unit) { onDispose { stage.hidden() } }
    var begun by remember { mutableStateOf(false) }
    LaunchedEffect(now.minute) {
        stage.saver(begun && now.minute % 3 == 0)
        if (!begun) {
            // the first small thing comes as soon as the street is there
            begun = true
            withTimeoutOrNull(8000) { while (!stage.streetReady) delay(100) }
            delay(1200)
            stage.saver(true)
        }
    }
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
            val wide = maxWidth > maxHeight
            val picture = if (wide) maxHeight * .72f else maxWidth * .62f
            val free = (maxHeight - picture - if (wide) 0.dp else 230.dp).coerceAtLeast(0.dp)
            // a slow path that takes 20 minutes and never rests on one spot
            val step = now.minute % 20
            val x by animateDpAsState((step % 5 * 3 - 6).dp, tween(4000), label = "x")
            val y by animateDpAsState(if (wide) (step % 4 * 4 - 6).dp else free * (.15f + .7f * kotlin.math.abs(step - 10) / 10f), tween(4000), label = "y")
            val date = now.toLocalDate()
            val words = @Composable { m: Modifier -> Words(now, m) }
            val street = @Composable { m: Modifier -> Box(m) { Picture(date, TamilCalendar.part(now.hour), null, stage, frames, painter, true, {}, {}, Modifier.fillMaxSize()) } }
            if (wide) Row(Modifier.fillMaxSize().offset(x, y).padding(24.dp), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) { words(Modifier.weight(.4f)); street(Modifier.weight(.6f).height(picture)) }
            else Column(Modifier.fillMaxWidth().offset(x, y)) { words(Modifier.fillMaxWidth().padding(28.dp, 24.dp, 28.dp, 18.dp)); street(Modifier.fillMaxWidth().height(picture)) }
        }
    }
}

@Composable
private fun Words(now: LocalDateTime, modifier: Modifier) {
    val date = now.toLocalDate()
    val k = remember(date) { TamilCalendar.tamil(date) }
    val name = remember(date) { TamilCalendar.dayName(date) }
    Column(modifier) {
        Txt("${if (now.hour % 12 == 0) 12 else now.hour % 12}:%02d".format(now.minute), 76f, soft, weight = FontWeight.W700, family = Baloo, line = 1.05f, maxLines = 1)
        Txt("${TamilCalendar.monthName(k.month).ta} ${k.day} • ${TamilCalendar.weekday(date)}", 25f, gold, weight = FontWeight.W700, family = Baloo, line = 1.25f, maxLines = 1)
        Txt(date.format(long), 17f, soft, weight = FontWeight.W600, maxLines = 1)
        Txt(name.name.ta + if (name.name.en.isEmpty()) "" else " • ${name.name.en}", 16f, soft.copy(alpha = .8f), maxLines = 1)
    }
}
