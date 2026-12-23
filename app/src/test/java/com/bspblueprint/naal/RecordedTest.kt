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
