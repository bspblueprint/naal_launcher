package com.bspblueprint.naal

import com.bspblueprint.naal.stage.Mouth
import com.bspblueprint.naal.talk.Cast
import com.bspblueprint.naal.talk.Sex
import com.bspblueprint.naal.talk.Sound
import com.bspblueprint.naal.talk.Speaker
import com.bspblueprint.naal.talk.Tone
import com.bspblueprint.naal.talk.Who
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TalkTest {
    private fun tone(ms: Int, level: Int) = ByteArray(16 * ms * 2) { i ->
        val v = if ((i / 2) % 20 < 10) level else -level
        (if (i % 2 == 0) v else v shr 8).toByte()
    }

    private fun spoken(vararg parts: Pair<Int, Int>) = Sound().apply {
        format(16000, 1, true)
        // in odd-sized pieces, as an engine may hand them over
        parts.map { (ms, level) -> tone(ms, level) }.reduce { a, b -> a + b }.toList().chunked(777).forEach { add(it.toByteArray()) }
    }

    @Test fun `nothing is heard before the line is played`() {
        val s = spoken(1000 to 8000)
        assertFalse(s.heard(5000))
        s.started(5000)
        assertFalse(s.heard(5050))
        assertTrue(s.heard(5400))
    }

    @Test fun `silence at the start, in a pause and at the end is not talking`() {
        val s = spoken(400 to 0, 800 to 8000, 400 to 20, 800 to 8000, 400 to 0)
        s.started(0)
        assertEquals(listOf(false, true, false, true, false), listOf(300L, 900L, 1500L, 2200L, 2750L).map(s::heard))
    }

    @Test fun `a short gap between two words is still talking`() {
        val s = spoken(400 to 8000, 120 to 0, 400 to 8000)
        s.started(0)
        assertTrue((160L..900L step 20).all(s::heard))
    }

    @Test fun `a slow engine is waited for`() {
        val s = Sound().apply { format(16000, 1, true); started(0) }
        assertFalse(s.heard(3000))
        s.add(tone(400, 8000))
        assertTrue(s.heard(3040))
        assertFalse(s.heard(3500))
    }

    @Test fun `an engine that keeps its sound to itself is taken to talk all the time`() {
        val s = Sound().apply { format(16000, 1, false); started(0) }
        assertTrue(s.heard(500))
    }

    @Test fun `the mouth waits for the voice, and closes in a pause`() {
        val m = Mouth(24)
        repeat(50) { assertNull(m.move(1, false)) }
        assertEquals(0, m.move(1, true))
        repeat(15) { m.move(1, true) }
        assertEquals(15, m.picture)
        repeat(4) { m.move(1, false) }
        assertEquals(11, m.picture)
        assertEquals(12, m.move(1, true))
        repeat(9) { m.move(1, true) }
        repeat(4) { m.move(1, false) }
        assertEquals(0, m.picture)
    }

    private fun tone(hz: Float, rate: Int) = FloatArray(rate) { i -> (1..5).sumOf { n -> 4000.0 / n * kotlin.math.sin(2 * Math.PI * hz * n * i / rate) }.toFloat() }

    @Test fun `a man's and a woman's voice are told apart by how high they are`() {
        for (hz in listOf(95f, 120f, 150f, 180f, 210f, 250f)) {
            val found = Tone.of(tone(hz, 8000), 8000f)!!
            assertEquals(hz, found, hz * .04f)
            assertEquals(if (hz > 160) Sex.WOMAN else Sex.MAN, Cast.sexByTone(found))
        }
        assertNull(Tone.of(FloatArray(8000), 8000f))
        assertNull(Tone.ofWav(ByteArray(10)))
    }

    @Test fun `everyone gets a voice that suits them`() {
        val woman = Speaker("ta-in-x-tac-local", Cast.sexByName("ta-in-x-tac-local"))
        val man = Speaker("ta-in-x-tad-local", Cast.sexByName("ta-in-x-tad-local"))
        assertEquals(Sex.WOMAN, woman.sex)
        assertEquals(Sex.MAN, man.sex)
        assertNull(Cast.sexByName("ta-IN-language"))
        assertEquals(listOf(Sex.WOMAN, Sex.MAN), listOf("en-in-x-cxx#female_1-local", "en-in-x-cxx#male_1-local").map(Cast::sexByName))
        for (all in listOf(listOf(man, woman), listOf(woman, man))) {
            assertEquals(woman, Cast.pick(Who.AKKA, all))
            assertEquals(man, Cast.pick(Who.THATHA, all))
            assertEquals(man, Cast.pick(Who.BOY, all))
        }
        val third = Speaker("third", Sex.MAN)
        assertEquals(third, Cast.pick(Who.BOY, listOf(man, woman, third)))
        // with one voice for everyone, only the pitch is left to tell them apart
        assertEquals(man, Cast.pick(Who.AKKA, listOf(man)))
        assertTrue(Cast.pitch(Who.AKKA, Sex.MAN) > 1.3f && Cast.pitch(Who.AKKA, Sex.WOMAN) < 1.1f)
        assertNull(Cast.pick(Who.AKKA, emptyList()))
    }
}
