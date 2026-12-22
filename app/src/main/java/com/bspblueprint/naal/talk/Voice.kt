package com.bspblueprint.naal.talk

import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** The phone's own offline voices. Each person has their own pitch and pace. */
class Voice(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = CompletableDeferred<Boolean>()
    private var done: CompletableDeferred<Unit>? = null
    private var last = ""
    private val main = Handler(Looper.getMainLooper())

    private suspend fun engine(): TextToSpeech? {
        if (tts == null) {
            ready = CompletableDeferred()
            tts = TextToSpeech(context.applicationContext) { ready.complete(it == TextToSpeech.SUCCESS) }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                private fun end(id: String?) { main.post { if (id == last) done?.complete(Unit) } }
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) = end(id)
                @Deprecated("Deprecated in Java") override fun onError(id: String?) = end(id)
                override fun onError(id: String?, code: Int) = end(id)
                override fun onStop(id: String?, interrupted: Boolean) = end(id)
            })
        }
        if (withTimeoutOrNull(6000) { ready.await() } == true) return tts
        tts?.shutdown(); tts = null
        return null
    }

    /** On silent or vibrate he keeps quiet and only shows the words. */
    fun allowed(): Boolean = (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).ringerMode == AudioManager.RINGER_MODE_NORMAL

    /** Says the lines and returns when they are finished. False if this phone couldn't say all of them. */
    suspend fun say(who: Who, lines: List<Line>): Boolean {
        val t = engine() ?: return false
        t.stop()
        val (pitch, rate) = when (who) { Who.BOY -> 1.45f to 1f; Who.AKKA -> 1.12f to 1f; Who.THATHA -> .72f to .86f }
        t.setPitch(pitch); t.setSpeechRate(rate)
        var all = true
        val wait = CompletableDeferred<Unit>()
        done = wait
        last = ""
        var queued = 0
        for ((i, l) in lines.withIndex()) {
            val want = if (l.tamil) Locale("ta", "IN") else Locale("en", "IN")
            if (t.setLanguage(want) < TextToSpeech.LANG_AVAILABLE) { all = false; continue }
            // stay offline where this language has an offline voice
            runCatching { t.voices?.filter { it.locale.language == want.language && !it.isNetworkConnectionRequired && "notInstalled" !in it.features }?.let { v ->
                (v.firstOrNull { it.locale.country == want.country } ?: v.firstOrNull())?.let { pick -> if (t.voice?.isNetworkConnectionRequired == true) t.voice = pick }
            } }
            val id = "naal-${System.nanoTime()}-$i"
            if (t.speak(l.text, if (queued == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, Bundle(), id) == TextToSpeech.SUCCESS) { last = id; queued++ } else all = false
        }
        if (queued == 0) return false
        withTimeoutOrNull(60_000) { wait.await() }
        return all
    }

    fun stop() { tts?.stop(); done?.complete(Unit) }
    fun close() { stop(); tts?.shutdown(); tts = null }
}
