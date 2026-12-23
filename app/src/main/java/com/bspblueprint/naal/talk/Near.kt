package com.bspblueprint.naal.talk

/**
 * Finds which question a sentence of heard Tamil was. Listening mixes up letters that sound alike, such as குறள் and குரல்,
 * so the sentence is compared as a whole, with those letters taken as one, to the questions that can be answered.
 */
class Near(names: List<String>) {
    private val questions: List<Pair<String, String>> = (ASK + names.flatMap { n -> listOf("$n எப்போது", "$n எப்போ", "$n என்றைக்கு", "அடுத்த $n எப்போ") } + names).map { it to fold(it) }

    /** The question that is most like it and how like it is, from 0 to 1. */
    fun best(heard: String): Pair<String, Float> {
        val h = fold(heard)
        if (h.isEmpty()) return "" to 0f
        return questions.map { (q, f) -> q to 1f - distance(h, f).toFloat() / maxOf(h.length, f.length) }.maxBy { it.second }
    }

    companion object {
        /** Surely this question, and near enough to be this one when nothing else fits. */
        const val SURE = .8f
        const val LIKELY = .62f

        private val same = mapOf('ற' to 'ர', 'ண' to 'ன', 'ந' to 'ன', 'ள' to 'ல', 'ழ' to 'ல', 'ஆ' to 'ா', 'ோ' to 'ொ', 'ே' to 'ெ', 'ீ' to 'ி', 'ூ' to 'ு')
        private val twice = Regex("(.)்\\1")

        fun fold(s: String): String = twice.replace(s.filter { it in '\u0B80'..'\u0BFF' }.map { same[it] ?: it }.joinToString(""), "$1")

        fun distance(a: String, b: String): Int {
            var row = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                val next = IntArray(b.length + 1)
                next[0] = i
                for (j in 1..b.length) next[j] = minOf(row[j] + 1, next[j - 1] + 1, row[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                row = next
            }
            return row[b.length]
        }

        private val ASK = listOf(
            "நேரம் என்ன", "மணி என்ன", "இப்போ மணி என்ன", "மணி எத்தனை ஆச்சு", "என்ன நேரம் ஆச்சு", "இப்போது நேரம் என்ன", "மணி எத்தனை",
            "இன்று என்ன நாள்", "இன்னைக்கு என்ன நாள்", "இன்னைக்கு என்ன தேதி", "இன்று என்ன தேதி", "இன்றைய தேதி என்ன", "இன்னைக்கு என்ன கிழமை", "இன்று என்ன கிழமை", "இது என்ன மாதம்", "என்ன தமிழ் மாதம்",
            "நாளை என்ன தேதி", "நாளைக்கு என்ன தேதி", "நாளைக்கு என்ன நாள்", "நாளை என்ன கிழமை",
            "திருக்குறள்", "திருக்குறள் சொல்லு", "ஒரு குறள் சொல்லு", "ஒரு குறள் சொல்லுங்க", "ஒரு திருக்குறள் சொல்லுங்கள்", "இன்றைய திருக்குறள்", "இன்னொரு திருக்குறள்", "இன்னொரு குறள் சொல்லு", "வேறு குறள் சொல்லு", "அடுத்த திருக்குறள்",
            "நல்ல நேரம்", "நல்ல நேரம் எப்போது", "நல்ல நேரம் எப்போ", "நல்ல நேரம் என்ன", "இன்னைக்கு நல்ல நேரம் என்ன", "இன்றைய நல்ல நேரம்",
            "ராகு காலம்", "ராகு காலம் எப்போது", "ராகு காலம் எப்போ", "ராகு காலம் என்ன", "எமகண்டம்", "எமகண்டம் எப்போது", "எமகண்டம் எப்போ", "குளிகை நேரம்", "குளிகை எப்போது", "குளிகை நேரம் என்ன",
            "அமாவாசை", "அமாவாசை எப்போது", "அமாவாசை என்றைக்கு", "அடுத்த அமாவாசை எப்போ", "பௌர்ணமி", "பௌர்ணமி எப்போது", "பௌர்ணமி என்றைக்கு", "அடுத்த பௌர்ணமி எப்போ",
            "முகூர்த்த நாள் எப்போது", "அடுத்த முகூர்த்த நாள் எப்போது", "இன்று என்ன நட்சத்திரம்", "இன்றைய நட்சத்திரம் என்ன", "இன்றைய திதி என்ன", "இன்று என்ன திதி",
            "கதை சொல்லு", "ஒரு கதை சொல்லு", "கதை சொல்லுங்க", "தாத்தா கதை சொல்லுங்க", "நீதிக்கதை சொல்லு", "இன்னொரு கதை சொல்லு", "வேறு கதை சொல்லு",
            "டார்ச் ஆன் பண்ணு", "டார்ச் ஆஃப் பண்ணு", "சத்தம் கூட்டு", "சத்தம் குறை", "பேட்டரி எவ்வளவு", "சார்ஜ் எவ்வளவு", "தண்ணீர் குடித்தேன்", "தண்ணீர் குடிச்சேன்",
            "காலண்டர் காட்டு", "நாட்காட்டி காட்டு", "கருப்பு தீம்", "அமைப்புகள் திற", "செட்டிங்ஸ் திற", "எல்லா ஆப்பும் காட்டு",
            "டான்ஸ் ஆடு", "ஒரு டான்ஸ் ஆடு", "நடனம் ஆடு", "பாட்டு பாடு", "ஒரு பாட்டு பாடு", "ஜோக் சொல்லு", "ஒரு ஜோக் சொல்லு", "விடுகதை சொல்லு", "ஒரு விடுகதை சொல்லு", "ஒரு விடுகதை போடு", "தூங்கு", "தூங்கப் போ", "கை தட்டு", "நன்றி", "என்ன செய்வாய்",
            "இன்று ஒரு தகவல்", "இன்றைய தகவல்", "ஒரு தகவல் சொல்லு", "தகவல் சொல்லுங்க", "இன்னொரு தகவல் சொல்லு", "அடுத்த பண்டிகை எப்போது", "வணக்கம்",
        )
    }
}
