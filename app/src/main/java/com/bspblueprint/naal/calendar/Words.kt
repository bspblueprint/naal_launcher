package com.bspblueprint.naal.calendar

import java.time.LocalDate

/** A word to guess: the Tamil word, how it sounds, what it means, two wrong answers, and a sentence. */
data class Word(
    val ta: String, val sound: String, val meaning: String,
    val wrong1: String, val wrong2: String, val sentence: String, val sentenceMeaning: String,
)

object Words {
    val all = listOf(
        Word("வைகறை", "vaigarai", "before dawn", "late evening", "midnight", "வைகறைத் துயில் எழு.", "Wake up before dawn. (Avvaiyar)"),
        Word("முகில்", "mugil", "cloud", "star", "river", "வானில் முகில் சூழ்ந்தது.", "Clouds gathered in the sky."),
        Word("அகல்", "agal", "small clay lamp", "door", "rope", "அகல் விளக்கை ஏற்றினாள்.", "She lit the clay lamp."),
        Word("புரவி", "puravi", "horse", "tiger", "boat", "புரவி வேகமாக ஓடியது.", "The horse ran fast."),
        Word("களிறு", "kaliru", "male elephant", "crocodile", "bull", "களிறு கரும்பைத் தின்றது.", "The male elephant ate the sugarcane."),
        Word("ஆழி", "aazhi", "sea", "hill", "forest", "ஆழி அலைகள் உயர்ந்தன.", "The waves of the sea rose high."),
        Word("விசும்பு", "visumbu", "sky", "earth", "fire", "விசும்பில் விண்மீன்கள் மின்னின.", "Stars twinkled in the sky."),
        Word("கேண்மை", "kenmai", "friendship", "anger", "hunger", "நல்லோர் கேண்மை நன்மை தரும்.", "Friendship with good people does good."),
        Word("புனல்", "punal", "flowing water", "sand", "wind", "ஆற்றில் புதுப்புனல் வந்தது.", "Fresh water came down the river."),
        Word("பரிதி", "paridhi", "sun", "moon", "lamp", "பரிதி கிழக்கே எழுந்தது.", "The sun rose in the east."),
        Word("ஊருணி", "ooruni", "village pond", "festival", "guest", "ஊருணியில் நீர் நிறைந்தது.", "The village pond filled with water."),
        Word("அகவை", "agavai", "age", "name", "height", "அவளுக்கு அகவை பத்து.", "She is ten years old."),
        Word("நுதல்", "nudhal", "forehead", "shoulder", "foot", "நுதலில் திலகம் இட்டாள்.", "She put a tilak on her forehead."),
        Word("எழில்", "ezhil", "beauty", "noise", "speed", "மலையின் எழில் கண்டேன்.", "I saw the beauty of the hill."),
        Word("மடல்", "madal", "letter, message", "basket", "song", "நண்பனுக்கு மடல் எழுதினேன்.", "I wrote a letter to my friend."),
        Word("மென்பொருள்", "menporul", "software", "cotton", "medicine", "புதிய மென்பொருள் உருவாக்கினேன்.", "I made new software."),
        Word("வன்பொருள்", "vanporul", "hardware", "rock", "treasure", "இந்த வன்பொருள் பழுதானது.", "This hardware is faulty."),
        Word("வாய்மை", "vaaimai", "truth", "courage", "silence", "வாய்மையே வெல்லும்.", "Truth alone wins."),
        Word("கதிர்", "kadhir", "ray, ear of grain", "root", "stone", "நெற்கதிர்கள் முற்றின.", "The ears of rice ripened."),
        Word("குழவி", "kuzhavi", "baby", "old man", "teacher", "குழவி சிரித்தது.", "The baby smiled."),
        Word("பனுவல்", "panuval", "book, text", "weapon", "house", "நல்ல பனுவலைப் படி.", "Read a good book."),
        Word("உழவு", "uzhavu", "farming", "trade", "sailing", "உழவு நமக்கு உணவு தரும்.", "Farming gives us food."),
        Word("ஞாலம்", "gnaalam", "world", "clock", "village", "ஞாலம் மிகப் பெரியது.", "The world is very big."),
        Word("கணினி", "kanini", "computer", "camera", "radio", "கணினியில் வேலை செய்கிறேன்.", "I work on a computer."),
        Word("அணங்கு", "anangu", "goddess", "river", "festival", "கோயிலில் அணங்கின் சிலை கண்டேன்.", "I saw a statue of the goddess in the temple."),
        Word("அனல்", "anal", "fire, heat", "wind", "water", "வெயில் அனலாய்ச் சுட்டது.", "The sun burned like fire."),
        Word("ஏனம்", "enam", "vessel", "gift", "tree", "ஏனத்தில் நீர் ஊற்றினாள்.", "She poured water into the vessel."),
        Word("அவ்வழி", "avvazhi", "that way", "this way", "no way", "அவ்வழி செல்.", "Go that way."),
        Word("அம்பரம்", "ambaram", "sky", "chariot", "lamp", "அம்பரத்தில் நிலவு தோன்றியது.", "The moon appeared in the sky."),
        Word("ஏரி", "eri", "lake", "hill", "road", "ஏரியில் நீர் நிறைந்தது.", "The lake filled with water."),
        Word("அகம்", "agam", "inside, heart", "sky", "foot", "அகத்தின் அழகு முகத்தில் தெரியும்.", "A good heart shows in the face."),
        Word("அரிவை", "arivai", "woman", "flower", "bird", "அரிவை விளக்கு ஏற்றினாள்.", "The woman lit the lamp."),
        Word("பொங்கல்", "pongal", "boiling over", "ploughing", "singing", "பொங்கல் பானை பொங்கியது.", "The Pongal pot boiled over."),
        Word("கலம்", "kalam", "ship, vessel", "field", "time", "கடலில் கலம் சென்றது.", "A ship sailed on the sea."),
        Word("அலர்", "alar", "blossom", "leaf", "fruit", "சோலையில் அலர் மணந்தது.", "The blossom smelled sweet in the grove."),
    )

    /** The word chosen for the first day of each month's colours in the design. */
    private val fixed = mapOf(
        "2026-04-14" to 24,
        "2026-05-30" to 25,
        "2026-06-21" to 26,
        "2026-08-03" to 27,
        "2026-09-04" to 28,
        "2026-09-26" to 29,
        "2026-11-08" to 30,
        "2026-11-24" to 31,
        "2027-01-03" to 12,
        "2027-01-15" to 32,
        "2027-02-20" to 33,
        "2027-03-22" to 34,
    )

    fun indexFor(date: LocalDate): Int =
        fixed[date.toString()] ?: Math.floorMod(date.toEpochDay() - LocalDate.of(2026, 12, 22).toEpochDay(), all.size)

    /** The three answers in the order they are shown. */
    fun choices(index: Int, tamilDay: Int): List<String> {
        val w = all[index]
        val o = mutableListOf(w.meaning, w.wrong1, w.wrong2)
        val r = (index * 7 + tamilDay) % 3
        o[0] = o[r].also { o[r] = o[0] }
        return o
    }
}
