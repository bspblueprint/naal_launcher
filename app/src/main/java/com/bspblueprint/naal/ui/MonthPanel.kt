package com.bspblueprint.naal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bspblueprint.naal.calendar.Moon
import com.bspblueprint.naal.calendar.TamilCalendar
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val short = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val shortYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val full = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)
private val letters = listOf("ஞா", "தி", "செ", "பு", "வி", "வெ", "ச")
/** Red for Sundays and festivals, lighter where the days sit on a dark color. */
private val Look.holiday get() = if (css(button).luminance() < .3f) Color(0xFFFF9186) else Color(0xFFC4281F)

/** The page left of the street, a whole Tamil month: the Tamil dates large, the English dates small, and the days that matter marked. Tap a day for its details. */
@Composable
fun MonthPage(look: Look, today: LocalDate, start: LocalDate, ready: Boolean, showing: Boolean, bottom: Dp, onClose: () -> Unit) {
    // once made it stays, so it isn't worked out again at each swipe
    var made by remember { mutableStateOf(false) }
    if (ready) made = true
    Column(Modifier.fillMaxSize().background(css(look.panel)).navigationBarsPadding().padding(horizontal = 16.dp)) {
        Heading("தமிழ் மாத நாட்காட்டி", "Tamil month calendar", css(look.panelText), onClose, Modifier.padding(top = 12.dp, bottom = 12.dp))
        if (made) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = bottom + 12.dp), Arrangement.spacedBy(12.dp)) { Month(look, today, start, showing) }
    }
}

@Composable
private fun Month(look: Look, today: LocalDate, start: LocalDate, showing: Boolean) {
    var day by remember(start) { mutableStateOf(start) }
    LaunchedEffect(showing) { if (!showing) day = start }
    val first = remember(day) { TamilCalendar.monthStart(day) }
    val length = remember(first) { TamilCalendar.monthLength(first) }
    val month = TamilCalendar.monthName(TamilCalendar.tamil(first).month)
    val ink = css(look.wordText)
    val title = css(look.wordTitle)
    val top = css(look.panelText)
    fun turn(by: Int) {
        val to = if (by > 0) first.plusDays(length.toLong()) else TamilCalendar.monthStart(first.minusDays(1))
        day = if (TamilCalendar.monthStart(today) == to) today else to
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Round("Previous month", { turn(-1) }) { ArrowIcon(false, top, Modifier.size(22.dp)) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Txt("${month.ta} • ${month.en}", 21f, top, weight = FontWeight.W700, family = Baloo, line = 1.2f, maxLines = 1, align = TextAlign.Center)
            Txt("${first.format(short)} – ${first.plusDays(length - 1L).format(shortYear)}", 14f, top, maxLines = 1, align = TextAlign.Center)
        }
        Round("Next month", { turn(1) }) { ArrowIcon(true, top, Modifier.size(22.dp)) }
    }
    Card(look) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row { for ((i, l) in letters.withIndex()) Txt(l, 15f, if (i == 0) look.holiday else title, Modifier.weight(1f), FontWeight.W700, align = TextAlign.Center, maxLines = 1) }
            val lead = first.dayOfWeek.value % 7
            for (week in 0..(lead + length - 1) / 7) Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (i in 0..6) {
                    val n = week * 7 + i - lead
                    if (n in 0 until length) Day(first.plusDays(n.toLong()), n + 1, look, today, day, Modifier.weight(1f)) { day = it } else Box(Modifier.weight(1f))
                }
            }
        }
    }
    val name = TamilCalendar.dayName(day)
    val sky = TamilCalendar.panchang(day)
    val times = TamilCalendar.dayTimes(day)
    Card(look) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Txt("${month.ta} ${TamilCalendar.tamil(day).day}, ${TamilCalendar.weekdayLong(day)}", 19f, title, weight = FontWeight.W700, family = Baloo, line = 1.25f)
            Txt(day.format(full), 15f, ink, weight = FontWeight.W700)
            Txt(name.name.ta + if (name.name.en.isEmpty()) "" else " • ${name.name.en}", 15f, title, weight = FontWeight.W700)
            if (TamilCalendar.isMuhurtham(day) && name.name.en != "Muhurtham day") Txt("முகூர்த்த நாள் • Muhurtham day", 15f, title, weight = FontWeight.W700)
            Txt("${sky.thithiName.ta} • ${sky.thithiName.en}, ${sky.star} star", 15f, ink)
            Txt("Nalla neram ${times.nalla.joinToString { it.text }}", 15f, ink)
            Txt("Rahu ${times.rahu.text} • Yama ${times.yama.text}", 15f, ink)
        }
    }
    val special = remember(first) { (0L until length).map { first.plusDays(it) }.mapNotNull { d -> (TamilCalendar.festival(d) ?: TamilCalendar.dayName(d).takeIf { it.moon != null }?.name)?.let { d to it } } }
    if (special.isNotEmpty()) Card(look) {
        Txt("முக்கிய நாட்கள் • Days to remember", 17f, title, weight = FontWeight.W700, family = Baloo)
        for ((d, n) in special) Row(Modifier.fillMaxWidth().clickable { day = d }.padding(vertical = 3.dp), Arrangement.spacedBy(10.dp)) {
            Txt(d.format(short), 15f, title, Modifier.weight(.26f), FontWeight.W700, maxLines = 1)
            Txt(n.ta + if (n.en.isEmpty()) "" else " • ${n.en}", 15f, ink, Modifier.weight(.74f))
        }
    }
}

@Composable
private fun Day(date: LocalDate, number: Int, look: Look, today: LocalDate, chosen: LocalDate, modifier: Modifier, onPick: (LocalDate) -> Unit) {
    val name = remember(date) { TamilCalendar.dayName(date) }
    val festival = remember(date) { TamilCalendar.festival(date) }
    val muhurtham = remember(date) { TamilCalendar.isMuhurtham(date) }
    val shape = RoundedCornerShape(10.dp)
    val isToday = date == today
    val red = festival != null || date.dayOfWeek.value == 7
    val ink = if (isToday) css(look.tabText) else if (red) look.holiday else css(look.wordText)
    Box(
        modifier.height(54.dp).clip(shape).background(css(if (isToday) look.tab else look.button)).then(if (date == chosen) Modifier.border(2.dp, Gold, shape) else Modifier)
            .clickable { onPick(date) }.clearAndSetSemantics {
                contentDescription = "$number, ${date.format(full)}, ${name.name.en}"
                selected = date == chosen
                onClick { onPick(date); true }
            },
        Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Txt("$number", 20f, ink, weight = FontWeight.W700, family = Baloo, line = 1.1f, maxLines = 1)
            Txt(if (date.dayOfMonth == 1 || number == 1) date.format(short) else "${date.dayOfMonth}", 11f, if (isToday) css(look.tabText) else css(look.wordText), line = 1.1f, maxLines = 1)
        }
        name.moon?.let { m -> Box(Modifier.align(Alignment.TopEnd).offset((-4).dp, 4.dp).size(10.dp).clip(CircleShape).background(SolidColor(if (m == Moon.FULL) Color(0xFFF7DE8B) else Color(0xFF1D1D2E))).border(1.dp, Gold, CircleShape)) }
        if (muhurtham) KalasamIcon(Modifier.align(Alignment.TopStart).offset(3.dp, 3.dp).size(12.dp))
        if (festival != null) Box(Modifier.align(Alignment.BottomCenter).offset(y = (-3).dp).size(16.dp, 2.5.dp).background(look.holiday, CircleShape))
    }
}
