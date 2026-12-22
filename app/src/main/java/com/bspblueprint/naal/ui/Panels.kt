package com.bspblueprint.naal.ui

import android.app.TimePickerDialog
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bspblueprint.naal.BuildConfig
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.calendar.Words
import com.bspblueprint.naal.calendar.ap
import com.bspblueprint.naal.calendar.hm
import java.time.LocalDateTime

@Composable
private fun Panel(look: Look, ta: String, en: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val ink = css(look.panelText)
    Column(Modifier.fillMaxSize().background(css(look.panel)).clickable(enabled = false) {}.statusBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Txt(ta, 24f, ink, weight = FontWeight.W700, family = Baloo, line = 1.15f); Txt(en, 18f, ink, weight = FontWeight.W700, family = Baloo, line = 1.15f) }
            Pill("Close", css(look.panel), ink, onClick = onClose)
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp), Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun WordsPanel(store: Store, look: Look, onClose: () -> Unit) = Panel(look, "கற்ற சொற்கள்", "Words learned", onClose) {
    val known = store.learned.filter { it in Words.all.indices }.sorted()
    if (known.isEmpty()) Txt("No words yet. Guess today’s word and it will be kept here.", 16.5f, css(look.panelText))
    for (i in known) {
        var open by remember(i) { mutableStateOf(false) }
        val shape = RoundedCornerShape(14.dp)
        Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(shape).background(css(look.word)).border(1.5.dp, Gold, shape).clickable { open = !open }.padding(16.dp, 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Txt(Words.all[i].ta, 22f, css(look.wordTitle), weight = FontWeight.W700)
            Txt(if (open) Words.all[i].meaning else "Tap for meaning", 15.5f, css(look.wordText))
        }
    }
}

private fun clock(minutes: Int) = (minutes / 60.0).let { "${hm(it)} ${ap(it)}" }
private fun every(m: Int) = when {
    m < 60 -> "$m min"
    m % 60 == 0 -> if (m == 60) "1 hour" else "${m / 60} hours"
    else -> "${m / 60}½ hours"
}

fun isHomeApp(context: Context): Boolean =
    context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == context.packageName

@Composable
fun SettingsPanel(store: Store, look: Look, now: LocalDateTime, onWater: () -> Unit, onClose: () -> Unit) = Panel(look, "அமைப்புகள்", "Settings", onClose) {
    val context = LocalContext.current
    val title = css(look.wordTitle)
    val ink = css(look.wordText)
    var isHome by remember(now) { mutableStateOf(isHomeApp(context)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { isHome = isHomeApp(context) }

    if (!isHome) Card(look) {
        Txt("Use Naal as your home screen", 18f, title, weight = FontWeight.W700, family = Baloo)
        Txt("The Home button will open Naal. You can change back any time in the phone’s settings.", 15f, ink)
        Pill("Set as home app", css(look.tab), css(look.tabText)) {
            val role = if (Build.VERSION.SDK_INT >= 29) context.getSystemService(RoleManager::class.java)?.takeIf { it.isRoleAvailable(RoleManager.ROLE_HOME) } else null
            runCatching { ask.launch(if (role != null && Build.VERSION.SDK_INT >= 29) role.createRequestRoleIntent(RoleManager.ROLE_HOME) else Intent(Settings.ACTION_HOME_SETTINGS)) }
                .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } }
        }
    }

    Card(look) {
        Toggle("Water reminder", "He asks you to drink water", store.waterOn, look) { store.waterOn = it }
        if (store.waterOn) {
            fun pick(from: Int, set: (Int) -> Unit) = TimePickerDialog(context, { _, h, m -> set(h * 60 + m) }, from / 60, from % 60, false).show()
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                TimeBox("From", clock(store.waterStart), look, Modifier.weight(1f)) { pick(store.waterStart) { store.waterStart = it } }
                TimeBox("To", clock(store.waterEnd), look, Modifier.weight(1f)) { pick(store.waterEnd) { store.waterEnd = it } }
            }
            Txt("How often", 15f, ink, weight = FontWeight.W600)
            Choices(listOf(15, 30, 45, 60, 90, 120, 180).map { it to every(it) }, store.waterEvery, look) { store.waterEvery = it }
            store.water.next(now)?.let { n ->
                val day = if (n.toLocalDate() == now.toLocalDate()) "today" else "tomorrow"
                Txt("Next: ${clock(n.hour * 60 + n.minute)} $day. If the home screen isn’t open then, he asks the next time you open it.", 14.5f, ink)
            }
            Pill("Try it now", css(look.tab), css(look.tabText), onClick = onWater)
        }
    }

    Card(look) {
        Txt("The boy on the street", 18f, title, weight = FontWeight.W700, family = Baloo)
        Txt("He does something small by himself every", 15f, ink)
        Choices(listOf(30, 60, 120, 180).map { it to every(it) }, store.actEvery, look) { store.actEvery = it }
        Txt("Talk to him in", 15f, ink)
        Choices(listOf("en" to "English", "ta" to "தமிழ்"), store.talk, look) { store.talk = it }
        Toggle("Speak aloud", "He stays quiet when the phone is on silent or vibrate", store.aloud, look) { store.aloud = it }
        Txt("Tap him and ask the time, the date, Nalla neram, Rahu kalam, the next Amavasai, a festival like Thai Pusam, or a Thirukkural. The microphone is used only after you tap him.", 14.5f, ink)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            Pill("Phone’s voices", css(look.button), ink, Modifier.weight(1f)) { runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            Pill("Offline listening", css(look.button), ink, Modifier.weight(1f)) { runCatching { context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        }
    }

    Card(look) {
        Txt("Home screen", 18f, title, weight = FontWeight.W700, family = Baloo)
        Txt("App names", 15f, ink)
        Choices(listOf("ta" to "தமிழ்", "both" to "Both", "en" to "English"), store.names, look) { store.names = it }
        Toggle("Word of the day", "Guess a Tamil word under the date", store.wordOfDay, look) { store.wordOfDay = it }
    }

    Txt(
        "Naal ${BuildConfig.VERSION_NAME}. Thithi and star are worked out for sunrise in Chennai. Rahu kalam, Yamagandam, Kuligai and Nalla neram follow the usual printed weekday tables, which take sunrise as 6 AM. " +
            "Some almanacs differ by a day. Moon-based festival dates and muhurtham days are filled in up to December 2027.\n\nThirukkural meanings: Kalaignar M. Karunanidhi (Tamil), W. H. Drew and John Lazarus (English). Fonts: Baloo Thambi 2 and Mukta Malar by Ek Type. The street and its people were made for Naal.",
        13.5f, css(look.panelText),
    )
}

@Composable
private fun Card(look: Look, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().background(css(look.word), shape).border(1.5.dp, Gold, shape).padding(16.dp, 13.dp, 16.dp, 15.dp), Arrangement.spacedBy(10.dp), content = content)
}

@Composable
private fun Toggle(name: String, about: String, on: Boolean, look: Look, set: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = set), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Txt(name, 18f, css(look.wordTitle), weight = FontWeight.W700, family = Baloo)
            Txt(about, 14.5f, css(look.wordText))
        }
        Switch(on, null, colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF1E6A35), checkedThumbColor = Color.White, uncheckedTrackColor = css(look.button), uncheckedThumbColor = css(look.wordText), uncheckedBorderColor = css(look.wordText)))
    }

@Composable
private fun TimeBox(name: String, time: String, look: Look, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(modifier.clip(shape).background(css(look.button)).border(1.5.dp, Gold, shape).clickable(onClick = onClick).padding(14.dp, 8.dp)) {
        Txt(name, 14f, css(look.wordText))
        Txt(time, 21f, css(look.wordTitle), weight = FontWeight.W700, family = Baloo, line = 1.2f)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(options: List<Pair<T, String>>, now: T, look: Look, set: (T) -> Unit) =
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) {
        for ((v, name) in options) {
            val on = v == now
            Pill(name, css(if (on) look.tab else look.button), css(if (on) look.tabText else look.wordText), Modifier.semantics { selected = on; role = Role.RadioButton }) { set(v) }
        }
    }
