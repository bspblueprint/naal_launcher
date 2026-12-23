package com.bspblueprint.naal.talk

import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice as AndroidVoice
import android.util.Log
import com.bspblueprint.naal.Store
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Why nobody could be heard, so that the words on the screen can say it. */
enum class Quiet { NO_ENGINE, NO_LANGUAGE, NO_VOLUME, FAILED }

/**
 * Everyone's voice. In Tamil they speak with Naal's own recordings. English, any Tamil that was never recorded, and everything of
 * someone who was given another voice in the settings, comes from the phone's offline voices, with their own pitch and pace.
 */
class Voice(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var done: CompletableDeferred<Unit>? = null
    private var last = ""
    private var failed = false
    private val main = Handler(Looper.getMainLooper())
    private val audio get() = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val store = Store.of(context)
    private val recorded = Recorded(context.applicationContext)
    private var recording: Job? = null
    private val opening = Mutex()
    private val one = Mutex()
    private val ends = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()

    /** The sound of each line being said now, and the one that is playing. The engine tells about them on its own threads. */
    private val sounds = ConcurrentHashMap<String, Sound>()
    @Volatile private var playing: Sound? = null

    /** True only while words can be heard: not while the engine gets ready, and not in the pauses. */
    val heard: Boolean get() = playing?.heard(SystemClock.elapsedRealtime()) == true

    /** What went wrong the last time, or null if everything was said. */
    var quiet: Quiet? = null; private set

    private suspend fun open(engine: String?): TextToSpeech? {
        val ready = CompletableDeferred<Boolean>()
        val t = TextToSpeech(context.applicationContext, { ready.complete(it == TextToSpeech.SUCCESS) }, engine)
        if (withTimeoutOrNull(5000) { ready.await() } != true) { t.shutdown(); return null }
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            private fun sound(id: String?) = id?.let { sounds[it] }
            private fun end(id: String?, bad: Boolean = false) { sound(id)?.let { if (playing === it) { playing = null; Log.d("Naal", "voice ends") } }; id?.let { ends.remove(it) }?.complete(!bad); main.post { if (bad) failed = true; if (id == last) done?.complete(Unit) } }
            override fun onBeginSynthesis(id: String?, rate: Int, format: Int, channels: Int) { sound(id)?.format(rate, channels, format == AudioFormat.ENCODING_PCM_16BIT) }
            override fun onAudioAvailable(id: String?, audio: ByteArray?) { if (audio != null) sound(id)?.add(audio) }
            override fun onStart(id: String?) { sound(id)?.let { it.started(SystemClock.elapsedRealtime()); playing = it; Log.d("Naal", "voice starts") } }
            override fun onDone(id: String?) = end(id)
            @Deprecated("Deprecated in Java") override fun onError(id: String?) = end(id, true)
            override fun onError(id: String?, code: Int) { Log.w("Naal", "the voice stopped with error $code"); end(id, true) }
            override fun onStop(id: String?, interrupted: Boolean) = end(id)
        })
        return t
    }

    /** The phone's chosen speech engine, or Google's when the chosen one doesn't start. */
    private suspend fun engine(): TextToSpeech? = opening.withLock { tts ?: (open(null) ?: open(GOOGLE)).also { tts = it } }

    /** The engine for these languages. The phone maker's own often has no Tamil; Google's may. */
    private suspend fun right(tamil: List<Boolean>): TextToSpeech? {
        val t = engine() ?: return null
        if (tamil.all { t.use(it) } || t.defaultEngine == GOOGLE) return t
        val g = open(GOOGLE) ?: return t
        if (!tamil.all { g.use(it) }) { g.shutdown(); return t }
        t.shutdown(); tts = g
        return g
    }

    /** Starts the engine ahead of time, so that the first word comes sooner. */
    suspend fun ready() { engine() }

    /** Turns the engine to this language; false if it doesn't have it. */
    private fun TextToSpeech.use(tamil: Boolean): Boolean {
        val wants = if (tamil) listOf(Locale("ta", "IN"), Locale("ta")) else listOf(Locale("en", "IN"), Locale.UK, Locale.US, Locale.ENGLISH)
        return wants.any { runCatching { setLanguage(it) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE }
    }

    /** The voices of a language that are on this phone, India's first. Those that need the internet only count when there is no other. */
    private fun TextToSpeech.installed(tamil: Boolean): List<AndroidVoice> {
        val here = runCatching { voices }.getOrNull().orEmpty().filter { it.locale.language == (if (tamil) "ta" else "en") && "notInstalled" !in it.features }
        val offline = here.filter { !it.isNetworkConnectionRequired }.ifEmpty { here }
        // "ta-IN-language" is only another name for one of the others
        val named = offline.filter { !it.name.endsWith("-language") }.ifEmpty { offline }
        val india = named.filter { it.locale.country == "IN" }
        return (if (india.size > 1) india else named).sortedWith(compareBy({ it.locale.country != "IN" }, { it.name })).take(8)
    }

    /** Has the engine say a few words into a file and finds how high the voice is. */
    private suspend fun TextToSpeech.tone(v: AndroidVoice, tamil: Boolean): Float? {
        val file = File(context.cacheDir, "voice.wav")
        val id = "tone-${System.nanoTime()}"
        val end = CompletableDeferred<Boolean>().also { ends[id] = it }
        voice = v
        setPitch(1f); setSpeechRate(1f)
        val text = if (tamil) "வணக்கம், நான் பேசுகிறேன்." else "Hello, this is how I speak."
        val said = synthesizeToFile(text, Bundle(), file, id) == TextToSpeech.SUCCESS && withTimeoutOrNull(6000) { end.await() } == true
        ends.remove(id)
        return if (said) withContext(Dispatchers.Default) { runCatching { Tone.ofWav(file.readBytes()) }.getOrNull().also { file.delete() } } else null
    }

    /** Who speaks this language here. Voices whose names say nothing are listened to once, women first. */
    private suspend fun TextToSpeech.listed(tamil: Boolean): List<Speaker> {
        var all = installed(tamil)
        // an engine that has only just started may not know its voices yet
        for (i in 1..5) if (all.isEmpty()) { delay(200); all = installed(tamil) }
        for (v in all) if (v.name !in store.voiceHz && Cast.sexByName(v.name) == null) {
            val hz = tone(v, tamil) ?: continue
            Log.d("Naal", "voice ${v.name}: ${hz.toInt()} Hz")
            store.voiceHz += v.name to hz.toInt().toString()
        }
        return all.map { v -> Speaker(v.name, Cast.sexByName(v.name) ?: store.voiceHz[v.name]?.toFloatOrNull()?.let(Cast::sexByTone)) }.sortedBy { it.sex?.ordinal ?: 2 }
    }

    /** The voices to choose from in the settings. */
    suspend fun speakers(tamil: Boolean): List<Speaker> {
        val t = right(listOf(tamil)) ?: return emptyList()
        return one.withLock { if (t.use(tamil)) t.listed(tamil) else emptyList() }
    }

    /** True if Naal has Tamil voices of its own. */
    suspend fun hasOwn() = withContext(Dispatchers.IO) { recorded.any }

    /** True unless the phone is on silent or vibrate. What he says by himself waits for that; an answer to a tap doesn't. */
    fun allowed(): Boolean = audio.ringerMode == AudioManager.RINGER_MODE_NORMAL

    /** Says the lines and returns when they are finished. False if not all of them could be said; [quiet] then says why. */
    suspend fun say(who: Who, lines: List<Line>): Boolean {
        quiet = null
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) { quiet = Quiet.NO_VOLUME; return false }
        val own = store.voiceOf(who, true) == null
        val clips = withContext(Dispatchers.IO) { lines.map { l -> if (own && l.tamil) recorded.find(who, l.text)?.let { c -> if (l.sung) c.map { it.first to 0 } else c.dropLast(1) + (c.last().first to c.last().second + l.rest) } else null } }
        var i = 0
        while (i < lines.size) {
            val start = i
            if (clips[i] != null) {
                while (i < lines.size && clips[i] != null) i++
                // the phone gets its voice ready meanwhile, if it speaks next
                if (!play(who, clips.subList(start, i).filterNotNull().flatten(), i < lines.size)) return false
            } else {
                while (i < lines.size && clips[i] == null) i++
                if (!phone(who, lines.subList(start, i))) return false
            }
        }
        return true
    }

    private suspend fun play(who: Who, clips: List<Pair<Recorded.Clip, Int>>, more: Boolean): Boolean = coroutineScope {
        Log.d("Naal", "speaking as $who with Naal's own voice")
        val sound = Sound()
        var good = true
        var stopped = false
        if (more) launch { ready() }
        val job = launch {
            try {
                recorded.play(clips, sound) { playing = sound; Log.d("Naal", "voice starts") }
            } catch (e: CancellationException) { stopped = true; throw e } catch (e: Exception) { Log.w("Naal", "a recording could not be played", e); good = false } finally {
                if (playing === sound) { playing = null; Log.d("Naal", "voice ends") }
            }
        }
        recording = job
        job.join()
        if (recording === job) recording = null
        if (!good) quiet = Quiet.FAILED
        good && !stopped
    }

    /** The same, with the phone's voices. */
    private suspend fun phone(who: Who, lines: List<Line>): Boolean {
        val t = right(lines.map { it.tamil }) ?: run { quiet = Quiet.NO_ENGINE; return false }
        t.stop()
        // everyone's own voice, found before the first word, since the engine may have to listen to its voices first
        val cast = one.withLock {
            lines.map { it.tamil }.distinct().filter { t.use(it) }.associateWith { tamil ->
                val chosen = store.voiceOf(who, tamil)
                val all = t.listed(tamil)
                all.firstOrNull { it.name == chosen } ?: Cast.pick(who, all)
            }
        }
        val wait = CompletableDeferred<Unit>()
        done = wait
        sounds.clear()
        playing = null
        last = ""
        failed = false
        var queued = 0
        for ((i, l) in lines.withIndex()) {
            if (!t.use(l.tamil)) { quiet = Quiet.NO_LANGUAGE; continue }
            // the engine keeps the last voice and pitch it was given, so both are set again for every line
            val s = cast[l.tamil]
            t.installed(l.tamil).firstOrNull { it.name == s?.name }?.let { t.voice = it }
            t.setPitch(Cast.pitch(who, s?.sex)); t.setSpeechRate(Cast.rate(who))
            Log.d("Naal", "speaking as $who with ${s?.name}, ${s?.sex}")
            val id = "naal-${System.nanoTime()}-$i"
            sounds[id] = Sound()
            if (t.speak(l.text, if (queued == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, Bundle(), id) == TextToSpeech.SUCCESS) { last = id; queued++ } else quiet = Quiet.FAILED
        }
        if (queued == 0) return false
        if (withTimeoutOrNull(60_000) { wait.await() } == null || failed) quiet = Quiet.FAILED
        return quiet == null
    }

    fun stop() { recording?.cancel(); playing = null; sounds.clear(); tts?.stop(); done?.complete(Unit) }
    fun close() { stop(); tts?.shutdown(); tts = null }

    private companion object { const val GOOGLE = "com.google.android.tts" }
}
