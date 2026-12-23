package com.bspblueprint.naal.talk

/** Finds the numbers in a heard sentence, said in Tamil or English or written in digits. */
object Count {
    /** A number, and which words of the sentence it took. */
    class Found(val value: Double, val from: Int, val to: Int)

    private val ones = listOf(
        "zero|பூஜ்ஜியம்|பூஜ்யம்", "one|ஒன்று|ஒண்ணு|ஒரு|ஒன்னு", "two|இரண்டு|ரெண்டு|இரண்டு", "three|மூன்று|மூணு", "four|நான்கு|நாலு", "five|ஐந்து|அஞ்சு", "six|ஆறு", "seven|ஏழு", "eight|எட்டு", "nine|ஒன்பது|ஒம்பது",
        "ten|பத்து", "eleven|பதினொன்று|பதினொண்ணு|பதினோரு", "twelve|பன்னிரண்டு|பன்னெண்டு|பன்னிரெண்டு|பன்னண்டு", "thirteen|பதிமூன்று|பதிமூணு", "fourteen|பதினான்கு|பதினாலு", "fifteen|பதினைந்து|பதினஞ்சு",
        "sixteen|பதினாறு", "seventeen|பதினேழு", "eighteen|பதினெட்டு", "nineteen|பத்தொன்பது|பத்தொம்பது",
    )
    private val tens = listOf(
        "twenty|இருபது|இருபத்து|இருபத்தி", "thirty|முப்பது|முப்பத்து|முப்பத்தி", "forty|நாற்பது|நாற்பத்து|நாற்பத்தி|நாப்பது|நாப்பத்தி", "fifty|ஐம்பது|ஐம்பத்து|ஐம்பத்தி|அம்பது|அம்பத்தி",
        "sixty|அறுபது|அறுபத்து|அறுபத்தி", "seventy|எழுபது|எழுபத்து|எழுபத்தி", "eighty|எண்பது|எண்பத்து|எண்பத்தி", "ninety|தொண்ணூறு|தொண்ணூற்று|தொண்ணூத்தி",
    )
    private val hundreds = listOf(
        "நூறு|நூற்று|நூத்தி", "இருநூறு|இருநூற்று|இருநூத்தி", "முந்நூறு|முந்நூற்று|முன்னூறு|முன்னூத்தி", "நானூறு|நானூற்று|நானூத்தி", "ஐந்நூறு|ஐந்நூற்று|ஐநூறு|ஐநூத்தி", "அறுநூறு|அறுநூற்று|அறுநூத்தி",
        "எழுநூறு|எழுநூற்று|எழுநூத்தி", "எண்ணூறு|எண்ணூற்று|எண்ணூத்தி", "தொள்ளாயிரம்|தொள்ளாயிரத்து|தொள்ளாயிரத்தி",
    )
    private val halves = listOf("ஒன்றரை|ஒண்ணரை", "இரண்டரை|ரெண்டரை", "மூன்றரை|மூணரை", "நான்கரை|நாலரை", "ஐந்தரை|அஞ்சரை", "ஆறரை", "ஏழரை", "எட்டரை", "ஒன்பதரை|ஒம்பதரை", "பத்தரை", "பதினொன்றரை|பதினொண்ணரை", "பன்னிரண்டரை|பன்னெண்டரை")
    private val signs = mapOf('அ' to "", 'ஆ' to "ா", 'இ' to "ி", 'ஐ' to "ை", 'ஏ' to "ே", 'எ' to "ெ", 'ஒ' to "ொ", 'ந' to "", 'ம' to "", 'ர' to "")

    /** Up to 99, however it is said: இருபத்து ஐந்து, இருபத்தைந்து or இருபத்தஞ்சு. */
    private val small: Map<String, Double> = HashMap<String, Double>().apply {
        fun put(word: String, v: Double) { this[key(word)] = v }
        ones.forEachIndexed { i, w -> w.split('|').forEach { put(it, i.toDouble()) } }
        tens.forEachIndexed { i, w ->
            val all = w.split('|')
            all.forEach { put(it, (i + 2) * 10.0) }
            for (n in 1..9) for (o in ones[n].split('|')) if (o[0] in signs || o[0] == 'ந') for (t in all) if (t.last() == 'ு' || t.last() == 'ி') {
                put(t + o, (i + 2) * 10.0 + n)
                signs[o[0]]?.takeIf { o[0] !in "நமர" }?.let { put(t.dropLast(1) + it + o.drop(1), (i + 2) * 10.0 + n) }
            }
        }
        halves.forEachIndexed { i, w -> w.split('|').forEach { put(it, i + 1.5) } }
        put("அரை", .5); put("half", .5)
    }
    private val hundred = hundreds.flatMapIndexed { i, w -> w.split('|').map { key(it) to (i + 1) * 100.0 } }.toMap()
    private val large = mapOf("hundred" to 100.0, "thousand" to 1e3, "ஆயிரம்" to 1e3, "ஆயிரத்து" to 1e3, "ஆயிரத்தி" to 1e3, "lakh" to 1e5, "lakhs" to 1e5, "லட்சம்" to 1e5, "லட்சத்து" to 1e5, "crore" to 1e7, "கோடி" to 1e7, "million" to 1e6).mapKeys { key(it.key) }

    private fun key(w: String) = if (w.any { it in '\u0B80'..'\u0BFF' }) Near.fold(w) else w.lowercase()

    /** What is left of a word without the endings that say "to" or "at": பத்து from பத்துக்கு. */
    private fun bare(w: String) = w.removeSuffix("க்கு").removeSuffix("க்").let { if (it.isEmpty()) w else it }

    private fun one(w: String): Double? = w.replace(",", "").toDoubleOrNull() ?: small[key(w)] ?: small[key(bare(w))] ?: Regex("^(\\d+)\\p{L}").find(w)?.groupValues?.get(1)?.toDoubleOrNull()

    fun all(words: List<String>): List<Found> {
        val out = ArrayList<Found>()
        var i = 0
        while (i < words.size) {
            val from = i
            var total = 0.0
            var part: Double? = null
            while (i < words.size) {
                val w = words[i]
                val k = key(w)
                val joined = words.getOrNull(i + 1)?.let { small[key(w + it)] }?.takeIf { it > 19 && one(w) != null }
                val n = one(w)
                val big = large[k] ?: large[key(bare(w))]
                val tamilHundred = hundred[k] ?: hundred[key(bare(w))]
                when {
                    big != null -> { val times = part ?: 1.0; if (big == 100.0) part = times * big else { total += times * big; part = null } }
                    tamilHundred != null && (part == null) -> part = tamilHundred
                    joined != null && (part == null || part!! % 100 == 0.0 && part!! > 0) -> { part = (part ?: 0.0) + joined; i++ }
                    n != null && part == null -> part = n
                    n != null && part!! >= 100 && part!! % 100 == 0.0 && n < 100 && !w[0].isDigit() -> part = part!! + n
                    n != null && part!! in 20.0..90.0 && part!! % 10 == 0.0 && n in 1.0..9.0 && !w[0].isDigit() -> part = part!! + n
                    w == "and" && part != null && part!! >= 100 && words.getOrNull(i + 1)?.let { one(it) } != null -> Unit
                    else -> break
                }
                i++
            }
            if (i > from) out += Found(total + (part ?: 0.0), from, i) else i++
        }
        return out
    }
}
