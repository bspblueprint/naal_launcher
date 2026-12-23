package com.bspblueprint.naal

import com.bspblueprint.naal.talk.Act
import com.bspblueprint.naal.talk.Brain
import com.bspblueprint.naal.talk.Count
import com.bspblueprint.naal.talk.Counted
import com.bspblueprint.naal.talk.Kurals
import com.bspblueprint.naal.talk.Phone
import com.bspblueprint.naal.talk.Reply
import com.bspblueprint.naal.talk.Room
import com.bspblueprint.naal.talk.Sounds
import com.bspblueprint.naal.talk.Stories
import com.bspblueprint.naal.talk.Who
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class OrdersTest {
    private val assets = File("src/main/assets")
    private val kurals = Kurals(File(assets, "kural.tsv").readLines().asSequence())
    private val stories = Stories(File(assets, "stories.txt").readText())
    private var allowed = true
    private val phone = object : Phone {
        override fun apps() = listOf(
            "wa" to listOf("WhatsApp", "வாட்ஸ்அப்"), "yt" to listOf("YouTube", "யூடியூப்"), "cam" to listOf("Camera", "படக்கருவி"), "map" to listOf("Google Maps", "வரைபடம்"), "chr" to listOf("Chrome", "க்ரோம்"),
            "fb" to listOf("Facebook", "பேஸ்புக்"), "set" to listOf("Settings", "அமைப்புகள்"), "pay" to listOf("Google Pay", "கூகுள் பே"), "wv" to listOf("WealthVault"), "ph" to listOf("Phone", "அழைப்பு"), "ins" to listOf("Instagram", "இன்ஸ்டாகிராம்"),
            "cal" to listOf("Google Calendar", "நாட்காட்டி"), "msg" to listOf("Messages", "செய்திகள்"),
        )
        override fun people() = if (allowed) listOf("Amma" to "+91 90000 00001", "Appa" to "90000 00002", "Ravi Kumar" to "90000 00003", "Ravi Shankar" to "90000 00004", "Priya" to "90000 00005", "Office" to "044 0000 0006") else null
        override fun battery() = 57 to false
    }
    private val brain = Brain({ stories }, phone) { kurals }
    private val now = LocalDate.of(2026, 12, 23).atTime(19, 0)
    private fun en(q: String): Reply = brain.answer(q, now, false)
    private fun ta(q: String): Reply = brain.answer(q, now, true)

    @Test fun `apps are opened`() {
        for ((q, key) in listOf("Open WhatsApp" to "wa", "open youtube" to "yt", "Open the camera" to "cam", "launch maps" to "map", "open chrome" to "chr", "open wealth vault" to "wv", "open google pay" to "pay", "open google calendar" to "cal")) assertEquals(q, Act.Open(key), en(q).act)
        for ((q, key) in listOf("வாட்ஸ்அப் திற" to "wa", "வாட்ஸ்ஆப்பை திறங்க" to "wa", "யூடியூப் ஓபன் பண்ணு" to "yt", "கேமரா திற" to "cam", "கேமராவை ஓபன் பண்ணுங்க" to "cam", "குரோம் ஓபன் பண்ணு" to "chr", "இன்ஸ்டாகிராம் திற" to "ins", "பேஸ்புக் திற" to "fb")) assertEquals(q, Act.Open(key), ta(q).act)
        assertNull(en("open sesame street").act)
    }

    @Test fun `nobody is called before their name was tapped`() {
        for (q in listOf("Call Amma", "call mom", "please call my mother")) { val r = en(q); assertNull(q, r.act); assertEquals(q, Act.Call("+91 90000 00001"), r.choices[0].second); assertTrue("Amma" in r.body) }
        for (q in listOf("அம்மாவைக் கூப்பிடு", "அம்மாவுக்கு போன் பண்ணு", "அம்மாவுக்கு கால் பண்ணுங்க")) assertEquals(q, Act.Call("+91 90000 00001"), ta(q).choices.firstOrNull()?.second)
        assertEquals(Act.Call("90000 00005"), ta("ப்ரியாவுக்கு போன் போடு").choices[0].second)
        assertEquals(listOf("Ravi Kumar", "Ravi Shankar", "No"), en("call ravi").choices.map { it.first })
        assertTrue(en("call Zubeida").choices.isEmpty())
        allowed = false
        assertEquals(Act.LetCall("Call Amma"), en("Call Amma").act)
        allowed = true
    }

    @Test fun `the phone's own things`() {
        assertEquals(Act.Torch(true), en("Torch on").act); assertEquals(Act.Torch(false), en("turn off the torch").act); assertEquals(Act.Torch(true), en("flashlight on").act)
        assertEquals(Act.Torch(true), ta("டார்ச் ஆன் பண்ணு").act); assertEquals(Act.Torch(false), ta("டார்ச்சை அணை").act); assertEquals(Act.Torch(true), ta("டார்ச் போடு").act)
        assertEquals(Act.Volume(3), en("Volume up").act); assertEquals(Act.Volume(-3), en("reduce the volume").act); assertEquals(Act.Volume(0), en("mute").act)
        assertEquals(Act.Volume(3), ta("சத்தம் கூட்டு").act); assertEquals(Act.Volume(-3), ta("சத்தத்தை குறை").act)
        assertTrue("57" in en("battery left").body); assertTrue("57" in ta("பேட்டரி எவ்வளவு இருக்கு").body)
    }

    @Test fun `alarms and timers`() {
        for ((q, h, m) in listOf(Triple("Wake me at 6", 6, 0), Triple("wake me up at 6:30", 6, 30), Triple("set an alarm for 8", 20, 0), Triple("set alarm for 5 am", 5, 0), Triple("alarm at 9:15 p.m.", 21, 15), Triple("wake me at six thirty", 6, 30), Triple("wake me at half past five", 5, 30), Triple("alarm for 7 in the morning", 7, 0))) assertEquals(q, Act.Alarm(h, m), en(q).act)
        for ((q, h, m) in listOf(Triple("ஆறு மணிக்கு எழுப்பு", 6, 0), Triple("காலை ஆறரை மணிக்கு எழுப்பு", 6, 30), Triple("மாலை அஞ்சு மணிக்கு அலாரம் வை", 17, 0), Triple("காலை 5 மணி 45 நிமிடம் அலாரம்", 5, 45))) assertEquals(q, Act.Alarm(h, m), ta(q).act)
        assertNull(en("set an alarm").act)
        for ((q, s) in listOf("Timer for 10 minutes" to 600, "set a timer for half an hour" to 1800, "timer 30 seconds" to 30, "timer for 1 hour 20 minutes" to 4800, "timer for twenty five minutes" to 1500)) assertEquals(q, Act.Timer(s), en(q).act)
        for ((q, s) in listOf("பத்து நிமிடம் டைமர்" to 600, "அரை மணி நேரம் டைமர் வை" to 1800, "இருபத்தஞ்சு நிமிஷம் டைமர்" to 1500, "ஒரு மணி நேரம் டைமர்" to 3600)) assertEquals(q, Act.Timer(s), ta(q).act)
        assertEquals(Act.Water, en("I drank water").act); assertEquals(Act.Water, en("I just had water").act); assertEquals(Act.Water, ta("தண்ணீர் குடிச்சேன்").act); assertEquals(Act.Water, ta("தண்ணி குடிச்சுட்டேன்").act)
    }

    @Test fun `sums`() {
        for ((q, a) in listOf("what is 12 plus 30" to "42", "25 times 12" to "300", "100 divided by 8" to "12.5", "20 percent of 450" to "90", "2 + 3 × 4" to "14", "seven hundred minus fifty" to "650", "add 5 and 6" to "11", "one thousand two hundred plus 34" to "1,234", "5-7" to "-2", "6 into 7" to "42"))
            assertEquals(q, a, en(q).title.substringAfter("= "))
        for ((q, a) in listOf("பத்து கூட்டல் இருபது" to "30", "இருபத்தஞ்சு பெருக்கல் பன்னிரண்டு" to "300", "நூற்று ஐம்பது கழித்தல் முப்பது" to "120", "நூறு வகுத்தல் நாலு" to "25", "ஆயிரத்து இருநூறு பிளஸ் ஐம்பது" to "1,250")) assertEquals(q, a, ta(q).title.substringAfter("= "))
        assertEquals("12 ஆயிரத்து, 345.", Counted.said(12345.0)); assertEquals("மைனஸ், 2.", Counted.said(-2.0)); assertEquals("12. புள்ளி, 5.", Counted.said(12.5)); assertEquals("0.", Counted.said(0.0)); assertEquals("3 லட்சம்.", Counted.said(300000.0))
    }

    @Test fun `days left`() {
        assertTrue("22 days" in en("how many days to January 14").body); assertTrue("2 days" in en("how many days until Christmas").body); assertTrue("9 days" in en("days left to new year").body)
        assertTrue("22 நாட்கள்" in ta("ஜனவரி 14 க்கு இன்னும் எத்தனை நாள்").body); assertTrue("Pongal" in en("how many days to pongal").title)
    }

    @Test fun `Naal itself, and fun`() {
        assertEquals(Act.Go(Room.CALENDAR), en("Show the calendar").act); assertEquals(Act.Go(Room.SETTINGS), en("Open settings").act); assertEquals(Act.Open("set"), en("open phone settings").act)
        assertEquals(Act.Black(true), en("Black theme").act); assertEquals(Act.Black(false), en("black theme off").act); assertEquals(Act.Black(true), ta("கருப்பு தீம் போடு").act)
        assertEquals(Act.Go(Room.CALENDAR), ta("காலண்டர் காட்டு").act); assertEquals(Act.Go(Room.SETTINGS), ta("செட்டிங்ஸ் திற").act)
        assertEquals("dance", en("Dance").after); assertEquals("dance", ta("டான்ஸ் ஆடு").after); assertEquals("sing", en("sing a song").clip); assertEquals("sing", ta("ஒரு பாட்டு பாடு").clip)
        assertEquals("laugh", en("Tell a joke").after); assertEquals("laugh", ta("ஜோக் சொல்லு").after); assertEquals(2, en("Ask a riddle").parts.size); assertEquals(2, ta("விடுகதை சொல்லு").parts.size)
        assertEquals(Act.Sleep, en("Go to sleep").act); assertEquals(Act.Sleep, ta("தூங்கு").act)
    }

    @Test fun `the older questions are still answered as before`() {
        for (q in listOf("What’s the time?", "what time is it")) assertEquals(q, Who.AKKA, en(q).who)
        for (q in listOf("Thirukkural", "tell me a kural", "kural 12", "Thagaval", "Tell a story", "another story")) assertEquals(q, Who.THATHA, en(q).who)
        for (q in listOf("Nalla neram", "What’s the date?", "rahu kalam", "when is the next amavasai", "Thai Pusam", "what day is it today", "next muhurtham", "hello")) { val r = en(q); assertTrue(q, r.understood && r.act == null && r.choices.isEmpty()) }
        for (q in listOf("நேரம் என்ன", "மணி என்ன", "மணி எத்தனை ஆச்சு")) assertEquals(q, Who.AKKA, ta(q).who)
        for (q in listOf("திருக்குறள்", "ஒரு குறள் சொல்லு", "குறள் பத்து", "கதை சொல்லு", "இன்று ஒரு தகவல்", "திருக்குறள் 12", "ஒரு குரல் சொல்லு")) assertEquals(q, Who.THATHA, ta(q).who)
        for (q in listOf("நல்ல நேரம்", "இன்று என்ன நாள்", "ராகு காலம் எப்போ", "அடுத்த அமாவாசை எப்போ", "தைப்பூசம் எப்போது", "அடுத்த முகூர்த்த நாள் எப்போது", "இன்றைய திதி என்ன", "வணக்கம்", "அடுத்த பண்டிகை எப்போது")) { val r = ta(q); assertTrue(q, r.understood && r.act == null && r.choices.isEmpty() && r.who == Who.BOY) }
    }

    @Test fun `numbers are heard however they are said`() {
        fun one(s: String) = Count.all(s.split(' ')).single().value
        for ((s, v) in listOf("இருபத்து ஐந்து" to 25, "இருபத்தைந்து" to 25, "முப்பத்தி ரெண்டு" to 32, "நூற்று பதினொன்று" to 111, "ஆயிரத்து ஐந்நூறு" to 1500, "இரண்டு லட்சம்" to 200000, "two hundred and five" to 205, "ninety nine" to 99, "தொண்ணூத்தி ஒம்பது" to 99, "எட்டு" to 8)) assertEquals(s, v.toDouble(), one(s), 0.0)
        assertEquals(1f, Sounds.alike("அம்மா", "Amma"))
    }
}
