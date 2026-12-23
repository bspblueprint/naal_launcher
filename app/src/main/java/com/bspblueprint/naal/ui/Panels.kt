package com.bspblueprint.naal.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import com.bspblueprint.naal.update.Release
import com.bspblueprint.naal.update.UpdateState
import com.bspblueprint.naal.update.Updater
import kotlinx.coroutines.launch

@Composable
fun Panel(look: Look, ta: String, en: String, onClose: () -> Unit, scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    val ink = css(look.panelText)
    Column(Modifier.fillMaxSize().background(css(look.panel)).clickable(enabled = false) {}.statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
        Heading(ta, en, ink, null, Modifier.padding(top = 14.dp, bottom = 12.dp), onBack = onClose)
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 24.dp), Arrangement.spacedBy(12.dp), content = content)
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

@Composable
fun UpdateCard(store: Store, updater: Updater, look: Look) = Card(look) {
    val ink = css(look.wordText)
    val context = LocalContext.current
    var wanted by remember { mutableStateOf<Release?>(null) }
    val allow = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { wanted?.let { if (updater.allowed()) updater.install(it) }; wanted = null }
    fun get(r: Release) { if (updater.allowed()) updater.install(r) else { wanted = r; runCatching { allow.launch(updater.allowIntent()) } } }
    // the phone may stop a download once its screen is off
    val view = LocalView.current
    val working = updater.state.let { it is UpdateState.Getting || it is UpdateState.Preparing }
    DisposableEffect(working) { view.keepScreenOn = working; onDispose { view.keepScreenOn = false } }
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
fun Toggle(name: String, about: String, on: Boolean, look: Look, set: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = set), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Txt(name, 18f, css(look.wordTitle), weight = FontWeight.W700, family = Baloo)
            Txt(about, 14.5f, css(look.wordText))
        }
        Switch(on, null, colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF1E6A35), checkedThumbColor = Color.White, uncheckedTrackColor = css(look.button), uncheckedThumbColor = css(look.wordText), uncheckedBorderColor = css(look.wordText)))
    }

@Composable
fun TimeBox(name: String, time: String, look: Look, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(modifier.clip(shape).background(css(look.button)).border(1.5.dp, Gold, shape).clickable(onClick = onClick).padding(14.dp, 8.dp)) {
        Txt(name, 14f, css(look.wordText))
        Txt(time, 21f, css(look.wordTitle), weight = FontWeight.W700, family = Baloo, line = 1.2f)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Choices(options: List<Pair<T, String>>, now: T, look: Look, set: (T) -> Unit) =
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) {
        for ((v, name) in options) {
            val on = v == now
            Pill(name, css(if (on) look.tab else look.button), css(if (on) look.tabText else look.wordText), Modifier.semantics { selected = on; role = Role.RadioButton }) { set(v) }
        }
    }
