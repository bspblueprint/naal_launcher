package com.bspblueprint.naal

import android.os.Bundle
import android.os.Debug
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.naal.talk.Brain
import com.bspblueprint.naal.talk.Mel
import com.bspblueprint.naal.talk.Kurals
import com.bspblueprint.naal.talk.Phone
import com.bspblueprint.naal.talk.Reply
import com.bspblueprint.naal.talk.Stories
import com.bspblueprint.naal.talk.Sentence
import com.bspblueprint.naal.talk.TamilModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDateTime
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Has the test phone's Tamil voices ask questions, and checks that they are understood the way a microphone would bring them. */
@RunWith(AndroidJUnit4::class)
class TamilListeningTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** What is asked, and the title of the right answer. */
    private val questions = listOf(
        "மணி எத்தனை ஆச்சு" to "8:05 AM", "நேரம் என்ன" to "8:05 AM", "இன்னைக்கு என்ன தேதி" to "மார்கழி 8", "நாளை என்ன தேதி" to "மார்கழி 9",
        "திருக்குறள் சொல்லு" to "குறள்", "ஒரு குறள் சொல்லுங்க" to "குறள்", "நல்ல நேரம் எப்போது" to "நல்ல நேரம்", "ராகு காலம் எப்போ" to "ராகு காலம்",
        "எமகண்டம் எப்போது" to "எமகண்டம்", "குளிகை நேரம் என்ன" to "குளிகை", "அமாவாசை என்றைக்கு" to "அமாவாசை", "பௌர்ணமி எப்போது" to "பௌர்ணமி",
        "தைப்பூசம் எப்போது" to "தைப்பூசம்", "பொங்கல் எப்போ வருது" to "தைப்பொங்கல்", "தீபாவளி என்றைக்கு" to "தீபாவளி", "வணக்கம்" to "வணக்கம்!",
        "தண்ணீர் குடிச்சிட்டேன்" to "சூப்பர்!", "என் செருப்பு எங்கே" to "புரியவில்லை",
    )

    /** What he is asked to do. What he heard must have him do the same as the words themselves. */
    private val commands = listOf(
        "கேமராவை திற", "யூடியூப் திற", "ரவிக்கு கால் பண்ணு", "டார்ச் ஆன் பண்ணு", "சத்தம் கூட்டு", "காலை ஆறு மணிக்கு எழுப்பு", "பத்து நிமிடம் டைமர்",
        "பேட்டரி எவ்வளவு", "நூறு கூட்டல் ஐம்பது", "காலண்டர் காட்டு", "கருப்பு தீம் போடு", "டான்ஸ் ஆடு", "ஒரு பாட்டு பாடு", "விடுகதை சொல்லு",
    )
    private val phone = object : Phone {
        override fun apps() = listOf("cam" to listOf("Camera", "படக்கருவி"), "yt" to listOf("YouTube", "யூடியூப்"), "wa" to listOf("WhatsApp", "வாட்ஸ்அப்"), "map" to listOf("Maps", "வரைபடம்"), "set" to listOf("Settings", "அமைப்புகள்"))
        override fun people() = listOf("Amma" to "1", "Ravi" to "2", "Raghu" to "3")
        override fun battery() = 50 to false
    }
    private fun Reply.done() = listOf(act, choices.map { it.second }, after, if (after == null && act == null && choices.isEmpty()) title else null)

    private fun wav(f: File): FloatArray {
        val b = f.readBytes()
        fun two(i: Int) = (b[i].toInt() and 0xff) or (b[i + 1].toInt() shl 8)
        val rate = (two(24) and 0xffff) or (two(26) shl 16)
        val n = (b.size - 44) / 2
        // to 16 kHz, taking the average over each new sample's time first
        val by = rate / Mel.RATE.toFloat()
        return FloatArray((n / by).toInt() - 1) { i -> val p = i * by; val k = p.toInt(); ((two(44 + 2 * k) * (1 - (p - k)) + two(44 + 2 * minOf(k + 1, n - 1)) * (p - k)) / 32768f) }
    }

    @Test fun understandsTamil() {
        val ready = CountDownLatch(1)
        val tts = TextToSpeech(context, { ready.countDown() }, "com.google.android.tts")
        assertTrue(ready.await(20, TimeUnit.SECONDS))
        Thread.sleep(3000)
        tts.setLanguage(Locale("ta", "IN"))
        val voices = tts.voices.filter { it.locale.language == "ta" && !it.name.endsWith("-language") }.sortedBy { it.name }
        assertTrue("this phone has no Tamil voice", voices.isNotEmpty())
        val brain = Brain({ Stories.load(context) }) { Kurals.load(context) }
        val doing = Brain({ Stories.load(context) }, phone) { Kurals.load(context) }
        val now = LocalDateTime.of(2026, 12, 23, 8, 5)
        var right = 0
        var wrong = 0
        val first = Debug.getPss()
        for (v in voices) for ((ask, want) in questions + commands.map { it to null }) {
            val f = File(context.cacheDir, "ask.wav").also { it.delete() }
            val said = CountDownLatch(1)
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) = said.countDown()
                @Deprecated("Deprecated in Java") override fun onError(id: String?) = said.countDown()
            })
            tts.voice = v
            tts.synthesizeToFile(ask, Bundle(), f, "ask")
            if (!said.await(20, TimeUnit.SECONDS) || f.length() < 5000) { Log.i("Listening", "${v.name} said nothing"); continue }
            // half a second of a quiet room, the question, and the quiet that ends it
            val room = java.util.Random(1)
            val spoken = wav(f)
            val all = FloatArray(8000 + spoken.size + 20000) { i -> (spoken.getOrNull(i - 8000) ?: 0f) * .5f + room.nextGaussian().toFloat() * .0012f }
            val s = Sentence()
            var at = 0
            while (at + Sentence.PIECE <= all.size && s.state != Sentence.State.DONE) { s.add(ShortArray(Sentence.PIECE) { (all[at + it].coerceIn(-1f, 1f) * 32767).toInt().toShort() }); at += Sentence.PIECE }
            val words = runBlocking { TamilModel.words(context, s.sound()) }
            val r = (if (want == null) doing else brain).answer(words, now, true)
            val ok = if (want == null) r.done() == doing.answer(ask, now, true).done() else r.title.startsWith(want)
            if (ok) right++ else if (r.understood) wrong++
            Log.i("Listening", "${if (ok) "ok   " else "WRONG"} ${v.name}: $ask -> $words -> ${r.act ?: r.title}")
        }
        Log.i("Listening", "RESULT right $right, answered something else $wrong, of ${voices.size * (questions.size + commands.size)}; memory before ${first / 1024} MB, with the model ${Debug.getPss() / 1024} MB")
        assertTrue("$right right", right >= voices.size * (questions.size + commands.size) * 85 / 100)
        assertTrue("$wrong wrong", wrong <= voices.size * (questions.size + commands.size) * 5 / 100)
    }
}
