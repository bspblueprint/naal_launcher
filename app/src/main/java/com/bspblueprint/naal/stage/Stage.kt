package com.bspblueprint.naal.stage

import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.talk.Act
import com.bspblueprint.naal.talk.Brain
import com.bspblueprint.naal.talk.Ear
import com.bspblueprint.naal.talk.Heard
import com.bspblueprint.naal.talk.Line
import com.bspblueprint.naal.talk.Quiet
import com.bspblueprint.naal.talk.Reply
import com.bspblueprint.naal.talk.Voice
import com.bspblueprint.naal.talk.Who
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sign

/** One person on the street: the picture showing now, and how far they are from their own spot, in the units of the 3D world. */
class Figure {
    var image by mutableStateOf<ImageBitmap?>(null)
    var x by mutableFloatStateOf(0f)
    var mirrored by mutableStateOf(false)
}

enum class Lamp { NONE, OFF, LIT }

/** Where he is on a page: whether he can only sit there, and how far off the edges of the screen are, in the units of the 3D world. */
class Perch(val sits: Boolean, val left: Float, val right: Float)

/** The words over the picture. */
data class Bubble(val kind: Kind, val who: Who, val title: String, val body: String, val chips: List<String> = emptyList(), val note: String = "") {
    enum class Kind { TALK, WATER, LISTEN }
}

/**
 * Runs the boy, and thatha and akka when they come to answer. He goes along to whatever page is showing, and stays still in his spot
 * there. He does something only while the home screen is showing: when it opens, every hour or so, when it's time for water, when a
 * notification comes, and when he is tapped.
 */
class Stage(
    private val scope: CoroutineScope,
    private val store: Store,
    private val frames: Frames,
    val voice: Voice,
    private val ear: Ear,
    private val brain: Brain,
    private val clock: () -> LocalDateTime = LocalDateTime::now,
) {
    val boy = Figure()
    val guest = Figure()
    var guestWho by mutableStateOf<Who?>(null); private set
    var bed by mutableFloatStateOf(0f); private set
    var lamp by mutableStateOf(Lamp.NONE); private set
    var bubble by mutableStateOf<Bubble?>(null); private set

    /** True while a story is told: the screen then stays on, since nobody touches it for minutes. */
    var telling by mutableStateOf(false); private set

    /** The page he is on, and his spot on each page; how often he has come to a page picks another spot each time. */
    var page by mutableIntStateOf(STREET); private set
    val perches = HashMap<Int, Perch>()
    private val visits = mutableStateMapOf<Int, Int>()
    fun visit(page: Int) = visits[page] ?: 0
    private val away get() = page != STREET

    /** Does what he was asked to do on the phone; false if that didn't work. */
    var act: suspend (Act) -> Boolean = { false }
    /** He was told to go to sleep, until he is tapped. */
    private var napping = false
    private var turn = 0

    /** Which side guests come from: the one where he isn't. */
    var guestLeft = false

    /** How far he can wander to the right, and how far off the screen a guest starts; set from the size of the picture. */
    var room = .8f
    var guestStart = .9f

    /** True once the street behind them has been drawn. Drawing it for the first time keeps a slow phone busy, so he waits for it. */
    var streetReady = false

    private enum class Pose { STAND, SIT, SLEEP }

    private var pose = Pose.STAND
    private var job: Job? = null
    /** True while the home screen is in view, with nothing over it. */
    var visible = false; private set
    private var hiddenAt: LocalDateTime? = null

    /** Something asked for while the home screen was covered, to do as soon as it shows again. */
    enum class Next { WATER, LISTEN, CHOOSE, AGAIN }
    var next: Next? = null
    /** A question to answer again, once Android has been asked for a permission. */
    var again: String? = null
    private var answered: CompletableDeferred<Boolean?>? = null
    private var asked: CompletableDeferred<String>? = null

    private val tamil get() = store.talk == "ta"
    private val busy get() = job?.isActive == true

    /** Asleep from 10 PM to 5 AM, sitting through midday and the evening, standing otherwise. Only the street has room for his mat. */
    private fun rest(hour: Int): Pose {
        val p = if (napping) Pose.SLEEP else usual(hour)
        return if (away && (p == Pose.SLEEP || perches[page]?.sits == true)) Pose.SIT else p
    }
    private fun dozes(hour: Int) = away && (napping || usual(hour) == Pose.SLEEP)
    private fun usual(hour: Int) = when (hour) {
        in 5..9, in 14..17 -> Pose.STAND
        in 10..13, in 18..21 -> Pose.SIT
        else -> Pose.SLEEP
    }

    // ---- what happens to him ----

    /** This page of the home screen came into view. He comes along from the page he was on. */
    fun shown(to: Int = STREET) {
        if (visible && to == page) return
        val from = page
        val was = visible
        if (visible) stop()
        visible = true
        val now = clock()
        val first = next
        next = null
        val gone = if (was) 0 else hiddenAt?.let { java.time.Duration.between(it, now).seconds } ?: Long.MAX_VALUE
        if (gone > 1800) napping = false
        if (from != to) { boy.image = null; perches.remove(to); page = to; visits[to] = visit(to) + 1 }
        run {
            if (from == to) settle(now.hour)
            withTimeoutOrNull(6000) { while (!streetReady) delay(50) }
            if (from != to) arrive(to > from, now.hour)
            if (first == null) delay(350)
            when {
                first == Next.WATER -> water()
                first == Next.LISTEN -> listen(true)
                first == Next.CHOOSE -> listen(false)
                first == Next.AGAIN -> again?.let { go(Pose.STAND); tell(brain.answer(it, clock(), tamil)); back() }
                !away && now.hour in 5..9 && store.wokeOn != now.toLocalDate().toString() -> { wake(now); if (waterDue(now)) water() }
                waterDue(now) -> water()
                actDue(now) -> act(now.hour)
                gone > 20 -> greet()
            }
        }
    }

    /** Walks in from the side he comes from, to his spot on this page. */
    private suspend fun arrive(right: Boolean, hour: Int) {
        val spot = withTimeoutOrNull(1500) { while (perches[page] == null) delay(20); perches[page] }
        bed = 0f
        lamp = if (hour in 18..21) Lamp.LIT else Lamp.NONE
        if (spot != null) {
            val start = if (right) -spot.left else spot.right
            val clip = if (right) "walkr" else "walkl"
            boy.x = start
            still(boy, clip)
            // a long way takes a quicker walk
            walk(boy, clip, 0f, STEP, (abs(start) / STEP / 1.7f).toInt().coerceIn(30, 66))
            play(if (right) "turnr" else "turnl", back = true)
        }
        pose = Pose.STAND
        boy.x = 0f
        still(boy, "stand")
        go(rest(hour)); settle(hour)
    }

    /** An app came to stand where he was, so he has another spot now. */
    fun moved(on: Int) { if (visible && on == page && !busy) run { settle(clock().hour); delay(150); feel(if (pose == Pose.SIT) "wowsit" else "wow") } }

    /** A notification came from this app. Only its name is known here, never what it says. */
    fun notice(app: String, tamilName: String?) {
        if (!visible) return
        scope.launch {
            withTimeoutOrNull(20_000) { while (busy) delay(300) }
            if (!visible || busy) return@launch
            run {
                val shown = if (tamil) tamilName ?: app else app
                val b = Bubble(Bubble.Kind.TALK, Who.BOY, shown, if (tamil) "புதிய அறிவிப்பு வந்திருக்கிறது." else "A notification has come.")
                bubble = b
                val night = usual(clock().hour) == Pose.SLEEP || napping
                if (pose == Pose.SLEEP) { play("stir", fps = 18); still(boy, "sleep"); delay(2500) } else coroutineScope {
                    val line = if (!tamil) Line("There’s a notification from $app.", false) else Line((tamilName?.let { "$it, " } ?: "") + "புதிய அறிவிப்பு வந்திருக்கிறது.", true)
                    val said = launch { if (!night) speak(Who.BOY, listOf(line)) }
                    feel(if (pose == Pose.SIT) "pointsit" else "point", hold = 1200)
                    said.join()
                    delay(1200)
                }
                bubble = null
                settle(clock().hour)
            }
        }
    }

    /** Another app, another screen or a locked phone: everything stops. */
    fun hidden() {
        if (!visible) return
        visible = false
        hiddenAt = clock()
        stop()
    }

    /** Called once a minute while the home screen is showing. */
    fun minute() {
        val now = clock()
        if (!visible || busy) return
        when {
            waterDue(now) -> run { water() }
            actDue(now) -> run { act(now.hour) }
            pose != rest(now.hour) -> run { go(rest(now.hour)); settle(now.hour) }
        }
    }

    /** On the screen saver he does one small thing after another, a few seconds apart, until it closes. */
    fun saver() {
        visible = true
        if (busy) return
        run {
            val hour = clock().hour
            pose = if (rest(hour) == Pose.SLEEP) Pose.SLEEP else Pose.STAND
            still(boy, if (pose == Pose.SLEEP) "sleep" else "stand")
            lamp = if (hour in 18..21) Lamp.OFF else Lamp.NONE
            withTimeoutOrNull(8000) { while (!streetReady) delay(100) }
            var turn = 0
            while (true) {
                delay(if (pose == Pose.SLEEP) 5000 else 2500)
                lively(clock().hour, turn++)
            }
        }
    }

    fun tapped(micAllowed: Boolean) {
        napping = false
        when (bubble?.kind) {
            Bubble.Kind.WATER -> answer(true)
            Bubble.Kind.LISTEN, Bubble.Kind.TALK -> { stop(); run { back() } }
            null -> run { listen(micAllowed) }
        }
    }

    /** Answers this as if it had been heard. */
    fun asked(question: String) {
        again = question
        next = Next.AGAIN
        // if the home screen is just coming back, shown() sees to it
        if (visible) run { delay(500); if (next == Next.AGAIN) { next = null; go(Pose.STAND); tell(brain.answer(question, clock(), tamil)); back() } }
    }

    fun answer(drank: Boolean) { answered?.complete(drank) }
    fun ask(question: String) { asked?.complete(question) }
    fun close() { stop(); if (visible) run { back() } }

    private fun waterDue(now: LocalDateTime) = store.water.isDue(now, store.waterAnswered)
    private fun actDue(now: LocalDateTime): Boolean {
        val s = now.atZone(java.time.ZoneId.systemDefault()).toEpochSecond() - store.actedAt
        return s < 0 || s >= store.actEvery * 60L
    }

    private fun acted() { store.actedAt = clock().atZone(java.time.ZoneId.systemDefault()).toEpochSecond() }

    private fun run(block: suspend () -> Unit) {
        val old = job
        job = scope.launch {
            old?.cancel(); old?.join()
            try { block() } catch (e: CancellationException) { throw e } finally { answered = null; asked = null }
        }
    }

    private fun stop() {
        job?.cancel()
        voice.stop()
        bubble = null
        guestWho = null
        guest.image = null
        boy.x = 0f
    }

    // ---- moving ----

    private suspend fun still(f: Figure, clip: String) { frames.one(clip)?.let { f.image = it } }

    /** Shows the clip once, in real time. [each] gets how far it has come, 0 to 1. */
    private suspend fun play(clip: String, f: Figure = boy, back: Boolean = false, fps: Int = 30, each: (Float) -> Unit = {}) {
        val list = frames.clip(clip)
        if (list.isEmpty()) { delay(100); return } // never spin if pictures are missing
        fun at(i: Int) = list[if (back) list.lastIndex - i else i]
        at(0).await()
        val pace = Pace(list.size, fps)
        val start = SystemClock.elapsedRealtime()
        fun ms() = SystemClock.elapsedRealtime() - start
        var i: Int? = 0
        var shown = 0
        while (i != null) {
            at(i).await()?.let { f.image = it }
            each(if (list.size > 1) i / (list.size - 1f) else 1f)
            shown++
            val next = pace.next(i, ms())
            delay(pace.wait(next ?: list.size, ms()))
            i = next
        }
        Log.d("Naal", "played $clip: $shown of ${list.size} pictures in ${ms()} ms")
    }

    /** [step] is how far one picture of the walk goes. */
    private suspend fun walk(f: Figure, clip: String, to: Float, step: Float, fps: Int = 30) {
        val list = frames.clip(clip)
        if (list.isEmpty()) { f.x = to; return }
        val from = f.x
        val pace = Pace(ceil(abs(to - from) / step).toInt() + 1, fps)
        list[0].await()
        val start = SystemClock.elapsedRealtime()
        fun ms() = SystemClock.elapsedRealtime() - start
        var i: Int? = 0
        while (i != null) {
            list[i % list.size].await()?.let { f.image = it }
            f.x = from + sign(to - from) * minOf(step * i, abs(to - from))
            val next = pace.next(i, ms())
            if (next != null) delay(pace.wait(next, ms()))
            i = next
        }
        f.x = to
    }

    private suspend fun fadeBed(to: Float) { val from = bed; for (i in 1..6) { bed = from + (to - from) * i / 6; delay(40) } }

    /** Put him in his resting place for this hour, without moving. */
    private suspend fun settle(hour: Int) {
        pose = rest(hour)
        boy.x = 0f
        rested(hour)
        bed = 0f
        lamp = if (hour in 18..21) Lamp.LIT else Lamp.NONE
    }

    private suspend fun rested(hour: Int = clock().hour) = still(boy, when (pose) { Pose.STAND -> "stand"; Pose.SIT -> if (dozes(hour)) "doze" else "sit"; Pose.SLEEP -> "sleep" })

    /** Shows what he, or a guest, feels for a moment. Most moods are drawn only on their way in and played back again on the way out. */
    private suspend fun feel(name: String, f: Figure = boy, hold: Long = 350) = when (name) {
        "dance" -> repeat(4) { play(name, f) }
        "clap" -> repeat(4) { play(name, f) }
        "cheer" -> repeat(2) { play(name, f) }
        "wave", "wavesit", "shrug" -> play(name, f)
        "laugh", "laughsit", "tlaugh", "alaugh" -> { play(name, f, fps = 26); delay(120); play(name, f, back = true, fps = 26); play(name, f, fps = 26); delay(hold); play(name, f, back = true, fps = 26) }
        else -> { play(name, f, fps = 26); delay(hold); play(name, f, back = true, fps = 26) }
    }

    private suspend fun go(to: Pose) {
        if (pose == to) return
        when (pose) {
            Pose.SLEEP -> { bed = 1f; play("rise"); pose = Pose.STAND; still(boy, "stand"); fadeBed(0f) }
            Pose.SIT -> { play("up"); pose = Pose.STAND; still(boy, "stand") }
            Pose.STAND -> Unit
        }
        if (to == Pose.SIT) { play("up", back = true); still(boy, "sit"); pose = Pose.SIT }
        if (to == Pose.SLEEP) { fadeBed(1f); play("rise", back = true); still(boy, "sleep"); bed = 0f; pose = Pose.SLEEP }
    }

    private suspend fun back() { val h = clock().hour; go(rest(h)); settle(h) }

    // ---- what he does by himself ----

    private suspend fun wake(now: LocalDateTime) {
        store.wokeOn = now.toLocalDate().toString()
        still(boy, "sleep")
        delay(700)
        bed = 1f
        play("wake") { bed = ((.64f - it) / .16f).coerceIn(0f, 1f) }
        pose = Pose.STAND
        still(boy, "stand")
        acted()
    }

    /** A small thing that fits the hour. */
    private suspend fun act(hour: Int) {
        acted()
        small(hour)
    }

    private suspend fun small(hour: Int) {
        go(rest(hour)); settle(hour)
        if (away) { mood(hour); settle(hour); return }
        if (napping) { play("stir", fps = 18); settle(hour); return }
        when (hour) {
            5 -> play("stretch", fps = 22)
            in 6..9 -> stroll()
            in 10..13 -> { repeat(4) { play("fan", fps = 28) }; still(boy, "sit") }
            in 14..17 -> { repeat(4) { play("ball", fps = 36) }; still(boy, "stand") }
            in 18..21 -> { lamp = Lamp.OFF; play("light", fps = 20) { if (it >= .6f) lamp = Lamp.LIT }; lamp = Lamp.LIT; still(boy, "sit") }
            else -> { play("stir", fps = 18); still(boy, "sleep") }
        }
        settle(hour)
    }

    /** What he does on the screen saver: standing, walking and sitting by day, and only turning over in his sleep at night. */
    private suspend fun lively(hour: Int, turn: Int) {
        val evening = hour in 18..21
        if (!evening) lamp = Lamp.NONE
        if (rest(hour) == Pose.SLEEP) { go(Pose.SLEEP); play("stir", fps = 18); still(boy, "sleep"); return }
        if (evening && lamp != Lamp.LIT) { go(Pose.SIT); lamp = Lamp.OFF; play("light", fps = 20) { if (it >= .6f) lamp = Lamp.LIT }; lamp = Lamp.LIT; still(boy, "sit"); return }
        val turns = when (hour) {
            in 5..9 -> listOf("stretch", "stroll", "wave", "ball", "cheer", "proud", "think")
            in 10..13 -> listOf("ball", "stroll", "fan", "laughsit", "drink", "dance", "wow")
            in 14..17 -> listOf("stroll", "ball", "wave", "laugh", "dance", "clap", "shy", "cheer")
            else -> listOf("wavesit", "laughsit", "stroll", "think", "cheer", "wave", "dance")
        }
        val what = turns[turn % turns.size]
        val sitting = what == "fan" || what.endsWith("sit")
        go(if (sitting) Pose.SIT else Pose.STAND)
        when (what) {
            "stroll" -> stroll()
            "ball" -> repeat(5) { play("ball", fps = 36) }
            "fan" -> repeat(5) { play("fan", fps = 28) }
            "dance", "cheer" -> repeat(2) { play(what) }
            "drink" -> { play("offer"); play("drink", fps = 24) }
            "stretch" -> play("stretch", fps = 22)
            else -> feel(what, hold = 700)
        }
        still(boy, if (sitting) "sit" else "stand")
    }

    /** Here and there: to the right, a look around, and back to his spot. */
    private suspend fun stroll() {
        play("turnr"); walk(boy, "walkr", room, STEP); play("turnr", back = true)
        still(boy, "stand"); delay(600)
        play("turnl"); walk(boy, "walkl", 0f, STEP); play("turnl", back = true)
        still(boy, "stand")
    }

    private suspend fun greet() { mood(clock().hour) }

    /** Something he feels like, another one each time. */
    private suspend fun mood(hour: Int) {
        if (dozes(hour)) repeat(2) { play("doze", fps = 14); play("doze", back = true, fps = 14) }
        else when (pose) {
            Pose.STAND -> feel(STANDING[turn++ % STANDING.size])
            Pose.SIT -> feel(SITTING[turn++ % SITTING.size])
            Pose.SLEEP -> play("stir", fps = 18)
        }
        rested(hour)
    }

    // ---- water ----

    private suspend fun water() = coroutineScope {
        val reply = CompletableDeferred<Boolean?>()
        go(Pose.STAND)
        answered = reply
        val (ta, en) = waterLine(clock().hour)
        bubble = Bubble(Bubble.Kind.WATER, Who.BOY, ta, en)
        val speech = launch { speak(Who.BOY, listOf(if (tamil) Line(ta, true) else Line(en, false))) }
        var n = 0
        while (n++ < 3 && !reply.isCompleted) play("dance")
        play("offer")
        val drank = withTimeoutOrNull(30_000) { reply.await() }
        speech.cancel()
        store.waterAnswered = clock()
        acted()
        when (drank) {
            true -> {
                bubble = Bubble(Bubble.Kind.TALK, Who.BOY, "சூப்பர்! ரொம்ப சந்தோஷம்.", "Super! See you next time.")
                play("drink", fps = 24)
                val s = launch { speak(Who.BOY, listOf(if (tamil) Line("சூப்பர்! ரொம்ப சந்தோஷம்.", true) else Line("Super! See you next time.", false))) }
                repeat(2) { play("cheer") }
                still(boy, "stand"); delay(900); s.cancel()
            }
            false -> {
                bubble = Bubble(Bubble.Kind.TALK, Who.BOY, "சரி, அப்புறம் வரேன்.", "Okay. I’ll ask you later.")
                play("sad", fps = 20)
                val s = launch { speak(Who.BOY, listOf(if (tamil) Line("சரி, அப்புறம் கேட்கிறேன்.", true) else Line("Okay. I’ll ask you later.", false))) }
                delay(2000); play("sad", back = true); play("offer", back = true); s.cancel()
            }
            null -> play("offer", back = true)
        }
        voice.stop()
        bubble = null
        still(boy, "stand")
        back()
    }

    private fun waterLine(hour: Int) = when (hour) {
        in 4..9 -> "காலை வணக்கம்! தண்ணீர் குடிங்க." to "Good morning! Time to drink water."
        in 10..13 -> "வெயில் அதிகம், தண்ணீர் குடிங்க!" to "It’s hot! Time to drink water."
        in 14..17 -> "வாங்க, தண்ணீர் குடிக்கலாம்!" to "Come on, it’s time to drink water!"
        in 18..20 -> "சாயங்காலம் ஆச்சு, தண்ணீர் குடிங்க!" to "Good evening! Time to drink water."
        else -> "தூங்கும் முன் கொஞ்சம் தண்ணீர்!" to "Time to drink water before you sleep."
    }

    // ---- listening and answering ----

    private suspend fun listen(micAllowed: Boolean) {
        if (store.aloud) scope.launch { voice.ready() } // so the answer isn't held up later
        go(Pose.STAND)
        val question = CompletableDeferred<String>()
        asked = question
        val chips = if (tamil) listOf("நேரம் என்ன?", "திருக்குறள்", "இன்று ஒரு தகவல்", "கதை சொல்லு", "நல்ல நேரம்", "இன்று என்ன நாள்?", "ஜோக் சொல்லு", "விடுகதை சொல்லு", "என்ன கேட்கலாம்?") else listOf("What’s the time?", "Thirukkural", "Thagaval", "Tell a story", "Nalla neram", "What’s the date?", "Tell a joke", "Ask a riddle", "What can I ask?")
        fun show(title: String, body: String) { bubble = Bubble(Bubble.Kind.LISTEN, Who.BOY, title, body, chips) }
        val listening = if (tamil) "கேட்கிறேன்…" else "I’m listening…"
        show(if (micAllowed) listening else if (tamil) "என்ன வேண்டும்?" else "What would you like to know?", "")
        play("ear")
        var heard: Heard? = if (!micAllowed) null else coroutineScope {
            val mic = async { ear.listen(tamil) { show(listening, it) } }
            select<Heard> { question.onAwait { Heard.Words(it) }; mic.onAwait { it } }.also { mic.cancel() }
        }
        if (heard == null || heard is Heard.Problem) {
            (heard as? Heard.Problem)?.let { show(if (tamil) "மன்னிக்கவும்" else "Sorry", it.message) }
            heard = withTimeoutOrNull(20_000) { question.await() }?.let { Heard.Words(it) }
        }
        play("ear", back = true)
        still(boy, "stand")
        when (heard) {
            is Heard.Words -> tell(brain.answer(heard.text, clock(), tamil))
            is Heard.Nothing -> {
                bubble = Bubble(Bubble.Kind.TALK, Who.BOY, if (tamil) "கேட்கவில்லை" else "I didn’t hear you", if (tamil) "என்னைத் தட்டி மீண்டும் சொல்லுங்கள்." else "Tap me and say it again.")
                play("shrug"); still(boy, "stand"); delay(1800)
            }
            else -> Unit
        }
        bubble = null
        back()
    }

    private suspend fun does(a: Act): Boolean = when (a) {
        Act.Water -> { store.waterAnswered = clock(); true }
        Act.Sleep -> { napping = true; true }
        else -> runCatching { act(a) }.onFailure { if (it is CancellationException) throw it; Log.w("Naal", "that didn’t work: $a", it) }.getOrDefault(false)
    }

    private fun cannot(): Reply = if (tamil) Reply(Who.BOY, "முடியவில்லை", "இந்த போனில் அது முடியவில்லை.", listOf(Line("இந்த போனில் அது முடியவில்லை.", true)), before = "shrug")
        else Reply(Who.BOY, "Sorry", "That didn’t work on this phone.", listOf(Line("Sorry, that didn’t work on this phone.", false)), before = "shrug")

    private suspend fun tell(asked: Reply) {
        val r = asked.act?.takeIf { it.first && !does(it) }?.let { cannot() } ?: asked
        if (!r.understood) { play("shrug"); still(boy, "stand") }
        if (r.who == Who.BOY) answerHimself(r) else {
            val thatha = r.who == Who.THATHA
            val walks = if (thatha) "twalk" else "awalk"
            val rests = if (thatha) "tstand" else "astand"
            val step = if (thatha) .01415f else .01665f
            val start = if (guestLeft) -guestStart else guestStart
            bubble = null
            guest.mirrored = guestLeft
            guest.x = start
            still(guest, walks)
            guestWho = r.who
            walk(guest, walks, 0f, step)
            still(guest, rests)
            r.before?.let { feel(it, guest) }
            val b = Bubble(Bubble.Kind.TALK, r.who, r.title, r.body)
            bubble = b
            try {
                telling = r.parts.size > 1
                for (part in r.parts.ifEmpty { listOf(r) }) {
                    bubble = b.copy(body = part.body)
                    talk(guest, if (thatha) "ttalk" else "atalk", rests, part)
                }
            } finally { telling = false }
            r.after?.let { feel(it, guest); still(guest, rests) }
            delay(300)
            bubble = null
            guest.mirrored = !guestLeft
            walk(guest, walks, start, step)
            guestWho = null
            guest.image = null
        }
        bubble = null
    }

    private suspend fun answerHimself(r: Reply) {
        fun show(p: Reply) { bubble = Bubble(if (p.choices.isEmpty()) Bubble.Kind.TALK else Bubble.Kind.LISTEN, Who.BOY, p.title, p.body, p.choices.map { it.first }) }
        bubble = null
        // an answer he has to think about shows once he has it
        if (r.before != "think") show(r)
        r.before?.let { feel(it); still(boy, "stand") }
        var then = r.act?.takeIf { !it.first }
        for (part in r.parts.ifEmpty { listOf(r) }) {
            show(part)
            val chosen = CompletableDeferred<String>()
            if (part.choices.isNotEmpty()) this.asked = chosen
            // a tap on a button doesn't wait for the end of his sentence
            val tap = coroutineScope {
                val words = async { talk(boy, r.clip ?: "talk", "stand", part); null }
                if (part.choices.isEmpty()) words.await() else select<String?> { chosen.onAwait { it }; words.onAwait { null } }.also { words.cancel(); voice.stop() }
            } ?: if (part.choices.isEmpty()) null else withTimeoutOrNull(part.pause.toLong()) { chosen.await() }
            still(boy, "stand")
            part.choices.firstOrNull { it.first == tap }?.second?.let { then = it }
        }
        r.after?.let { feel(it); still(boy, "stand") }
        bubble = null
        then?.let { if (!does(it)) { val c = cannot(); bubble = Bubble(Bubble.Kind.TALK, Who.BOY, c.title, c.body); feel("shrug"); talk(boy, "talk", "stand", c) } }
    }

    /**
     * The mouth moves only while the voice can be heard: not while the phone gets its voice ready, and not in the pauses.
     * Without a voice he stands still with his mouth closed, and the words stay up long enough to read.
     */
    private suspend fun talk(f: Figure, clip: String, rest: String, r: Reply) = coroutineScope {
        still(f, rest)
        val list = frames.clip(clip)
        val voiceDone = async { speak(r.who, r.say, asked = true) }
        val mouth = Mouth(list.size)
        var at = SystemClock.elapsedRealtime()
        var moving = false
        var begun = at
        while (!voiceDone.isCompleted) {
            val steps = ((SystemClock.elapsedRealtime() - at) * 26 / 1000).toInt()
            at += steps * 1000L / 26
            val heard = voice.heard
            if (heard != moving) { moving = heard; Log.d("Naal", if (heard) "mouth moves" else "mouth stops") }
            // a song goes on through its short breaths
            (if (clip == "sing") if (moving) ((SystemClock.elapsedRealtime() - begun) * 24 / 1000 % list.size).toInt() else { begun = SystemClock.elapsedRealtime(); null } else mouth.move(steps, heard))?.let { i -> list[i].await()?.let { f.image = it } }
            delay(1000L / 26)
        }
        if (moving) Log.d("Naal", "mouth stops")
        still(f, rest)
        if (!voiceDone.await()) {
            bubble = bubble?.copy(note = whyQuiet(r.say.any { it.tamil }))
            delay((3000L + r.body.length * 55L).coerceAtMost(18_000))
        } else {
            // a list that he only mentions stays up long enough to read
            val unsaid = r.body.length - r.say.sumOf { it.text.length }
            delay(if (unsaid > 60) (unsaid * 55L).coerceAtMost(15_000) else 700)
        }
    }

    /** He keeps quiet by himself on silent and vibrate, but someone who has [asked] gets an answer they can hear. */
    private suspend fun speak(who: Who, lines: List<Line>, asked: Boolean = false): Boolean = lines.isEmpty() || store.aloud && (asked || voice.allowed()) && voice.say(who, lines)

    private fun whyQuiet(tamilWords: Boolean): String = if (!store.aloud) "" else when (voice.quiet) {
        Quiet.NO_VOLUME -> "The media volume is at zero. Press volume up to hear the answer."
        Quiet.NO_ENGINE -> "This phone has no working text-to-speech. Look in Naal’s settings, Phone’s voices."
        Quiet.NO_LANGUAGE -> "This phone has no ${if (tamilWords) "Tamil" else "English"} voice yet. Add it in Naal’s settings, Phone’s voices."
        Quiet.FAILED -> "The phone’s voice stopped working just now. Look in Naal’s settings, Phone’s voices."
        null -> ""
    }

    companion object {
        /** The page with the street, between the month and the apps. */
        const val STREET = 1
        private const val STEP = .01665f
        private val STANDING = listOf("wave", "laugh", "shy", "cheer", "proud", "clap", "think", "wave", "sulk", "wow")
        private val SITTING = listOf("wavesit", "laughsit", "wavesit", "wowsit")
    }
}
