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
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Why nobody could be heard, so that the words on the screen can say it. */
enum class Quiet { NO_ENGINE, NO_LANGUAGE, NO_VOLUME, FAILED }

/** The phone's own offline voices. Each person has their own pitch and pace. */
class Voice(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var done: CompletableDeferred<Unit>? = null
    private var last = ""
    private var failed = false
    private val main = Handler(Looper.getMainLooper())
    private val audio get() = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val opening = Mutex()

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
            private fun end(id: String?, bad: Boolean = false) { sound(id)?.let { if (playing === it) { playing = null; Log.d("Naal", "voice ends") } }; main.post { if (bad) failed = true; if (id == last) done?.complete(Unit) } }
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

    /** Starts the engine ahead of time, so that the first word comes sooner. */
    suspend fun ready() { engine() }

    private fun TextToSpeech.use(tamil: Boolean): Boolean {
        val wants = if (tamil) listOf(Locale("ta", "IN"), Locale("ta")) else listOf(Locale("en", "IN"), Locale.UK, Locale.US, Locale.ENGLISH)
        val want = wants.firstOrNull { runCatching { setLanguage(it) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE } ?: return false
        // stay offline where this language has an offline voice
        runCatching { voices?.filter { it.locale.language == want.language && !it.isNetworkConnectionRequired && "notInstalled" !in it.features }?.let { v ->
            (v.firstOrNull { it.locale.country == want.country } ?: v.firstOrNull())?.let { pick -> if (voice?.isNetworkConnectionRequired != false) voice = pick }
        } }
        return true
    }

    /** True unless the phone is on silent or vibrate. What he says by himself waits for that; an answer to a tap doesn't. */
    fun allowed(): Boolean = audio.ringerMode == AudioManager.RINGER_MODE_NORMAL

    /** Says the lines and returns when they are finished. False if this phone couldn't say all of them; [quiet] then says why. */
    suspend fun say(who: Who, lines: List<Line>): Boolean {
        quiet = null
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) { quiet = Quiet.NO_VOLUME; return false }
        var t = engine() ?: run { quiet = Quiet.NO_ENGINE; return false }
        // the phone maker's own engine often has no Tamil; Google's may
        if (lines.any { !t.use(it.tamil) } && t.defaultEngine != GOOGLE) open(GOOGLE)?.let { g ->
            if (lines.all { l -> g.use(l.tamil) }) { t.shutdown(); tts = g; t = g } else g.shutdown()
        }
        t.stop()
        val (pitch, rate) = when (who) { Who.BOY -> 1.45f to 1f; Who.AKKA -> 1.12f to 1f; Who.THATHA -> .72f to .86f }
        t.setPitch(pitch); t.setSpeechRate(rate)
        val wait = CompletableDeferred<Unit>()
        done = wait
        sounds.clear()
        playing = null
        last = ""
        failed = false
        var queued = 0
        for ((i, l) in lines.withIndex()) {
            if (!t.use(l.tamil)) { quiet = Quiet.NO_LANGUAGE; continue }
            val id = "naal-${System.nanoTime()}-$i"
            sounds[id] = Sound()
            if (t.speak(l.text, if (queued == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, Bundle(), id) == TextToSpeech.SUCCESS) { last = id; queued++ } else quiet = Quiet.FAILED
        }
        if (queued == 0) return false
        if (withTimeoutOrNull(60_000) { wait.await() } == null || failed) quiet = Quiet.FAILED
        return quiet == null
    }

    fun stop() { playing = null; sounds.clear(); tts?.stop(); done?.complete(Unit) }
    fun close() { stop(); tts?.shutdown(); tts = null }

    private companion object { const val GOOGLE = "com.google.android.tts" }
}
