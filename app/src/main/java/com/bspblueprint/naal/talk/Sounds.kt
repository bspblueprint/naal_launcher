package com.bspblueprint.naal.talk

/**
 * How a word sounds, the same for Tamil and English letters, so that வாட்ஸ்அப் finds WhatsApp and அம்மா finds Amma.
 * Letters that Tamil doesn't tell apart, like b and p, count as one.
 */
object Sounds {
    private val soft = mapOf(
        'க' to "k", 'ச' to "s", 'ஜ' to "s", 'ட' to "t", 'த' to "t", 'ப' to "p", 'ற' to "r", 'ங' to "n", 'ஞ' to "n", 'ண' to "n", 'ந' to "n", 'ன' to "n",
        'ம' to "m", 'ய' to "y", 'ர' to "r", 'ல' to "l", 'ள' to "l", 'ழ' to "l", 'வ' to "v", 'ஷ' to "s", 'ஸ' to "s", 'ஹ' to "",
    )
    private val vowels = mapOf(
        'அ' to "a", 'ஆ' to "a", 'இ' to "i", 'ஈ' to "i", 'உ' to "u", 'ஊ' to "u", 'எ' to "e", 'ஏ' to "e", 'ஐ' to "ai", 'ஒ' to "o", 'ஓ' to "o", 'ஔ' to "o",
        'ா' to "a", 'ி' to "i", 'ீ' to "i", 'ு' to "u", 'ூ' to "u", 'ெ' to "e", 'ே' to "e", 'ை' to "ai", 'ொ' to "o", 'ோ' to "o", 'ௌ' to "o",
    )
    private val latin = listOf(
        "chr" to "kr", "sch" to "sk", "tch" to "s", "ch" to "s", "sh" to "s", "th" to "t", "dh" to "t", "ph" to "p", "zh" to "l", "ck" to "k", "gh" to "k", "bh" to "p", "wh" to "v",
        "x" to "ks", "qu" to "kv", "q" to "k", "ce" to "se", "ci" to "si", "cy" to "si", "c" to "k", "w" to "v", "f" to "p", "b" to "p", "d" to "t", "g" to "k", "j" to "s", "z" to "s", "h" to "",
        "ee" to "i", "ea" to "i", "oo" to "u", "ou" to "u", "ow" to "o", "ay" to "e",
    )

    fun of(word: String): String {
        val s = java.text.Normalizer.normalize(word.lowercase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFC).replace("ற்ற", "ட்ட")
        val out = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c in '\u0B80'..'\u0BFF') {
                soft[c]?.let { out.append(it) } ?: vowels[c]?.let { out.append(it) }
                // a letter without a sign of its own carries an a
                if (c in soft && s.getOrNull(i + 1).let { it == null || (it != '்' && (it !in vowels || it in 'அ'..'ஔ')) }) out.append('a')
                i++
            } else if (c in 'a'..'z') {
                val two = latin.firstOrNull { s.startsWith(it.first, i) }
                out.append(two?.second ?: c)
                i += two?.first?.length ?: 1
            } else { if (c.isDigit()) out.append(c); i++ }
        }
        return Regex("(.)\\1+").replace(out, "$1")
    }

    private fun like(a: String, b: String) = if (a.isEmpty() || b.isEmpty()) 0f else 1f - Near.distance(a, b).toFloat() / maxOf(a.length, b.length)
    private fun bones(s: String) = s.filter { it !in "aeiou" }

    /** How much two names sound alike, from 0 to 1. */
    fun alike(a: String, b: String): Float {
        val x = of(a); val y = of(b)
        if (x == y && x.isNotEmpty()) return 1f
        val p = bones(x); val q = bones(y)
        return if (p.isEmpty() || q.isEmpty()) like(x, y) else .5f * like(x, y) + .5f * like(p, q)
    }

    /** As [alike], but a single word of a longer name does too: "maps" for Google Maps. */
    fun names(heard: String, name: String): Float {
        val words = name.split(' ', '-', '_').filter { it.length > 2 }
        return maxOf(alike(heard, name), if (words.size > 1) (words.maxOfOrNull { alike(heard, it) } ?: 0f) * .96f else 0f)
    }
}
