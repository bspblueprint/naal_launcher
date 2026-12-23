package com.bspblueprint.naal.ui

import android.app.TimePickerDialog
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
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
import com.bspblueprint.naal.lock.LockPicture
import com.bspblueprint.naal.saver.SaverActivity
import com.bspblueprint.naal.talk.Voice
import com.bspblueprint.naal.update.Release
import com.bspblueprint.naal.update.UpdateState
import com.bspblueprint.naal.update.Updater
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

@Composable
fun Panel(look: Look, ta: String, en: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val ink = css(look.panelText)
    Column(Modifier.fillMaxSize().background(css(look.panel)).clickable(enabled = false) {}.statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
        Heading(ta, en, ink, onClose, Modifier.padding(top = 14.dp, bottom = 12.dp))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp), Arrangement.spacedBy(12.dp), content = content)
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
fun SettingsPanel(store: Store, updater: Updater, voice: Voice, look: Look, now: LocalDateTime, onWater: () -> Unit, onWidget: () -> Unit, onClose: () -> Unit) = Panel(look, "அமைப்புகள்", "Settings", onClose) {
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

    // an update that Naal found by itself comes first; the card's place is settled when the settings open, so it never moves under a finger
    val top = remember { updater.first && updater.state.let { it is UpdateState.Found || it is UpdateState.Getting || it is UpdateState.Preparing || it is UpdateState.Asking || (it is UpdateState.Problem && it.release != null) } }
    if (top) UpdateCard(store, updater, look)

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
        Toggle("Speak aloud", "When you tap him, he always answers aloud. By himself he stays quiet on silent and vibrate.", store.aloud, look) { store.aloud = it }
        Txt("Tap him and ask the time, the date, Nalla neram, Rahu kalam, the next Amavasai, a festival like Thai Pusam, or a Thirukkural. The microphone is used only after you tap him.\n\n" +
            if (store.talk == "ta") "Tamil is understood inside Naal, without the internet." else "English uses the phone’s own speech-to-text. Tamil is understood inside Naal, without the internet.", 14.5f, ink)
    }

    VoicesCard(store, voice, look)

    Card(look) {
        Txt("Home screen", 18f, title, weight = FontWeight.W700, family = Baloo)
        Txt("Colors", 15f, ink)
        Choices(listOf(false to "Tamil month", true to "Black"), store.black, look) { store.black = it }
        Txt("App names", 15f, ink)
        Choices(listOf("ta" to "தமிழ்", "both" to "Both", "en" to "English"), store.names, look) { store.names = it }
        Pill("Add a widget", css(look.tab), css(look.tabText), onClick = onWidget)
        Txt("Hold an app and take it to the edge of the screen to put it on another page or a new one. Then swipe left or right between the pages.", 14.5f, ink)
        Toggle("Word of the day", "Guess a Tamil word under the date", store.wordOfDay, look) { store.wordOfDay = it }
    }

    Card(look) {
        val scope = rememberCoroutineScope()
        Toggle(
            "Picture on the lock screen", "A still picture of today’s street with the Tamil date. It takes the place of your lock screen picture, and changes with the day and the hour. Your home wallpaper stays.",
            store.lockPicture, look,
        ) { store.lockPicture = it; if (!it) scope.launch { withContext(NonCancellable) { LockPicture.remove(context, store) } } }
        if (store.lockPicture) {
            val status = remember(now, store.lockShown, store.black, LockPicture.working) { LockPicture.status(context, store) }
            Txt(
                when {
                    LockPicture.working || status == LockPicture.Status.COMING -> "The picture for now is being made. It goes up in a few seconds."
                    status == LockPicture.Status.TAKEN -> "The phone or another app has put a different picture there."
                    else -> "Today’s picture has been up since ${java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.ENGLISH).format(java.time.Instant.ofEpochMilli(store.lockSetAt).atZone(java.time.ZoneId.systemDefault()))}."
                },
                15f, ink,
            )
            Txt("If your lock screen still shows an older picture, the phone is covering Naal’s. Turn off Lock Screen Magazine in the phone’s settings, then tap the button.", 14.5f, ink)
            Pill("Put it up again", css(look.button), ink) { LockPicture.again(context, store) }
        }
        Txt("Naal can’t bring your old picture back. If you switch this off, choose one again in the phone’s settings.", 14.5f, ink)
    }

    Card(look) {
        Txt("Screen saver", 18f, title, weight = FontWeight.W700, family = Baloo)
        Txt("The time, the Tamil date and the street, on black. The phone can start it by itself while it charges, once Naal is chosen in the phone’s screen saver settings.", 15f, ink)
        Toggle("Start when I plug in the charger", "Only while Naal’s home screen is open. A touch closes it. After half an hour the screen may turn off as usual.", store.saverOnCharge, look) { store.saverOnCharge = it }
        Pill("Show it now", css(look.tab), css(look.tabText)) { context.startActivity(Intent(context, SaverActivity::class.java)) }
        Pill("Phone’s screen saver settings", css(look.button), ink) {
            runCatching { context.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { Toast.makeText(context, "This phone has no screen saver settings. Use “Show it now”.", Toast.LENGTH_LONG).show() }
        }
    }

    if (!top) UpdateCard(store, updater, look)

    Txt(
        "Naal ${BuildConfig.VERSION_NAME}. Thithi and star are worked out for sunrise in Chennai. Rahu kalam, Yamagandam, Kuligai and Nalla neram follow the usual printed weekday tables, which take sunrise as 6 AM. " +
            "Some almanacs differ by a day. Moon-based festival dates and muhurtham days are filled in up to December 2027.\n\nThirukkural meanings: Kalaignar M. Karunanidhi (Tamil), W. H. Drew and John Lazarus (English). Tamil voices: made with Indic-TTS by AI4Bharat, from recordings by IIT Madras. Tamil listening: IndicConformer by AI4Bharat, MIT License. Fonts: Baloo Thambi 2 and Mukta Malar by Ek Type. The street and its people were made for Naal.",
        13.5f, css(look.panelText),
    )
}

@Composable
private fun UpdateCard(store: Store, updater: Updater, look: Look) = Card(look) {
    val ink = css(look.wordText)
    val context = LocalContext.current
    var wanted by remember { mutableStateOf<Release?>(null) }
    val allow = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { wanted?.let { if (updater.allowed()) updater.install(it) }; wanted = null }
    fun get(r: Release) { if (updater.allowed()) updater.install(r) else { wanted = r; runCatching { allow.launch(updater.allowIntent()) } } }
    // the phone may stop a download once its screen is off
    val view = LocalView.current
    val working = updater.state.let { it is UpdateState.Getting || it is UpdateState.Preparing }
    DisposableEffect(working) { view.keepScreenOn = working; onDispose { view.keepScreenOn = false } }
    Txt("App updates", 18f, css(look.wordTitle), weight = FontWeight.W700, family = Baloo)
    // never lower than it has been, or the settings would slide while it looks for a version
    var tall by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth().heightIn(min = with(LocalDensity.current) { tall.toDp() }).onSizeChanged { tall = maxOf(tall, it.height) }, Arrangement.spacedBy(10.dp)) {
        when (val s = updater.state) {
            UpdateState.Idle -> { Txt("You have Naal ${BuildConfig.VERSION_NAME}.", 15f, ink); Pill("Check now", css(look.tab), css(look.tabText)) { updater.check() } }
            UpdateState.Checking -> Txt("Looking for a newer version…", 15f, ink)
            UpdateState.Newest -> { Txt("Naal ${BuildConfig.VERSION_NAME} is the newest version.", 15f, ink); Pill("Check again", css(look.tab), css(look.tabText)) { updater.check() } }
            is UpdateState.Found -> {
                Txt("Naal ${s.release.name} is ready${if (s.release.size > 0) " (%.1f MB)".format(s.release.size / 1e6) else ""}. You have ${BuildConfig.VERSION_NAME}.", 15f, ink)
                Pill("Download and install", css(look.tab), css(look.tabText)) { get(s.release) }
            }
            is UpdateState.Getting -> Txt("Downloading Naal ${s.release.name}: ${s.percent}%", 15f, ink)
            is UpdateState.Preparing -> Txt("Naal ${s.release.name} is downloaded. Preparing it for Android…", 15f, ink)
            is UpdateState.Asking -> {
                Txt("Naal ${s.release.name} is downloaded. Android asks you before it installs it.", 15f, ink)
                Pill("Install now", css(look.tab), css(look.tabText)) { get(s.release) }
                Pill("Start over", css(look.button), ink) { updater.startOver() }
            }
            is UpdateState.Problem -> {
                Txt(s.message, 15f, ink)
                Pill(if (s.release != null) "Try again" else "Check again", css(look.tab), css(look.tabText)) { s.release?.let { get(it) } ?: updater.check() }
                if (s.release != null) Pill("Open the download page", css(look.button), ink) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/${BuildConfig.REPO}/releases/latest")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            }
        }
    }
    Toggle("Check once a day", "Only asks GitHub for the newest version number", store.updateCheck, look) { store.updateCheck = it }
}

@Composable
fun Card(look: Look, content: @Composable ColumnScope.() -> Unit) {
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
