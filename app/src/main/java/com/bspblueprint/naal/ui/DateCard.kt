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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.calendar.Moon
import com.bspblueprint.naal.calendar.TamilCalendar
import com.bspblueprint.naal.calendar.Words
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val english: Locale = Locale.forLanguageTag("en-IN")
private val long = DateTimeFormatter.ofPattern("d MMMM yyyy", english)
private val dayOfWeek = DateTimeFormatter.ofPattern("EEEE", english)

/** One sheet of the tear-off calendar: the date card, and the word of the day when it is turned on. */
@Composable
fun Sheet(date: LocalDate, store: Store, cardHeight: Int, torn: Boolean, onSay: (String) -> Unit, modifier: Modifier = Modifier) {
    val tamil = remember(date) { TamilCalendar.tamil(date) }
    val look = lookOf(tamil.month, store.black)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // a fresh card each time, since Android 11 can keep the old ragged outline
        key(torn) { DateCard(date, look, cardHeight, torn) }
        if (store.wordOfDay) WordCard(date, tamil.day, look, store, onSay, Modifier.height(120.dp))
    }
}

@Composable
private fun DateCard(date: LocalDate, look: Look, height: Int, torn: Boolean) {
    val tamil = remember(date) { TamilCalendar.tamil(date) }
    val sky = remember(date) { TamilCalendar.panchang(date) }
    val name = remember(date) { TamilCalendar.dayName(date) }
    val times = TamilCalendar.dayTimes(date)
    val month = TamilCalendar.monthName(tamil.month)
    val bar = brush(look.bar)
    val shape = if (torn) TornShape else RoundedCornerShape(16.dp)
    val ink = css(look.cardText)
    val title = css(look.title)
    Box(Modifier.fillMaxWidth().height(height.dp)) {
        Box(Modifier.fillMaxSize().shadow(5.dp, shape).clip(shape).background(brush(look.card) ?: SolidColor(Color.White)).border(1.5.dp, Gold, shape)) {
            if (bar != null) Box(Modifier.fillMaxWidth().height(18.dp).background(bar))
            Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 12.dp, top = if (bar != null) 22.dp else 8.dp, bottom = 6.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                Box(Modifier.size(94.dp, if (bar != null) 86.dp else 94.dp)) {
                    val tile = brush(look.numberTile)
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).then(if (tile != null) Modifier.background(tile) else Modifier), Alignment.Center) {
                        Txt("${tamil.day}", if (tamil.day > 9) 62f else 78f, css(look.number), Modifier.offset(y = 4.dp), FontWeight.W800, Baloo, 1f, 1)
                    }
                    Row(Modifier.align(Alignment.TopEnd).offset(7.dp, (-7).dp), Arrangement.spacedBy(2.dp)) {
                        name.moon?.let { m ->
                            val fill = if (m == Moon.FULL) Brush.radialGradient(listOf(Color(0xFFFFFBE0), Color(0xFFF3D26A))) else SolidColor(Color(0xFF1D1D2E))
                            Box(Modifier.size(20.dp).clip(CircleShape).background(fill).border(1.5.dp, Gold, CircleShape).semantics { contentDescription = name.name.en })
                        }
                        if (TamilCalendar.isMuhurtham(date)) Box(Modifier.size(20.dp).clip(CircleShape).background(Color(0xFFFFF8E6)).border(1.5.dp, Gold, CircleShape).semantics { contentDescription = "Muhurtham day" }, Alignment.Center) { KalasamIcon(Modifier.size(14.dp)) }
                    }
                }
                Column(Modifier.weight(1f).drawBehind { drawLine(Gold, Offset(-2.dp.toPx(), 0f), Offset(-2.dp.toPx(), size.height), 1.dp.toPx()) }.padding(start = 10.dp)) {
                    Txt("${month.ta} ${tamil.day}", 25f, title, weight = FontWeight.W700, family = Baloo, line = 1.2f, maxLines = 1)
                    Txt(date.format(long), 17.5f, ink, weight = FontWeight.W700, maxLines = 1)
                    Txt("${TamilCalendar.weekday(date)} • ${date.format(dayOfWeek)}", 13.5f, ink, line = 1.28f, maxLines = 1)
                    Txt(name.name.ta + if (name.name.en.isNotEmpty()) " • ${name.name.en}" else "", 13.5f, title, weight = FontWeight.W700, line = 1.28f, maxLines = 1)
                    Txt("${sky.thithiName.en} • ${sky.star} star", 13.5f, ink, line = 1.28f, maxLines = 1)
                    Txt("Rahu ${times.rahu.text} • Yama ${times.yama.text}", 12.5f, ink, line = 1.28f, maxLines = 1)
                }
            }
        }
        if (look.rings && !torn) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).offset(y = (-7).dp), Arrangement.SpaceBetween) {
            repeat(11) { Box(Modifier.size(6.dp, 18.dp).clip(RoundedCornerShape(4.dp)).background(Brush.horizontalGradient(0f to Color(0xFF8A5A1C), .45f to Color(0xFFF8DD92), 1f to Color(0xFFA8742A)))) }
        }
    }
}

@Composable
private fun WordCard(date: LocalDate, tamilDay: Int, look: Look, store: Store, onSay: (String) -> Unit, modifier: Modifier) {
    val i = remember(date) { Words.indexFor(date) }
    val w = Words.all[i]
    val known = i in store.learned
    var wrong by remember(date) { mutableStateOf(emptySet<String>()) }
    val shape = RoundedCornerShape(14.dp)
    val ink = css(look.wordText)
    val title = css(look.wordTitle)
    Column(modifier.fillMaxWidth().shadow(4.dp, shape).background(css(look.word), shape).border(1.5.dp, Gold, shape).padding(12.dp, 7.dp, 12.dp, 8.dp), Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(w.ta, 25f, title, weight = FontWeight.W700, family = Baloo, line = 1.2f, maxLines = 1)
                Txt("  • ${w.sound}", 15.5f, title, weight = FontWeight.W600, maxLines = 1)
            }
            if (known) Pill("கேள்", css(look.tab), css(look.tabText)) { onSay("${w.ta}. ${w.sentence}") }
        }
        if (known) {
            Txt(w.meaning, 14f, ink, weight = FontWeight.W700, maxLines = 1)
            Txt(w.sentence, 14f, ink, maxLines = 1)
            Txt(w.sentenceMeaning, 14f, ink, maxLines = 1)
        } else {
            Txt("What does this word mean?", 14f, ink, maxLines = 1)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp)) {
                for (c in Words.choices(i, tamilDay)) {
                    val no = c in wrong
                    Box(
                        Modifier.weight(1f).height(44.dp).alpha(if (no) .45f else 1f).clip(RoundedCornerShape(10.dp)).background(css(look.button)).border(1.5.dp, Gold, RoundedCornerShape(10.dp))
                            .clickable(enabled = !no) { if (c == w.meaning) store.learned = store.learned + i else wrong = wrong + c },
                        Alignment.Center,
                    ) { Txt(c, 14f, ink, Modifier.padding(horizontal = 3.dp), FontWeight.W600, line = 1.1f, maxLines = 2, align = TextAlign.Center, decoration = if (no) TextDecoration.LineThrough else null) }
                }
            }
        }
    }
}

@Composable
fun Pill(text: String, back: Color, ink: Color, modifier: Modifier = Modifier, border: Color = Gold, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(back).border(1.5.dp, border, RoundedCornerShape(22.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 4.dp),
        Alignment.Center,
    ) { Txt(text, 14.5f, ink, weight = FontWeight.W700, align = TextAlign.Center, line = 1.2f) }
}

/** The day has a ragged top edge once it is torn off. */
private val TornShape = androidx.compose.foundation.shape.GenericShape { size: Size, _ ->
    val y = listOf(3, 7, 2, 8, 2, 7, 2, 8, 2, 7, 3)
    moveTo(0f, size.height * y[0] / 100f)
    y.forEachIndexed { i, v -> lineTo(size.width * i / 10f, size.height * v / 100f) }
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}
