package com.bspblueprint.naal

import com.bspblueprint.naal.apps.TamilNames
import com.bspblueprint.naal.calendar.Words
import com.bspblueprint.naal.talk.Brain
import com.bspblueprint.naal.talk.Counted
import com.bspblueprint.naal.talk.Kurals
import com.bspblueprint.naal.talk.Phone
import com.bspblueprint.naal.talk.Recorded
import com.bspblueprint.naal.talk.Reply
import com.bspblueprint.naal.talk.Script
import com.bspblueprint.naal.talk.Stories
import com.bspblueprint.naal.talk.Who
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import java.time.LocalDate

class RecordedTest {
    private val assets = File("src/main/assets")
    private val clips = File(assets, "voice/index.tsv").useLines { Recorded.index(it) }
    private val kurals = Kurals(File(assets, "kural.tsv").readLines().asSequence())
    private val stories = Stories(File(assets, "stories.txt").readText())
    private val brain = Brain({ stories }) { kurals }
    private val today = LocalDate.of(2026, 12, 23)

    private fun check(who: Who, text: String) = assertNotNull("$who: $text", Recorded.find(clips, who, text))
    private fun check(r: Reply) { for (l in r.say) if (l.tamil) check(r.who, l.text) }

    @Test fun `every Thirukkural and its meaning is recorded`() { for (n in 1..kurals.size) check(brain.answer("குறள் $n", today.atTime(9, 0), true)) }

    @Test fun `every story is recorded`() {
        for (s in stories.thagaval + stories.morals) for (p in s.parts) for (t in Stories.sentences(p)) assertNotNull(t, Recorded.find(clips, Who.THATHA, t))
    }

    @Test fun `every time of day is recorded`() { for (m in 0L until 1440L) check(brain.answer("நேரம் என்ன", today.atStartOfDay().plusMinutes(m), true)) }

    @Test fun `what he answers about the days is recorded, for years ahead`() {
        val asks = listOf("இன்று என்ன நாள்", "நாளை என்ன தேதி", "நல்ல நேரம்", "ராகு காலம்", "எமகண்டம்", "குளிகை", "திதி", "கதை", "வணக்கம்", "xyzzy")
        for (d in 0L..1600L step 8) for (q in asks) check(brain.answer(q, today.plusDays(d).atTime((5 + d / 8 % 15).toInt(), 0), true))
        val rare = listOf("அமாவாசை", "பௌர்ணமி", "முகூர்த்த", "பண்டிகை", "pusam", "pongal", "deepavali", "vaikun", "visakam", "arudra", "navarat")
        for (d in 0L..360L step 40) for (q in rare) check(brain.answer(q, today.plusDays(d).atTime(9, 0), true))
    }

    @Test fun `the word of the day is recorded`() { for (w in Words.all) check(Who.AKKA, "${w.ta}. ${w.sentence}") }

    @Test fun `what he says when he does something is recorded`() {
        var level = 57 to false
        val phone = object : Phone {
            override fun apps() = listOf("wa" to listOf("WhatsApp", "வாட்ஸ்அப்"))
            override fun people() = listOf("Amma" to "1", "Ravi A" to "2", "Ravi B" to "3")
            override fun battery() = level
        }
        val brain = Brain({ stories }, phone) { kurals }
        val now = today.atTime(9, 0)
        fun ask(q: String) { val r = brain.answer(q, now, true); check(r); r.parts.forEach(::check) }
        for (q in listOf("டார்ச் ஆன்", "டார்ச் ஆஃப்", "சத்தம் கூட்டு", "சத்தம் குறை", "சத்தம் ஆஃப்", "கருப்பு தீம்", "கருப்பு தீம் ஆஃப்", "காலண்டர் காட்டு", "வாட்ஸ்அப் திற", "அம்மாவை கூப்பிடு", "ரவியை கூப்பிடு", "அலாரம்", "டைமர்", "தண்ணீர் குடித்தேன்", "நூறு வகுத்தல் பூஜ்ஜியம்", "தூங்கு", "நன்றி", "கிறிஸ்துமஸ் எப்போது", "என்ன கேட்கலாம்")) ask(q)
        repeat(16) { ask("ஜோக் சொல்லு"); ask("விடுகதை சொல்லு"); ask("பாட்டு பாடு") }
        for (n in 0..100) { level = n to (n % 2 == 0); ask("பேட்டரி எவ்வளவு") }
        for (h in 1..12) for (m in 0..59) { ask("காலை $h மணி $m நிமிடம் அலாரம்"); ask("மாலை $h மணி $m நிமிடம் அலாரம்") }
        for (n in 1..180) { ask("$n நிமிடம் டைமர்"); ask("$n நொடி டைமர்") }
        for (v in (0..99_99_999 step 1237) + (0..1100) + listOf(100_000, 5000, 21_000)) for (d in listOf(0.0, .5, .25)) { check(Who.BOY, Counted.said(v + d)); check(Who.BOY, "விடை, " + Counted.said(-v - d)) }
        for (n in TamilNames.names) check(Who.BOY, "$n, புதிய அறிவிப்பு வந்திருக்கிறது.")
        for (t in listOf("இந்த போனில் அது முடியவில்லை.", "வாட்ஸ்அப், திறக்கிறேன்.")) check(Who.BOY, t)
    }

    @Test fun `the files hold what the index says`() {
        for ((name, list) in clips.values.groupBy { it.file }) RandomAccessFile(File(assets, "voice/$name.pak"), "r").use { f ->
            assertEquals(list.maxOf { it.from + it.length }, f.length())
            for (c in list) { f.seek(c.from); assertEquals('O'.code, f.read()); assertEquals('g'.code, f.read()) }
        }
    }

    @Test fun `lines are cut where a speaker pauses`() {
        assertEquals(listOf("இப்போது காலை 10 மணி", "30 நிமிடம்."), Script.pieces("இப்போது காலை 10 மணி 30 நிமிடம்."))
        assertEquals(listOf("தைப்பூசம்", "22 ஜனவரி", "2027,", "வெள்ளிக்கிழமை,", "தை 8.", "இன்னும் 30 நாட்கள்."), Script.pieces("தைப்பூசம் 22 ஜனவரி 2027, வெள்ளிக்கிழமை, தை 8. இன்னும் 30 நாட்கள்."))
        assertNull(Recorded.find(clips, Who.BOY, "இது பதிவு செய்யப்படவில்லை."))
    }
}
