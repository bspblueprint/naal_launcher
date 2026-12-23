package com.bspblueprint.naal.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.talk.Cast
import com.bspblueprint.naal.talk.Line
import com.bspblueprint.naal.talk.Sex
import com.bspblueprint.naal.talk.Speaker
import com.bspblueprint.naal.talk.Voice
import com.bspblueprint.naal.talk.Who
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** What each person says when their voice is tried. */
private fun sample(who: Who, tamil: Boolean) = when (who) {
    Who.AKKA -> if (tamil) "வணக்கம்! நான் அக்கா பேசுகிறேன்." else "Hello! This is akka speaking."
    Who.THATHA -> if (tamil) "வணக்கம்! நான் தாத்தா பேசுகிறேன்." else "Hello! This is thatha speaking."
    Who.BOY -> if (tamil) "வணக்கம்! தண்ணீர் குடிங்க." else "Hello! Time to drink water."
}

/** Everyone's voice, to hear and to choose. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoicesCard(store: Store, voice: Voice, look: Look) = Card(look) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ink = css(look.wordText)
    var tamil by remember { mutableStateOf(true) }
    var visits by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { visits++; onPauseOrDispose { } } // voices may have been added in the phone's settings
    val all by produceState<List<Speaker>?>(null, tamil, visits) { value = null; value = voice.speakers(tamil) }
    val hasOwn by produceState(false) { value = voice.hasOwn() }
    val own = tamil && hasOwn
    var trying by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(tamil) { trying?.cancel() }

    Txt("Voices", 18f, css(look.wordTitle), weight = FontWeight.W700, family = Baloo)
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) {
        Choice("தமிழ்", tamil, look) { tamil = true }
        Choice("English", !tamil, look) { tamil = false }
    }
    val list = all
    val language = if (tamil) "Tamil" else "English"
    when {
        list == null -> Txt("Listening to this phone’s voices…", 15f, ink)
        list.isEmpty() && !own -> Txt("This phone has no $language voice yet. Add one in Phone’s voices.", 15f, ink)
        else -> {
            Txt(
                when {
                    own && list.isEmpty() -> "Everyone speaks Tamil with a voice of their own, made for Naal. Tap to hear them."
                    own -> "Everyone speaks Tamil with a voice of their own, made for Naal. Tap a voice to hear it and choose it. The others are this phone’s."
                    list.size == 1 -> "This phone has only one $language voice, so everyone uses it, higher or lower. Tap to hear them. You may be able to add more in Phone’s voices."
                    list.none { it.sex == Sex.WOMAN } -> "Tap a voice to hear it. None of this phone’s $language voices sounds like a woman’s, so akka’s is made higher."
                    else -> "Tap a voice to hear it and choose it."
                }, 15f, ink,
            )
            for ((who, name) in listOf(Who.AKKA to "Akka", Who.THATHA to "Thatha", Who.BOY to "The boy")) {
                val chosen = store.voiceOf(who, tamil)?.let { n -> list.firstOrNull { it.name == n } }
                val now = chosen ?: if (own) null else Cast.pick(who, list)
                fun hear() { val old = trying; trying = scope.launch { old?.cancel(); voice.say(who, listOf(Line(sample(who, tamil), tamil))) } }
                Txt(name, 15f, ink, weight = FontWeight.W600)
                FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) {
                    if (own) Choice("Naal’s own", now == null, look) { store.setVoice(who, true, null); hear() }
                    list.forEachIndexed { i, s ->
                        val nth = list.take(i + 1).count { it.sex == s.sex }
                        val kind = when (s.sex) { Sex.WOMAN -> "Woman"; Sex.MAN -> "Man"; null -> "Voice" }
                        Choice(if (list.size == 1 && !own) "Hear it" else "$kind $nth", s == now, look) {
                            if (list.size > 1 || own) store.setVoice(who, tamil, s.name)
                            hear()
                        }
                    }
                }
            }
        }
    }
    Pill("Phone’s voices", css(look.button), ink) { runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
}

@Composable
private fun Choice(name: String, on: Boolean, look: Look, set: () -> Unit) =
    Pill(name, css(if (on) look.tab else look.button), css(if (on) look.tabText else look.wordText), Modifier.semantics { selected = on; role = Role.RadioButton }, onClick = set)
