package com.bspblueprint.naal.talk

import com.bspblueprint.naal.calendar.TamilCalendar
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * What he can be asked to do: open an app, call someone, the torch, the volume, an alarm, a timer, sums, and some fun.
 * Everything is worked out on the phone. [on] answers when a day is, the way the calendar questions are answered.
 */
class Orders(private val phone: Phone?, private val on: (LocalDate, LocalDate, Boolean, String, String) -> Reply) {

    fun answer(heard: String, now: LocalDateTime, tamil: Boolean): Reply? {
        // a point stays only inside a number
        val raw = heard.lowercase(Locale.ROOT).replace('’', '\'').replace(Regex("(\\d),(\\d)"), "$1$2").replace(Regex("(\\d)[:.](\\d\\d)\\s*([ap])"), "$1 $2 $3").replace(Regex("(\\d):(\\d\\d)"), "$1 $2")
        val signs = raw.replace("+", " + ").replace("×", " × ").replace("*", " × ").replace("÷", " ÷ ").replace("/", " ÷ ").replace(Regex("(?<=\\d)\\s*[-–−]\\s*(?=\\d)"), " − ").replace("=", " ").replace("%", " percent ")
        val q = signs.replace(Regex("(?<!\\d)\\.|\\.(?!\\d)|[^\\p{L}\\p{M}\\p{N} .+×÷−']"), " ").replace(Regex("\\s+"), " ").trim()
        if (q.isEmpty()) return null
        val words = q.split(' ')
        val folded = words.map { if (it.any { c -> c in '\u0B80'..'\u0BFF' }) Near.fold(it) else it }

        /** One of these words was said; Tamil ones also with an ending. */
        fun said(vararg bits: String) = bits.any { b -> if (b.any { it in '\u0B80'..'\u0BFF' }) Near.fold(b).let { f -> folded.any { it.startsWith(f) } } else if (' ' in b) " $b " in " $q " else b in words }
        val numbers = Count.all(words)

        riddle(said("riddle", "riddles", "puzzle", "விடுகதை", "புதிர்"), now, tamil)?.let { return it }
        water(q, said("குடிச்சேன்", "குடித்தேன்", "குடிச்சுட்டேன்", "குடித்துவிட்டேன்", "குடிச்சிட்டேன்"), tamil)?.let { return it }
        // "ஆறு மணிக்கு" can only mean an alarm, however the word after it was heard
        if (said("alarm", "அலாரம்", "எழுப்பு", "எழுப்ப") || numbers.isNotEmpty() && said("மணிக்கு") && !said("என்ன", "எத்தனை") || Regex("\\bwake me\\b").containsMatchIn(q)) return alarm(q, numbers, words, now, tamil, ::said)
        // "பத்து நிமிடம்" is enough, since the word timer is often misheard
        val length = numbers.any { n -> words.getOrNull(n.to)?.let { w -> listOf("நிமிடம்", "நிமிஷம்", "விநாடி", "நொடி").any { Sounds.alike(w, it) > .7f } || Near.fold(w) == Near.fold("மணி") && words.getOrNull(n.to + 1)?.let { Sounds.alike(it, "நேரம்") > .8f } == true } == true }
        if (length && !said("என்ன", "எத்தனை", "மணிக்கு") || said("timer", "டைமர்") || Regex("\\b(remind|tell) me (in|after)\\b").containsMatchIn(q)) return timer(numbers, words, folded, tamil)
        sum(words, folded, numbers, tamil)?.let { return it }
        daysTo(words, folded, numbers, q, now, tamil, ::said)?.let { return it }

        val off = said("off", "ஆஃப்", "ஆப்", "அணை", "அணைச்சு", "நிறுத்து", "வேண்டாம்", "stop")
        if (said("torch", "flashlight", "டார்ச") || "flash light" in q || said("லைட") && (off || said("on", "ஆன்", "போடு"))) {
            return did(Act.Torch(!off), tamil, if (off) "Torch off" else "Torch on", if (off) "டார்ச் ஆஃப்" else "டார்ச் ஆன்", if (off) "The torch is off." else "The torch is on.", if (off) "டார்ச் அணைத்துவிட்டேன்." else "டார்ச் போட்டுவிட்டேன்.")
        }
        volume(q, ::said, tamil)?.let { return it }
        if (said("battery", "charge", "பேட்டரி", "பாட்டரி", "பாட்ரி", "சார்ஜ")) battery(tamil)?.let { return it }

        // Naal itself
        if (said("theme", "தீம்") || said("black", "dark", "கருப்பு", "கறுப்பு") && said("mode", "நிறம்", "மாத்து", "மாற்று", "color", "colour")) {
            val black = !(off || said("colour", "color", "light", "normal", "white", "month", "கலர்", "வண்ண", "வெள்ளை", "பழைய"))
            return did(Act.Black(black), tamil, if (black) "Black theme" else "Month’s colours", if (black) "கருப்பு தீம்" else "மாத வண்ணம்", if (black) "Naal is black now." else "The colours of the month are back.", if (black) "கருப்பு தீம் போட்டுவிட்டேன்." else "மாத வண்ணம் வந்துவிட்டது.")
        }
        val showing = said("show", "open", "see", "காட்டு", "காமி", "திற", "ஓபன்", "போ")
        if (showing && said("calendar", "calender", "காலண்டர்", "நாட்காட்டி", "கேலண்டர்", "காலெண்டர்") && !said("google", "கூகுள்")) return go(Room.CALENDAR, tamil, "Tamil month calendar", "தமிழ் மாத நாட்காட்டி")
        if (said("settings", "setting", "அமைப்புகள்", "அமைப்பு", "செட்டிங்ஸ்", "செட்டிங்") && !said("phone", "android", "போன்")) return go(Room.SETTINGS, tamil, "Naal’s settings", "நாள் அமைப்புகள்")
        if (showing && (said("all apps", "all the apps") || said("எல்லா") && said("ஆப்", "ஆப்பும்", "செயலி"))) return go(Room.APPS, tamil, "All apps", "எல்லா செயலிகள்")
        if (showing && (said("my apps", "my widgets", "apps page"))) return go(Room.PAGES, tamil, "Your apps", "உங்கள் செயலிகள்")

        open(q, words, folded, tamil)?.let { return it }
        call(heard, q, words, folded, tamil)?.let { return it }
        return play(q, ::said, now, tamil)
    }

    /** What it may have been, when nothing else fits: words that only sound like "open". */
    fun guess(heard: String, now: LocalDateTime, tamil: Boolean): Reply? {
        val words = heard.replace(Regex("[^\\p{L}\\p{M}\\p{N} ]"), " ").trim().split(Regex("\\s+"))
        if (words.size < 2) return null
        // the last word, or the last two when the name before them was cut in pieces
        if (Sounds.alike(words.last(), "திற") >= .7f) {
            val name = words.dropLast(1)
            for (n in listOf(name, name.dropLast(1))) if (n.isNotEmpty()) {
                val app = phone?.apps().orEmpty().map { it to best(n, it.second) }.maxByOrNull { it.second }
                if (app != null && app.second >= .7f) return answer("${app.first.second.first()} திற", now, tamil)
            }
        }
        return null
    }

    private fun line(text: String, tamil: Boolean) = listOf(Line(text, tamil))
    private fun boy(tamil: Boolean, en: String, ta: String, body: String, bodyTa: String, said: String = bodyTa) = Reply(Who.BOY, if (tamil) ta else en, if (tamil) bodyTa else body, line(if (tamil) said else body, tamil))
    private fun did(act: Act, tamil: Boolean, en: String, ta: String, body: String, bodyTa: String) = boy(tamil, en, ta, body, bodyTa).copy(act = act, before = "okay")
    private fun go(to: Room, tamil: Boolean, en: String, ta: String) = boy(tamil, en, ta, "Here it is.", "இதோ, பாருங்கள்.").copy(act = Act.Go(to), before = "point")

    // ---- the phone ----

    private fun strip(word: String): List<String> = word.replace(Regex("(?<=ை|ு)[கசதப]்$"), "").let { w -> listOf(w) + listOf("வுக்கு", "க்கு", "வை", "யை", "ஐ").mapNotNull { e -> w.removeSuffix(e).takeIf { it != w && it.length > 1 } } +
        // the -ai that says whom or what: அக்காவை, கேமராவை, வாட்ஸ்அப்பை
        (if (w.length > 3 && w.endsWith("ை")) listOf(w.dropLast(1) + "்", w.dropLast(1)) else emptyList()) + (if (w.endsWith("ுக்கு")) listOf(w.removeSuffix("ுக்கு") + "்") else emptyList()) }

    private fun best(words: List<String>, names: List<String>): Float {
        val head = words.dropLast(1)
        return strip(words.last()).maxOf { last -> val heard = (head + last).joinToString(" "); names.maxOf { Sounds.names(heard, it) } }
    }

    /** Heard Tamil words, compared as [Near] does; one ending in * may go on. */
    private class Some(text: String) {
        private val all = text.split(' ').map { val w = it.removeSuffix("*"); (if (w[0] in '\u0B80'..'\u0BFF') Near.fold(w) else w) to it.endsWith("*") }
        fun has(folded: String) = all.any { (w, more) -> if (more) folded.startsWith(w) else folded == w }
    }
    private val opening = Some("திற திறங்க* திறக்க* திறந்து* ஓபன் ஒபன் ஓவன் ஓப்பன் open")
    private val doing = Some("பண்ணு* பண்ண* பண்றியா போடு* போட* செய்* அடி அடிங்க* விடு* கொடு* ஆப் ஆப்பை செயலி* open call")
    private val calling = Some("கூப்பிடு* கூப்பிட* கூப்டு* கால் போன் ஃபோன் போனை அழை அழைக்க* அழைங்க* டயல் call phone")

    private fun open(q: String, words: List<String>, folded: List<String>, tamil: Boolean): Reply? {
        val name = Regex("^(?:please |can you |naal )*(?:open|launch|start) (?:the |my )?(.+?)(?: app| application)?(?: please)?$").find(q)?.groupValues?.get(1)?.split(' ')
            ?: words.indices.filter { !opening.has(folded[it]) && !doing.has(folded[it]) }.map { words[it] }.takeIf { it.isNotEmpty() && folded.any { f -> opening.has(f) } }
            ?: return null
        val app = phone?.apps().orEmpty().map { it to best(name, it.second) }.maxByOrNull { it.second }
        if (app == null || app.second < SOUNDS_LIKE) return boy(tamil, "No such app", "செயலி இல்லை", "I couldn’t find “${name.joinToString(" ")}” on this phone.", "“${name.joinToString(" ")}” இந்த போனில் இல்லை.", "அந்த செயலி இந்த போனில் இல்லை.").copy(before = "shrug")
        val en = app.first.second.first()
        val ta = app.first.second.firstOrNull { n -> n.any { it in '\u0B80'..'\u0BFF' } }
        return Reply(Who.BOY, if (tamil) ta ?: en else en, if (tamil) "திறக்கிறேன்." else "Opening $en.", if (!tamil) line("Opening $en.", false) else line(if (ta != null) "$ta, திறக்கிறேன்." else "திறக்கிறேன்.", true), act = Act.Open(app.first.first), before = null)
    }

    private val kin = listOf(
        "amma|mom|mum|mummy|mommy|mother|ma|அம்மா", "appa|dad|daddy|father|papa|nanna|அப்பா", "wife|மனைவி", "husband|கணவர்", "anna|elder brother|அண்ணா|அண்ணன்", "akka|elder sister|அக்கா", "thambi|younger brother|தம்பி",
        "thangachi|thangai|younger sister|தங்கச்சி|தங்கை", "paati|patti|grandma|grandmother|பாட்டி", "thatha|grandpa|grandfather|தாத்தா", "mama|uncle|மாமா", "athai|aunty|aunt|அத்தை", "chithi|சித்தி", "chithappa|சித்தப்பா", "office|ஆபீஸ்", "home|வீடு|வீட்டு",
    ).map { it.split('|') }

    private fun call(heard: String, q: String, words: List<String>, folded: List<String>, tamil: Boolean): Reply? {
        val name = Regex("^(?:please |can you )*(?:call|phone|dial|ring)(?: up)?(?: to)? (?:my )?(.+?)(?: please| now)?$").find(q)?.groupValues?.get(1)?.split(' ')
            ?: words.indices.filter { !calling.has(folded[it]) && !doing.has(folded[it]) }.map { words[it] }.takeIf { it.isNotEmpty() && folded.any { f -> calling.has(f) } }
            ?: return null
        val phone = phone ?: return null
        val people = phone.people() ?: return boy(tamil, "Your contacts", "தொடர்புகள்", "Please allow contacts and calls, so that I can find the number.", "எண்ணைக் கண்டுபிடிக்க, தொடர்புகளையும் அழைப்பையும் அனுமதியுங்கள்.").copy(act = Act.LetCall(heard))
        val asked = strip(name.last()).map { (name.dropLast(1) + it).joinToString(" ") }
        val same = kin.firstOrNull { k -> asked.any { a -> k.any { Sounds.of(it) == Sounds.of(a) } } }.orEmpty()
        val found = people.map { (n, number) ->
            val tokens = n.split(' ', '.', '-').filter { it.isNotEmpty() }
            Triple(n, number, maxOf(best(name, listOf(n)), if (tokens.any { t -> same.any { Sounds.of(it) == Sounds.of(t) } }) (if (tokens.size == 1) 1f else .97f) else 0f))
        }.filter { it.third >= SOUNDS_LIKE }.sortedByDescending { it.third }.distinctBy { it.second.filter { c -> c.isDigit() }.takeLast(10) }
        val said = name.joinToString(" ")
        if (found.isEmpty()) return boy(tamil, "No such name", "பெயர் இல்லை", "I couldn’t find “$said” in your contacts.", "“$said” உங்கள் தொடர்புகளில் இல்லை.", "அந்தப் பெயர் தொடர்புகளில் இல்லை.").copy(before = "shrug")
        val near = found.takeWhile { it.third > found[0].third - .06f }.take(3)
        val no = (if (tamil) "வேண்டாம்" else "No") to null
        // speech can be misheard, so nobody is called before the name on the screen has been tapped
        return if (near.size == 1) boy(tamil, near[0].first, near[0].first, "Shall I call ${near[0].first}?", "${near[0].first} – ${near[0].second}\nகூப்பிடவா?", "கூப்பிடவா?").copy(choices = listOf((if (tamil) "கூப்பிடு" else "Call") to Act.Call(near[0].second), no))
        else boy(tamil, "Who shall I call?", "யாரைக் கூப்பிட?", "I found more than one.", "ஒன்றுக்கு மேல் இருக்கிறது. யாரைக் கூப்பிட வேண்டும்?").copy(choices = near.map { (n, number, _) -> (if (near.count { it.first == n } > 1) "$n …${number.takeLast(3)}" else n) to Act.Call(number) } + no)
    }

    private fun volume(q: String, said: (Array<out String>) -> Boolean, tamil: Boolean): Reply? {
        fun has(vararg b: String) = said(b)
        val about = has("volume", "sound", "வால்யூம்", "வால்யூமை", "சத்தம்", "சத்தத்தை", "ஒலி", "சவுண்ட்")
        val steps = when {
            has("mute", "மியூட்") || about && has("off", "ஆஃப்", "நிறுத்து") -> 0
            about && has("full", "maximum", "max", "முழு", "ஃபுல்") -> Act.Volume.FULL
            has("louder") || about && has("up", "raise", "increase", "more", "high", "higher", "கூட்டு", "அதிக", "ஏத்து", "ஏற்று", "ஜாஸ்தி") -> 3
            has("quieter", "softer") || about && has("down", "lower", "reduce", "decrease", "less", "low", "குறை", "கம்மி") -> -3
            else -> return null
        }
        return when {
            steps == 0 -> did(Act.Volume(0), tamil, "Silent", "சத்தம் இல்லை", "The media sound is off.", "சத்தத்தை நிறுத்திவிட்டேன்.")
            steps > 0 -> did(Act.Volume(steps), tamil, "Louder", "சத்தம் அதிகம்", "It’s louder now.", "சத்தத்தைக் கூட்டிவிட்டேன்.")
            else -> did(Act.Volume(steps), tamil, "Quieter", "சத்தம் குறைவு", "It’s quieter now.", "சத்தத்தைக் குறைத்துவிட்டேன்.")
        }
    }

    private fun battery(tamil: Boolean): Reply? {
        val (n, charging) = phone?.battery() ?: return null
        val r = boy(tamil, "$n%", "$n%", "The battery is at $n percent${if (charging) ", and it’s charging" else ""}.", "பேட்டரி, $n சதவீதம்.${if (charging) " சார்ஜ் ஆகிறது." else ""}")
        return r.copy(after = if (n < 20 && !charging) "wow" else null)
    }

    // ---- reminders ----

    private fun water(q: String, ta: Boolean, tamil: Boolean): Reply? =
        if (!ta && !Regex("\\b(i|just|have|had|i've) (just )?(drank|drunk|had|drink)( some| my| a glass of)?( water)?$").containsMatchIn(q) && !Regex("\\bdrank\\b").containsMatchIn(q)) null
        else boy(tamil, "Super!", "சூப்பர்!", "Super! I’ve noted it.", "சூப்பர்! ரொம்ப சந்தோஷம்.").copy(act = Act.Water, before = "clap", after = "cheer")

    private fun part(h: Int) = when (h) { in 3..5 -> "அதிகாலை"; in 6..11 -> "காலை"; in 12..15 -> "மதியம்"; in 16..18 -> "மாலை"; else -> "இரவு" }

    private fun alarm(q: String, numbers: List<Count.Found>, words: List<String>, now: LocalDateTime, tamil: Boolean, said: (Array<out String>) -> Boolean): Reply {
        fun has(vararg b: String) = said(b)
        val first = numbers.firstOrNull()
        val past = Regex("half past (\\w+)").find(q)?.let { m -> Count.all(listOf(m.groupValues[1])).firstOrNull()?.value?.toInt() }
        var h = past ?: first?.value?.toInt() ?: -1
        var m = if (past != null) 30 else first?.value?.let { if (it % 1 == .5) 30 else null } ?: numbers.getOrNull(1)?.value?.toInt() ?: 0
        // "615" for 6:15
        if (h in 100..2359 && h % 100 < 60) { m = h % 100; h /= 100 }
        if (h !in 0..23 || m !in 0..59 || first == null) return boy(tamil, "What time?", "எத்தனை மணிக்கு?", "Tell me the time too, like “Wake me at 6”.", "நேரத்தையும் சொல்லுங்கள். காலை 6 மணிக்கு எழுப்பு, என்று சொல்லலாம்.").copy(before = "think")
        val am = has("am", "a.m", "morning", "காலை", "காலையில்", "அதிகாலை", "விடியற்காலை") || " a m" in " $q" || Regex("\\ba\\b").containsMatchIn(q) && "a m" in q
        val pm = has("pm", "p.m", "evening", "night", "afternoon", "tonight", "மாலை", "மாலையில்", "இரவு", "ராத்திரி", "மதியம்", "சாயங்காலம்") || " p m" in " $q"
        if (h <= 12) {
            val twelve = h % 12
            h = when {
                pm -> if (has("night", "இரவு", "ராத்திரி") && twelve == 0) 0 else twelve + 12
                am -> twelve
                // someone who wants to be woken means the morning; any other alarm rings at the next such time
                has("எழுப்பு", "எழுப்ப") || "wake" in q -> if (twelve in 1..2) twelve + 12 else twelve
                else -> { val t = now.hour * 60 + now.minute; if (t < twelve * 60 + m) twelve else if (t < (twelve + 12) * 60 + m) twelve + 12 else twelve }
            }
        }
        val shown = "${if (h % 12 == 0) 12 else h % 12}:%02d %s".format(m, if (h < 12) "AM" else "PM")
        val ta = "${part(h)} ${if (h % 12 == 0) 12 else h % 12} மணி" + if (m > 0) ", $m நிமிடம்." else "."
        return boy(tamil, shown, shown, "The alarm is set for $shown.", "அலாரம் வைத்துவிட்டேன். $ta").copy(act = Act.Alarm(h, m), before = "okay")
    }

    private val hours = Some("மணி* அவர்*")
    private val moments = Some("second* sec* நொடி* வினாடி* விநாடி* செகண்ட்* செகண்டு*")

    private fun timer(numbers: List<Count.Found>, words: List<String>, folded: List<String>, tamil: Boolean): Reply {
        var seconds = 0.0
        for (n in numbers) {
            val rest = folded.drop(n.to).take(2).joinToString(" ")
            // "half an hour", "அரை மணி நேரம்"
            val unit = when {
                Regex("^(a |an )?(hour|hr)").containsMatchIn(rest) || hours.has(rest.substringBefore(' ')) -> 3600
                moments.has(rest.substringBefore(' ')) -> 1
                else -> 60
            }
            seconds += n.value * unit
        }
        if (numbers.isEmpty() && Regex("\\ban hour\\b").containsMatchIn(words.joinToString(" "))) seconds = 3600.0
        val s = seconds.roundToLong().toInt()
        if (s !in 1..86_400) return boy(tamil, "How long?", "எவ்வளவு நேரம்?", "Tell me how long too, like “Timer for 10 minutes”.", "எவ்வளவு நேரம் என்று சொல்லுங்கள். 10 நிமிடம் டைமர், என்று சொல்லலாம்.").copy(before = "think")
        val h = s / 3600; val m = s % 3600 / 60; val r = s % 60
        fun en(n: Int, w: String) = if (n == 0) null else "$n $w${if (n == 1) "" else "s"}"
        val body = listOfNotNull(en(h, "hour"), en(m, "minute"), en(r, "second")).joinToString(" ")
        val ta = listOfNotNull(if (h > 0) "$h மணி நேரம்" else null, if (m > 0) "$m நிமிடம்" else null, if (r > 0) "$r விநாடி" else null).joinToString(", ") + "."
        return boy(tamil, body, ta.dropLast(1), "The timer is running for $body.", "டைமர் ஓடுகிறது. $ta").copy(act = Act.Timer(s), before = "okay")
    }

    // ---- quick answers ----

    private val plus = Some("plus + add added and கூட்டல்* பிளஸ்* ப்ளஸ்* கூட்டு* கூட்டி*")
    private val minus = Some("minus − less subtract கழித்தல்* மைனஸ்* கழி*")
    private val times = Some("times × x into multiplied multiply பெருக்க* பெருக்கு* பெருக்கி* இன்டு இன்ட்டு இண்டு")
    private val over = Some("÷ divided divide over by வகுத்தல்* வகு* பை")
    private val percent = Some("percent சதவீதம் சதவிகிதம் சதம்")
    private val plain = DecimalFormat("#.####", DecimalFormatSymbols(Locale.ENGLISH))
    private val grouped = DecimalFormat("#,##0.####", DecimalFormatSymbols(Locale.ENGLISH))

    private fun sum(words: List<String>, folded: List<String>, numbers: List<Count.Found>, tamil: Boolean): Reply? {
        if (numbers.size < 2) return null
        if (Regex("\\b(o'clock|am|pm)\\b").containsMatchIn(words.joinToString(" "))) return null
        fun sign(i: Int): Char? = folded[i].let { w -> when { times.has(w) -> '×'; over.has(w) -> '÷'; minus.has(w) -> '−'; plus.has(w) -> '+'; percent.has(w) -> '%'; else -> null } }
        val between = numbers.zipWithNext { a, b -> (a.to until b.from).firstNotNullOfOrNull { sign(it) } }
        val n = numbers.map { it.value }.toMutableList()
        val ops: MutableList<Char> = if (between.all { it != null } && !(between.all { it == '+' } && words.any { it == "and" } && folded.indices.any { i -> sign(i).let { it != null && it != '+' } })) between.map { it!! }.toMutableList()
        else {
            // "பத்தையும் ஐந்தையும் கூட்டு", "add 5 and 6"
            if (n.size != 2) return null
            val away = folded.indices.filter { it !in numbers[0].from until numbers[0].to && it !in numbers[1].from until numbers[1].to && words[it] != "and" }
            mutableListOf(away.firstNotNullOfOrNull { sign(it) } ?: return null)
        }
        if (ops.size == 1 && ops[0] == '%') { val v = n[0] * n[1] / 100; return result("${grouped.format(n[0])}% × ${grouped.format(n[1])}", v, tamil) }
        if ('%' in ops) return null
        val shown = n.indices.joinToString(" ") { i -> (if (i > 0) "${ops[i - 1]} " else "") + grouped.format(n[i]) }
        var i = 0
        while (i < ops.size) if (ops[i] == '×' || ops[i] == '÷') {
            if (ops[i] == '÷' && n[i + 1] == 0.0) return boy(tamil, "$shown = ?", "$shown = ?", "Nobody can divide by zero, not even me!", "பூஜ்ஜியத்தால் வகுக்க யாராலும் முடியாது!").copy(before = "shrug")
            n[i] = if (ops[i] == '×') n[i] * n[i + 1] else n[i] / n[i + 1]
            n.removeAt(i + 1); ops.removeAt(i)
        } else i++
        var v = n[0]
        for (k in ops.indices) v = if (ops[k] == '+') v + n[k + 1] else v - n[k + 1]
        return result(shown, v, tamil)
    }

    private fun result(shown: String, v: Double, tamil: Boolean): Reply {
        val r = (v * 1e4).roundToLong() / 1e4
        val title = "$shown = ${grouped.format(r)}"
        return Reply(Who.BOY, title, "", line(if (tamil) "விடை, " + Counted.said(r) else "The answer is ${plain.format(r)}.", tamil), before = "think")
    }

    private val months = listOf("january|jan|ஜனவரி", "february|feb|பிப்ரவரி|பிப்ரவரி", "march|mar|மார்ச்", "april|apr|ஏப்ரல்", "may|மே", "june|jun|ஜூன்", "july|jul|ஜூலை", "august|aug|ஆகஸ்ட்", "september|sep|sept|செப்டம்பர்", "october|oct|அக்டோபர்", "november|nov|நவம்பர்", "december|dec|டிசம்பர்")
        .map { it.split('|').map { w -> if (w[0] > '\u0B7F') Near.fold(w) else w } }

    private fun daysTo(words: List<String>, folded: List<String>, numbers: List<Count.Found>, q: String, now: LocalDateTime, tamil: Boolean, said: (Array<out String>) -> Boolean): Reply? {
        fun has(vararg b: String) = said(b)
        val today = now.toLocalDate()
        fun next(month: Int, day: Int): LocalDate? = (0..4).firstNotNullOfOrNull { y -> runCatching { LocalDate.of(today.year + y, month, day) }.getOrNull()?.takeIf { it >= today } }
        if (has("christmas", "கிறிஸ்துமஸ்", "கிருஸ்துமஸ்")) return on(next(12, 25)!!, today, tamil, "Christmas", "கிறிஸ்துமஸ்")
        if ("new year" in q && "tamil" !in q || has("நியூ") || has("ஆங்கில") && has("புத்தாண்டு")) return on(next(1, 1)!!, today, tamil, "New Year’s Day", "ஆங்கிலப் புத்தாண்டு")
        val m = months.indexOfFirst { names -> folded.any { w -> names.any { n -> if (n[0] > '\u0B7F') w.startsWith(n) && n.length > 2 || w == n else w == n } } }
        if (m < 0) return null
        val asks = has("how", "days", "left", "till", "until", "when", "எத்தனை", "இன்னும்", "நாள்", "நாட்கள்", "கிழமை", "what", "which")
        if (!asks) return null
        if (numbers.isEmpty()) return boy(tamil, "Which day?", "எந்த நாள்?", "Say the day too, like “January 14”.", "மீண்டும் சொல்லுங்கள்.").copy(before = "think")
        val day = numbers.firstOrNull { it.value % 1 == 0.0 && it.value in 1.0..31.0 }?.value?.toInt() ?: Regex("\\b(\\d+)(st|nd|rd|th)\\b").find(q)?.groupValues?.get(1)?.toInt() ?: return null
        val d = next(m + 1, day) ?: return null
        val e = d.dayOfMonth.toString() + " " + d.month.name.lowercase().replaceFirstChar { it.uppercase() }
        return on(d, today, tamil, e, "")
    }

    // ---- fun ----

    private fun riddle(asked: Boolean, now: LocalDateTime, tamil: Boolean): Reply? {
        if (!asked) return null
        val r = Fun.next(Fun.riddles, now)
        val title = if (tamil) "விடுகதை" else "A riddle"
        val ask = Reply(Who.BOY, title, if (tamil) r.ta else r.en, line(if (tamil) r.ta else r.en, tamil), pause = 12_000, choices = listOf((if (tamil) "விடை சொல்லு" else "Tell me") to null))
        val tell = Reply(Who.BOY, title, if (tamil) r.taAnswer else r.enAnswer, line(if (tamil) r.taAnswer else r.enAnswer, tamil))
        return ask.copy(parts = listOf(ask, tell), before = "think", after = "clap")
    }

    private fun play(q: String, said: (Array<out String>) -> Boolean, now: LocalDateTime, tamil: Boolean): Reply? {
        fun has(vararg b: String) = said(b)
        val short = q.count { it == ' ' } < 5
        return when {
            has("joke", "jokes", "ஜோக்", "ஜோக்கு", "நகைச்சுவை") || "make me laugh" in q || "funny" in q || has("சிரிக்க") -> {
                val (ta, en) = Fun.next(Fun.jokes, now)
                boy(tamil, "A joke", "ஒரு ஜோக்", en, ta).copy(after = "laugh")
            }
            short && has("dance", "டான்ஸ்", "நடனம்") || q == "ஆடு" -> boy(tamil, "Watch me dance!", "என் ஆட்டம் பாருங்கள்!", "", "").copy(say = emptyList(), after = "dance")
            short && has("sing", "song", "பாடு", "பாட்டு", "பாட்டுப்", "பாட") -> {
                val s = Fun.next(Fun.songs, now)
                Reply(Who.BOY, if (tamil) "என் பாட்டு" else "My song", s.joinToString("\n"), s.map { Line(it, true, sung = true) }, before = null, after = "shy", clip = "sing")
            }
            short && (has("sleep", "தூங்கு", "தூங்க", "தூங்கப்") || "good night" in q || has("குட்") && has("நைட்") || has("இரவு") && has("வணக்கம்")) -> boy(tamil, "Good night!", "இரவு வணக்கம்!", "Good night! Sleep well.", "இரவு வணக்கம்! நல்லா தூங்குங்கள்.").copy(act = Act.Sleep)
            short && (has("clap", "கைதட்டு") || has("கை") && has("தட்டு")) -> boy(tamil, "Well done!", "சபாஷ்!", "Well done!", "சபாஷ்!").copy(before = "clap", after = "clap")
            short && has("laugh", "smile", "சிரி", "சிரிங்க") -> boy(tamil, "Ha ha!", "ஹா ஹா!", "", "").copy(say = emptyList(), after = "laugh")
            short && has("thanks", "thank", "நன்றி", "தேங்க்ஸ்") -> boy(tamil, "You’re welcome!", "பரவாயில்லை!", "You’re welcome!", "பரவாயில்லை!").copy(after = "shy")
            "what can you do" in q || "what can i ask" in q || short && has("help", "உதவி") || has("என்ன") && has("செய்வாய்", "செய்வ", "செய்வீங்க", "கேட்கலாம்") -> boy(
                tamil, "You can ask me", "என்னிடம் கேட்கலாம்",
                "Open WhatsApp • Call Amma • Torch on • Volume up • Wake me at 6 • Timer for 10 minutes • I drank water • Battery • 25 times 12 • How many days to January 14 • Show the calendar • Black theme • Open settings • Dance • Sing • Tell a joke • Ask a riddle • Go to sleep",
                "வாட்ஸ்அப் திற • அம்மாவைக் கூப்பிடு • டார்ச் ஆன் • சத்தம் கூட்டு • 6 மணிக்கு எழுப்பு • 10 நிமிடம் டைமர் • தண்ணீர் குடித்தேன் • பேட்டரி எவ்வளவு • 25 பெருக்கல் 12 • ஜனவரி 14 எத்தனை நாள் • காலண்டர் காட்டு • கருப்பு தீம் • அமைப்புகள் திற • டான்ஸ் ஆடு • பாட்டு பாடு • ஜோக் சொல்லு • விடுகதை சொல்லு • தூங்கு",
            ).copy(say = line(if (tamil) "இதையெல்லாம் கேட்கலாம்." else "You can ask me all this.", tamil), before = "proud")
            else -> null
        }
    }

    companion object { const val SOUNDS_LIKE = .66f }
}

/** A number the way the recordings say it: 12,345 is "12 ஆயிரத்து" and "345.". */
object Counted {
    fun said(v: Double): String {
        if (v < 0) return "மைனஸ், " + said(-v)
        val whole = v.toLong()
        val rest = ((v - whole) * 1e4).roundToLong()
        val digits = if (rest == 0L) "" else "%04d".format(rest).trimEnd('0')
        val out = ArrayList<String>()
        if (whole >= 10_000_000) return "பெரிய எண்!"
        val lakh = whole / 100_000; val thousand = whole / 1000 % 100; val unit = whole % 1000
        if (lakh > 0) out += if (thousand + unit == 0L) "$lakh லட்சம்." else "$lakh லட்சத்து,"
        if (thousand > 0) out += if (unit == 0L) "$thousand ஆயிரம்." else "$thousand ஆயிரத்து,"
        if (unit > 0 || whole == 0L) out += "$unit."
        if (digits.isNotEmpty()) { out += "புள்ளி,"; digits.forEachIndexed { i, c -> out += c + if (i == digits.lastIndex) "." else "," } }
        return out.joinToString(" ")
    }
}
