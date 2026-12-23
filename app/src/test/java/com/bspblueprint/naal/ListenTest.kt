package com.bspblueprint.naal

import com.bspblueprint.naal.talk.Brain
import com.bspblueprint.naal.talk.Mel
import com.bspblueprint.naal.talk.Near
import com.bspblueprint.naal.talk.Sentence
import com.bspblueprint.naal.talk.TamilModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import kotlin.math.PI
import kotlin.math.sin

class ListenTest {
    @Test fun `the sound is turned into the numbers the model was taught with`() {
        val sound = FloatArray(16000) { i -> val t = i / 16000.0; (.3 * sin(2 * PI * 440 * t) + .1 * sin(2 * PI * 2500 * t * (1 + t))).toFloat() }
        val m = Mel.of(sound)
        assertEquals(80 * 100, m.size)
        // worked out with the model's own recipe in NumPy
        val right = mapOf(0 to listOf(7.49f, -.556f, 4.853f), 20 to listOf(8.252f, -.137f, 3.864f), 45 to listOf(8.342f, -.174f, 2.6f), 79 to listOf(2.835f, -.285f, 5.729f))
        for ((band, numbers) in right) for ((i, t) in listOf(0, 40, 99).withIndex()) assertEquals("band $band at $t", numbers[i], m[band * 100 + t], .03f)
    }

    @Test fun `pieces of words are put together`() {
        val tokens = listOf("▁நே", "ரம்", "x") + List(254) { "-" }
        val steps = listOf(256, 0, 0, 256, 1, 1, 256)
        val chances = FloatArray(steps.size * 257) { if (steps[it / 257] == it % 257) 0f else -9f }
        assertEquals("நேரம்", TamilModel.read(chances, 257, tokens))
    }

    @Test fun `a sentence starts with the first word and ends in the quiet after it`() {
        val s = Sentence()
        fun add(ms: Int, level: Int) { var t = 0; while (t < ms) { s.add(ShortArray(480) { (if (it % 40 < 20) level else -level).toShort() }); t += 30 } }
        add(900, 40)
        assertEquals(Sentence.State.WAITING, s.state)
        add(600, 5000); add(300, 40); add(600, 5000)
        assertEquals(Sentence.State.SPEAKING, s.state)
        add(1200, 40)
        assertEquals(Sentence.State.DONE, s.state)
        assertTrue("${s.sound().size / 16} ms", s.sound().size / 16 in 1700..2300)
        val silent = Sentence()
        repeat(250) { silent.add(ShortArray(480) { 30 }) }
        assertEquals(Sentence.State.NOTHING, silent.state)
    }

    @Test fun `questions are found although letters were misheard`() {
        val near = Near(listOf("தைப்பூசம்", "தைப்பொங்கல்", "தீபாவளி"))
        // as the model really heard them
        for ((heard, meant) in listOf("ஒரு குரல் சொல்லுங்க" to "குறள்", "ராக காலம் எப்போ" to "ராகு", "குளிக்கை நேரம் என்ன" to "குளிகை", "கைப்பூசம் எப்போது" to "தைப்பூசம்", "இப்போ மோநே என்ன" to "மணி", "தீபாவளி என்ன்றைக்கு" to "தீபாவளி"))
            assertTrue("$heard -> ${near.best(heard)}", near.best(heard).let { meant in it.first && it.second >= Near.LIKELY })
        for (other in listOf("சாப்பிட்டு முடிச்சிட்டேன்", "கேமராவை திற", "அம்மாவுக்கு போன் பண்ணு")) assertTrue("$other -> ${near.best(other)}", near.best(other).second < Near.LIKELY)
    }

    @Test fun `the answer fits what was meant`() {
        val brain = Brain { error("no kurals here") }
        val now = LocalDateTime.of(2026, 12, 23, 8, 5)
        assertEquals("குளிகை", brain.answer("குளிக்கை நேரம் என்ன", now, true).title)
        assertEquals("ராகு காலம்", brain.answer("லாக காலம் எப்போ", now, true).title)
        assertEquals("மாட்டுப் பொங்கல்", brain.answer("மாட்டு பொங்கல் எப்போது", now, true).title)
        assertFalse(brain.answer("நீ ரொம்ப அழகா இருக்க", now, true).understood)
    }
}
