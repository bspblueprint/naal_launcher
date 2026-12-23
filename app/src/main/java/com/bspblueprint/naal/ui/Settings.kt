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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bspblueprint.naal.BuildConfig
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.calendar.ap
import com.bspblueprint.naal.calendar.hm
import com.bspblueprint.naal.lock.LockPicture
import com.bspblueprint.naal.saver.SaverActivity
import com.bspblueprint.naal.notice.Bell
import com.bspblueprint.naal.talk.Voice
import com.bspblueprint.naal.update.UpdateState
import com.bspblueprint.naal.update.Updater
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

private fun clock(minutes: Int) = (minutes / 60.0).let { "${hm(it)} ${ap(it)}" }
private fun every(m: Int) = when {
    m < 60 -> "$m min"
    m % 60 == 0 -> if (m == 60) "1 hour" else "${m / 60} hours"
    else -> "${m / 60}½ hours"
}

fun isHomeApp(context: Context): Boolean =
    context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == context.packageName

/** The groups the settings are in. Each opens a page of its own. */
private enum class Group(val ta: String, val en: String, val icon: String) {
    HOME("முகப்புத் திரை", "Home screen", "M4 11l8 -7l8 7M6 9.5v10h12v-10M10 19.5v-6h4v6"),
    PEOPLE("பையன், தாத்தா, அக்கா", "The boy, thatha and akka", "M12 4a3.6 3.6 0 1 0 .01 0M5 20q0 -7 7 -7t7 7"),
    WATER("தண்ணீர் நினைவூட்டல்", "Water reminder", "M12 3.5q6 7 6 11a6 6 0 0 1 -12 0q0 -4 6 -11"),
    LOCK("பூட்டுத் திரை", "Lock screen", "M6 11h12v9h-12zM8.5 11v-3a3.5 3.5 0 0 1 7 0v3"),
    SAVER("திரைக் காப்பு", "Screen saver", "M19 14.5a7.5 7.5 0 1 1 -9.5 -10a6 6 0 0 0 9.5 10"),
    UPDATES("புதுப்பிப்புகள்", "App updates", "M12 4v11M7 10.5l5 5l5 -5M5 20h14"),
    ABOUT("நாள் பற்றி", "About Naal", "M12 3.5a8.5 8.5 0 1 0 .01 0M12 11v5.5M12 7.6v.3"),
}

private fun waiting(s: UpdateState) = s is UpdateState.Found || s is UpdateState.Getting || s is UpdateState.Preparing || s is UpdateState.Asking || (s is UpdateState.Problem && s.release != null)

/** The settings: a short list of groups that says how each is set, and a page for each. */
@Composable
fun SettingsPanel(store: Store, updater: Updater, voice: Voice, look: Look, now: LocalDateTime, onWater: () -> Unit, onWidget: () -> Unit, onClose: () -> Unit) {
    // an update that Naal found by itself opens at once
    var open by remember { mutableStateOf(if (updater.first && waiting(updater.state)) Group.UPDATES else null) }
    val list = rememberScrollState()
    BackHandler(open != null) { open = null }
    val g = open
    if (g == null) Panel(look, "அமைப்புகள்", "Settings", onClose, list) { Groups(store, updater, look, now) { open = it } }
    else Panel(look, g.ta, g.en, { open = null }) {
        when (g) {
            Group.HOME -> HomeGroup(store, look, onWidget)
            Group.PEOPLE -> PeopleGroup(store, voice, look, now)
            Group.WATER -> WaterGroup(store, look, now, onWater)
            Group.LOCK -> LockGroup(store, look, now)
            Group.SAVER -> SaverGroup(store, look)
            Group.UPDATES -> UpdateCard(store, updater, look)
            Group.ABOUT -> AboutGroup(look)
        }
    }
}

@Composable
private fun Groups(store: Store, updater: Updater, look: Look, now: LocalDateTime, onOpen: (Group) -> Unit) {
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
    val new = updater.state.takeIf(::waiting)?.let { s -> when (s) { is UpdateState.Found -> s.release; is UpdateState.Getting -> s.release; is UpdateState.Preparing -> s.release; is UpdateState.Asking -> s.release; is UpdateState.Problem -> s.release; else -> null } }
    fun says(g: Group) = when (g) {
        Group.HOME -> (if (store.black) "Black" else "Colors of the Tamil month") + ", " + when (store.names) { "ta" -> "Tamil app names"; "en" -> "English app names"; else -> "app names in both" }
        Group.PEOPLE -> "You talk in ${if (store.talk == "ta") "Tamil" else "English"}. ${if (store.aloud) "They answer aloud" else "They answer in writing"}"
        Group.WATER -> if (store.waterOn) "Every ${every(store.waterEvery).removePrefix("1 ")}, ${clock(store.waterStart)} to ${clock(store.waterEnd)}" else "Off"
        Group.LOCK -> if (store.lockPicture) "Shows today’s street" else "Your own picture"
        Group.SAVER -> if (store.saverOnCharge) "Starts when you plug in the charger" else "Starts only from here"
        Group.UPDATES -> if (new != null) "Naal ${new.name} is ready. You have ${BuildConfig.VERSION_NAME}" else "You have Naal ${BuildConfig.VERSION_NAME}"
        Group.ABOUT -> "Open source, and who made what"
    }
    for ((name, groups) in listOf("Every day" to listOf(Group.HOME, Group.PEOPLE, Group.WATER), "When you’re not using the phone" to listOf(Group.LOCK, Group.SAVER), "This app" to listOf(Group.UPDATES, Group.ABOUT))) {
        Txt(name, 14.5f, css(look.panelText), Modifier.padding(start = 6.dp, top = 4.dp), FontWeight.W700)
        val shape = RoundedCornerShape(16.dp)
        Column(Modifier.fillMaxWidth().clip(shape).background(css(look.word)).border(1.5.dp, Gold, shape)) {
            for ((i, g) in groups.withIndex()) {
                if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 60.dp).height(1.dp).background(Gold.copy(alpha = .35f)))
                Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).clickable(role = Role.Button) { onOpen(g) }.padding(14.dp, 9.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).background(css(look.button), CircleShape), Alignment.Center) { DrawnIcon(g.icon, title, Modifier.size(21.dp)) }
                    Column(Modifier.weight(1f)) {
                        Txt(g.en, 17.5f, title, weight = FontWeight.W700, family = Baloo, line = 1.2f)
                        Txt(says(g), 14f, if (g == Group.UPDATES && new != null) title else ink, line = 1.25f, weight = if (g == Group.UPDATES && new != null) FontWeight.W700 else FontWeight.W500)
                    }
                    ArrowIcon(true, ink, Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun Title(text: String, look: Look) = Txt(text, 18f, css(look.wordTitle), weight = FontWeight.W700, family = Baloo)

@Composable
private fun HomeGroup(store: Store, look: Look, onWidget: () -> Unit) {
    val ink = css(look.wordText)
    Card(look) {
        Title("Colors", look)
        Choices(listOf(false to "Tamil month", true to "Black"), store.black, look) { store.black = it }
    }
    Card(look) {
        Title("App names", look)
        Choices(listOf("ta" to "தமிழ்", "both" to "Both", "en" to "English"), store.names, look) { store.names = it }
    }
    Card(look) {
        Title("Pages", look)
        Txt("Swipe left for your apps and widgets, and right for the Tamil month. Hold an app to move it; take it to the edge of the screen for another page.", 15f, ink)
        Pill("Add a widget", css(look.tab), css(look.tabText), onClick = onWidget)
    }
    Card(look) { Toggle("Word of the day", "Guess a Tamil word under the date", store.wordOfDay, look) { store.wordOfDay = it } }
}

@Composable
private fun PeopleGroup(store: Store, voice: Voice, look: Look, now: LocalDateTime) {
    val context = LocalContext.current
    val ink = css(look.wordText)
    Card(look) {
        Title("Talk to him in", look)
        Choices(listOf("en" to "English", "ta" to "தமிழ்"), store.talk, look) { store.talk = it }
        Txt(if (store.talk == "ta") "Tamil is understood inside Naal, without the internet." else "English uses the phone’s own speech-to-text. Tamil is understood inside Naal, without the internet.", 14.5f, ink)
        Toggle("Speak aloud", "When you tap him, he always answers aloud. By himself he stays quiet on silent and vibrate.", store.aloud, look) { store.aloud = it }
    }
    Card(look) {
        Title("What you can ask", look)
        for ((name, examples) in listOf(
            "Phone" to "Open WhatsApp, Call Amma, Torch on, Volume up", "Reminders" to "Wake me at 6, Timer for 10 minutes, I drank water",
            "Quick answers" to "Battery, 25 times 12, How many days to January 14", "Naal" to "Show the calendar, Black theme, Open settings",
            "Fun" to "Dance, Sing, Tell a joke, Ask a riddle, Go to sleep", "Calendar" to "Time, date, Nalla neram, Rahu kalam, Amavasai, festivals", "Thatha" to "Thirukkural, Thagaval, Tell a story",
        )) Column { Txt(name, 15f, css(look.wordTitle), weight = FontWeight.W700); Txt(examples, 14.5f, ink) }
        Txt("Tap him first, then ask in English or Tamil. The microphone is used only after you tap him. Nobody is called before you have tapped the name.", 14.5f, ink)
    }
    Card(look) {
        Title("By himself", look)
        Txt("He does something small every", 15f, ink)
        Choices(listOf(30, 60, 120, 180).map { it to every(it) }, store.actEvery, look) { store.actEvery = it }
        val allowed = remember(now, store.bell) { Bell.allowed(context) }
        var asked by remember { mutableStateOf(false) }
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { store.bell = Bell.allowed(context); asked = true }
        Toggle("Say which app a notification came from", "Only while the home screen is open, and only the app’s name. Naal never reads what a notification says.", store.bell && (allowed || Bell.allowed(context)), look) { on ->
            if (!on || Bell.allowed(context)) store.bell = on else runCatching { ask.launch(Bell.question(context)) }.onFailure { Toast.makeText(context, "Allow Naal under Notification access in the phone’s settings.", Toast.LENGTH_LONG).show() }
        }
        if (asked && !store.bell) Txt("Android hasn’t allowed it yet. Switch it on and choose Naal in the list.", 14.5f, ink)
    }
    VoicesCard(store, voice, look)
}

@Composable
private fun WaterGroup(store: Store, look: Look, now: LocalDateTime, onWater: () -> Unit) = Card(look) {
    val context = LocalContext.current
    val ink = css(look.wordText)
    Toggle("Remind me", "The boy asks you to drink water", store.waterOn, look) { store.waterOn = it }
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

@Composable
private fun LockGroup(store: Store, look: Look, now: LocalDateTime) = Card(look) {
    val context = LocalContext.current
    val ink = css(look.wordText)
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

@Composable
private fun SaverGroup(store: Store, look: Look) = Card(look) {
    val context = LocalContext.current
    val ink = css(look.wordText)
    Txt("The time, the Tamil date and the street, on black. The phone can start it by itself while it charges, once Naal is chosen in the phone’s screen saver settings.", 15f, ink)
    Toggle("Start when I plug in the charger", "Only while Naal’s home screen is open. A touch closes it. After half an hour the screen may turn off as usual.", store.saverOnCharge, look) { store.saverOnCharge = it }
    Pill("Show it now", css(look.tab), css(look.tabText)) { context.startActivity(Intent(context, SaverActivity::class.java)) }
    Pill("Phone’s screen saver settings", css(look.button), ink) {
        runCatching { context.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Toast.makeText(context, "This phone has no screen saver settings. Use “Show it now”.", Toast.LENGTH_LONG).show() }
    }
}

@Composable
private fun AboutGroup(look: Look) {
    val context = LocalContext.current
    val ink = css(look.wordText)
    fun page(path: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/${BuildConfig.REPO}$path")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    Card(look) {
        Txt("Naal  நாள்", 26f, css(look.wordTitle), weight = FontWeight.W700, family = Baloo, line = 1.2f)
        Txt("Version ${BuildConfig.VERSION_NAME}", 15f, ink)
        Txt("A home screen built around the Tamil calendar.", 15f, ink)
        Txt("Created by Karunakaran Radhakrishnan", 16f, css(look.wordTitle), weight = FontWeight.W700)
    }
    Card(look) {
        var whole by remember { mutableStateOf(false) }
        Title("Open source", look)
        Txt("Naal’s own code is free under the MIT License: anyone may use, change and share it, as long as the name and the licence stay with it.", 15f, ink)
        Pill("See the code on GitHub", css(look.tab), css(look.tabText)) { page("") }
        Pill(if (whole) "Hide the licence" else "Read the licence", css(look.button), ink) { whole = !whole }
        if (whole) Txt(remember { context.assets.open("LICENSE.txt").bufferedReader().use { it.readText() } }, 13f, ink)
    }
    Card(look) {
        Title("Made by others", look)
        Txt("These parts are not Naal’s own. Each keeps its own licence and credit.", 15f, ink)
        for ((name, by) in listOf(
            "Tamil voices" to "Indic-TTS by AI4Bharat, from recordings by IIT Madras. MIT License.",
            "Tamil listening" to "IndicConformer by AI4Bharat. MIT License.",
            "The engine that runs it" to "ONNX Runtime by Microsoft. MIT License.",
            "Fonts" to "Baloo Thambi 2 and Mukta Malar by Ek Type. SIL Open Font License.",
            "Thirukkural meanings" to "Kalaignar M. Karunanidhi (Tamil), W. H. Drew and John Lazarus (English).",
            "Android building blocks" to "AndroidX, Jetpack Compose and Kotlin, by Google and JetBrains. Apache License 2.0.",
        )) Column { Txt(name, 15f, css(look.wordTitle), weight = FontWeight.W700); Txt(by, 14.5f, ink) }
    }
    Card(look) {
        Title("About the calendar", look)
        Txt("Thithi and star are worked out for sunrise in Chennai. Rahu kalam, Yamagandam, Kuligai and Nalla neram follow the usual printed weekday tables, which take sunrise as 6 AM. Some almanacs differ by a day. Moon-based festival dates and muhurtham days are filled in up to December 2027.", 14.5f, ink)
    }
}
