package com.bspblueprint.naal

import com.bspblueprint.naal.talk.Brain
import com.bspblueprint.naal.talk.Kurals
import com.bspblueprint.naal.talk.Stories
import com.bspblueprint.naal.talk.Who
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

class BrainTest {
    private val kurals = Kurals(File("src/main/assets/kural.tsv").readLines().asSequence())
    private val stories = Stories(File("src/main/assets/stories.txt").readText())
    private val brain = Brain({ stories }) { kurals }
    private val now = LocalDateTime.parse("2026-12-22T10:05")
    private fun ask(q: String, tamil: Boolean = false) = brain.answer(q, now, tamil)

    @Test fun `all 1330 couplets are there`() {
        assertEquals(1330, kurals.size)
        assertEquals("கற்க கசடறக் கற்பவை கற்றபின்", kurals.byNumber(391)!!.line1)
        assertEquals(1330, (0L until 1330L).map { kurals.ofTheDay(LocalDate.of(2027, 1, 1).plusDays(it)).number }.toSet().size)
    }

    @Test fun `thatha says a Thirukkural, however it is spelt`() {
        for (q in listOf("Thirukkural", "tell me a tirukural", "say a kural", "thiruk kural please", "திருக்குறள் சொல்")) {
            val r = ask(q)
            assertEquals(q, Who.THATHA, r.who)
            assertTrue(r.say.first().tamil)
        }
        assertEquals("Thirukkural 391", ask("kural number 391").title)
        assertTrue(ask("kural 391", true).body.contains("கற்க"))
    }

    @Test fun `thatha tells a story, a part at a time`() {
        for (q in listOf("tell a story", "a moral story please", "கதை சொல்லு", "ஒரு கதை சொல்லுங்க")) {
            val r = ask(q)
            assertEquals(q, Who.THATHA, r.who)
            assertEquals(stories.moralOf(LocalDate.of(2026, 12, 22)).parts, r.parts.map { it.body })
            assertTrue(r.say.size > 20 && r.say.all { it.tamil })
        }
        for (q in listOf("Thagaval", "இன்று ஒரு தகவல்", "தகவல் சொல்லுங்க")) assertEquals(q, stories.thagavalOf(LocalDate.of(2026, 12, 22)).en, ask(q).title)
        repeat(20) { assertTrue(ask("another story").title != ask("a story").title) }
    }

    @Test fun `there is a new thagaval every day of a month`() {
        assertEquals(31, (0L until 31L).map { stories.thagavalOf(LocalDate.of(2027, 1, 1).plusDays(it)).ta }.toSet().size)
        assertEquals(8, (0L until 8L).map { stories.moralOf(LocalDate.of(2027, 1, 1).plusDays(it)).ta }.toSet().size)
        for (s in stories.thagaval + stories.morals) for (p in s.parts) for (t in Stories.sentences(p)) assertTrue(t, t.split(" ").size <= 16 && t.last() in ".!?")
    }

    @Test fun `akka tells the time`() {
        for (q in listOf("What's the time now?", "what time is it", "time", "நேரம் என்ன", "இப்போ மணி என்ன")) assertEquals(q, Who.AKKA, ask(q).who)
        assertEquals("It’s 10:05 AM now.", ask("what's the time now").body)
        assertEquals("இப்போது காலை 10 மணி 5 நிமிடம்.", ask("time", true).body)
    }

    @Test fun `the boy tells the day and the date`() {
        for (q in listOf("What is the day today?", "what's the date", "which day is it", "இன்று என்ன நாள்")) assertEquals(q, "Today is Tuesday, 22 December 2026. In Tamil it’s Margazhi 7.", ask(q).body)
        assertTrue(ask("what day is tomorrow").body.startsWith("Tomorrow is Wednesday, 23 December"))
        assertTrue(ask("date", true).body.contains("செவ்வாய்க்கிழமை"))
    }

    @Test fun `Nalla neram today and next`() {
        val r = ask("What is the Nalla Neram for today?")
        assertEquals("Today’s Nalla neram is 7:30–9 AM and 4:30–6 PM. The next one is 4:30–6 PM.", r.body)
        assertTrue(brain.answer("nalla neram next", now.withHour(20), false).body.endsWith("The next one is tomorrow, 9–10:30 AM."))
        assertTrue(ask("rahu kalam").body.startsWith("Today’s Rahu kalam is 3–4:30 PM."))
    }

    @Test fun `coming days`() {
        assertEquals("Thai Pusam is on Friday, 22 January 2027. That’s in 31 days.", ask("when is Thai Pusam").body)
        for (q in listOf("thaipusam", "thai poosam date", "தைப்பூசம் எப்போது")) assertEquals(q, "Thai Pusam", ask(q).title)
        assertTrue(ask("when is the next Amavasya").body.startsWith("Amavasai is on "))
        assertTrue(ask("pongal").body.contains("15 January 2027"))
        assertTrue(ask("Diwali").body.contains("28 October 2027"))
        assertTrue(ask("which festival is next").body.contains("24 December 2026"))
    }

    @Test fun `he says so when he doesn't understand`() {
        val r = ask("play some songs")
        assertFalse(r.understood)
        assertEquals(Who.BOY, r.who)
        assertNotEquals("", r.body)
    }
}
