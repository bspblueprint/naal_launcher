package com.bspblueprint.naal.talk

import com.bspblueprint.naal.calendar.Moon
import com.bspblueprint.naal.calendar.Span
import com.bspblueprint.naal.calendar.TamilCalendar
import com.bspblueprint.naal.calendar.ap
import com.bspblueprint.naal.calendar.hm
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class Who { BOY, THATHA, AKKA }

/** Something to say aloud. [tamil] picks the voice, [rest] is a longer breath after it, in milliseconds, and a [sung] line is only ever sung. */
data class Line(val text: String, val tamil: Boolean, val rest: Int = 0, val sung: Boolean = false)

/**
 * What to show and what to say. [understood] is false when the question made no sense to him. A story comes in [parts], shown and
 * said one after another. [before] and [after] are what he plays around his words, and [clip] is how he moves while he says them.
 * [choices] are shown as buttons; he waits [pause] milliseconds for one, and does what it stands for.
 */
data class Reply(
    val who: Who, val title: String, val body: String, val say: List<Line>, val understood: Boolean = true, val parts: List<Reply> = emptyList(),
    val act: Act? = null, val before: String? = null, val after: String? = null, val clip: String? = null, val choices: List<Pair<String, Act?>> = emptyList(), val pause: Int = 20_000,
)

/**
 * Answers a spoken question from what the launcher already knows. Nothing here uses the internet.
 * Speech-to-text spells Tamil words in many ways, so each topic is found by the bits that stay the same.
 */
class Brain(private val stories: () -> Stories = { error("no stories here") }, phone: Phone? = null, private val kurals: () -> Kurals) {
    private val english: Locale = Locale.forLanguageTag("en-IN")
    private val ta = Locale.forLanguageTag("ta-IN")

    private val orders = Orders(phone) { d, today, tamil, en, inTamil -> on(d, today, tamil, en, inTamil) }
    private val near by lazy { Near(feasts.map { it.ta }) }

    /** Answers what was heard. Tamil is first set right against the questions he knows, since words that sound alike get mixed up. */
    fun answer(heard: String, now: LocalDateTime, tamil: Boolean): Reply {
        if (heard.none { it in '\u0B80'..'\u0BFF' }) return find(heard, now, tamil)
        val (question, like) = near.best(heard)
        // with a name or a number in it, it is no question he knows by heart
        if (like < .95f) orders.answer(heard, now, tamil)?.let { return it }
        if (like >= Near.SURE) return find(question, now, tamil)
        val r = find(heard, now, tamil)
        return if (r.understood) r else if (like >= Near.LIKELY) find(question, now, tamil) else orders.guess(heard, now, tamil) ?: r
    }

    private fun find(heard: String, now: LocalDateTime, tamil: Boolean): Reply {
        val q = heard.lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{M}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()
        val today = now.toLocalDate()
        orders.answer(heard, now, tamil)?.let { return it }
        fun has(vararg bits: String) = bits.any { it in q }

        if (has("kural", "kurral", "thiruk", "tiruk", "valluvar", "குறள்", "வள்ளுவ")) return kural(q, today, tamil)
        if (has("nalla ne", "nalla na", "nella ne", "good time", "auspicious time", "நல்ல நே")) return nalla(now, tamil)
        if (has("rahu", "raahu", "ragu", "ராகு")) return span(today, now, tamil, "Rahu kalam", "ராகு காலம்") { it.rahu }
        if (has("yama", "எம", "யம")) return span(today, now, tamil, "Yamagandam", "எமகண்டம்") { it.yama }
        if (has("kuligai", "kulikai", "gulikai", "குளிகை")) return span(today, now, tamil, "Kuligai", "குளிகை") { it.kuligai }
        if (has("amavas", "amawas", "amma vas", "new moon", "அமாவாச")) return on(TamilCalendar.nextMoon(today, Moon.NEW), today, tamil, "Amavasai", "அமாவாசை")
        if (has("pournam", "pornam", "purnim", "poornim", "full moon", "பௌர்ணம", "பவுர்ணம")) return on(TamilCalendar.nextMoon(today, Moon.FULL), today, tamil, "Pournami", "பௌர்ணமி")
        festival(q, today, tamil)?.let { return it }
        if (has("muhurt", "muhurat", "mugurt", "முகூர்த்த")) {
            val d = (0L..500L).map { today.plusDays(it) }.firstOrNull { TamilCalendar.isMuhurtham(it) }
            if (d != null) return on(d, today, tamil, "The next muhurtham day", "அடுத்த முகூர்த்த நாள்")
        }
        if (has("thagaval", "tagaval", "thagavel", "thakaval", "தகவல்")) return story(q, tamil, { stories().thagavalOf(today) }) { stories().thagaval }
        if (has("story", "stories", "moral", "kathai", "kadhai", "கதை")) return story(q, tamil, { stories().moralOf(today) }) { stories().morals }
        if (has("thithi", "tithi", "திதி", "natchath", "nakshat", "nachath", "நட்சத்திர", "star")) {
            val p = TamilCalendar.panchang(today)
            return say(
                Who.BOY, tamil, "Today’s thithi and star", "இன்றைய திதி",
                "Today is ${p.thithiName.en}. The star is ${p.star}.", "இன்று ${p.thithiName.ta}. நட்சத்திரம் ${p.star}.",
            )
        }
        val tomorrow = has("tomorrow", "நாளை")
        if (!tomorrow && (has("time", "clock", "மணி", "நேரம்"))) return time(now, tamil)
        if (tomorrow || has("date", "day", "today", "month", "தேதி", "இன்று", "இன்னைக்கு", "நாள்", "கிழமை", "மாதம்")) return day(today.plusDays(if (tomorrow) 1 else 0), tomorrow, tamil)
        if (has("hello", "hi ", "vanakkam", "வணக்கம்") || q == "hi") return say(
            Who.BOY, tamil, "Vanakkam!", "வணக்கம்!", "Vanakkam! Ask me the date, Nalla neram, or a Thirukkural.", "வணக்கம்! தேதி, நல்ல நேரம், திருக்குறள், எதுவும் கேளுங்கள்.",
        ).copy(before = "wave")
        return say(
            Who.BOY, tamil, "I didn’t understand", "புரியவில்லை",
            "Sorry, I didn’t understand. You can ask me the time, the date, Nalla neram, Amavasai, a festival or a Thirukkural.",
            "மன்னிக்கவும், புரியவில்லை. நேரம், தேதி, நல்ல நேரம், அமாவாசை, பண்டிகை, திருக்குறள் கேட்கலாம்.",
        ).copy(understood = false)
    }

    private fun say(who: Who, tamil: Boolean, title: String, titleTa: String, body: String, bodyTa: String) =
        if (tamil) Reply(who, titleTa, bodyTa, listOf(Line(bodyTa, true))) else Reply(who, title, body, listOf(Line(body, false)))

    private fun wantsOther(q: String) = listOf("another", "next", "different", "one more", "வேறு", "இன்னொரு", "அடுத்த").any { it in q }

    /** Thatha tells it in Tamil, whichever language he was asked in. */
    private fun story(q: String, tamil: Boolean, today: () -> Story, all: () -> List<Story>): Reply {
        val s = if (wantsOther(q)) (all() - today()).random() else today()
        val title = if (tamil) s.ta else s.en
        val parts = s.parts.map { p -> Reply(Who.THATHA, title, p, Stories.sentences(p).map { Line(it, true, rest = 260) }) }
        return parts[0].copy(say = parts.flatMap { it.say }, parts = parts, before = if (parts.size > 1) "tthink" else "twow", after = if (parts.size > 1) "tbless" else "tlaugh")
    }

    private fun kural(q: String, today: LocalDate, tamil: Boolean): Reply {
        val n = Regex("\\d+").find(q)?.value?.toIntOrNull()
        val k = n?.let { kurals().byNumber(it) } ?: if (wantsOther(q)) kurals().other() else kurals().ofTheDay(today)
        val meaning = if (tamil) k.tamil else k.english + "."
        return Reply(
            Who.THATHA, if (tamil) "குறள் ${k.number}" else "Thirukkural ${k.number}", "${k.line1}\n${k.line2}\n\n$meaning",
            listOf(Line("${k.line1} ${k.line2}", true), Line(meaning, tamil)), after = "tbless",
        )
    }

    private fun time(now: LocalDateTime, tamil: Boolean): Reply {
        val h = now.hour + now.minute / 60.0
        val clock = "${if (now.hour % 12 == 0) 12 else now.hour % 12}:%02d %s".format(now.minute, ap(h))
        val part = when (now.hour) { in 4..5 -> "அதிகாலை"; in 6..11 -> "காலை"; in 12..15 -> "மதியம்"; in 16..18 -> "மாலை"; else -> "இரவு" }
        val hour = if (now.hour % 12 == 0) 12 else now.hour % 12
        val body = if (now.minute == 0) "இப்போது $part $hour மணி." else "இப்போது $part $hour மணி ${now.minute} நிமிடம்."
        val after = if (now.hour !in 4..22) "awow" else if (now.minute % 2 == 0) "anamaste" else "alaugh"
        return (if (tamil) Reply(Who.AKKA, clock, body, listOf(Line(body, true))) else Reply(Who.AKKA, clock, "It’s $clock now.", listOf(Line("It’s $clock now.", false)))).copy(before = "athink", after = after)
    }

    private fun day(d: LocalDate, tomorrow: Boolean, tamil: Boolean): Reply {
        val k = TamilCalendar.tamil(d)
        val m = TamilCalendar.monthName(k.month)
        val f = TamilCalendar.festival(d)
        val e = d.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", english))
        val body = "${if (tomorrow) "Tomorrow" else "Today"} is $e. In Tamil it’s ${m.en} ${k.day}." + (f?.let { " It’s ${it.en}." } ?: "")
        val bodyTa = "${if (tomorrow) "நாளை" else "இன்று"} ${m.ta} ${k.day}, ${TamilCalendar.weekdayLong(d)}. ${d.format(DateTimeFormatter.ofPattern("d MMMM yyyy", ta))}." + (f?.let { " ${it.ta}." } ?: "")
        return say(Who.BOY, tamil, "${m.en} ${k.day}", "${m.ta} ${k.day}", body, bodyTa).copy(after = if (f != null) "cheer" else null)
    }

    private fun tamilSpan(s: Span): String {
        fun p(h: Double) = when { h < 12 -> "காலை"; h < 16 -> "மதியம்"; else -> "மாலை" }
        return "${p(s.from)} ${hm(s.from)} முதல் ${hm(s.to)} வரை"
    }

    private fun nalla(now: LocalDateTime, tamil: Boolean): Reply {
        val today = now.toLocalDate()
        val h = now.hour + now.minute / 60.0
        val t = TamilCalendar.dayTimes(today).nalla
        val next = t.find { it.from > h }
        val on = t.find { h in it }
        val after = TamilCalendar.dayTimes(today.plusDays(1)).nalla.first()
        val en = "Today’s Nalla neram is ${t.joinToString(" and ") { it.text }}. " +
            (on?.let { "It’s on now, till ${hm(it.to)} ${ap(it.to)}. " } ?: "") +
            (next?.let { "The next one is ${it.text}." } ?: "The next one is tomorrow, ${after.text}.")
        val inTamil = "இன்றைய நல்ல நேரம் ${t.joinToString(", ") { tamilSpan(it) }}. " +
            (next?.let { "அடுத்த நல்ல நேரம் ${tamilSpan(it)}." } ?: "அடுத்தது நாளை ${tamilSpan(after)}.")
        return say(Who.BOY, tamil, "Nalla neram", "நல்ல நேரம்", en, inTamil)
    }

    private fun span(today: LocalDate, now: LocalDateTime, tamil: Boolean, en: String, inTamil: String, pick: (com.bspblueprint.naal.calendar.DayTimes) -> Span): Reply {
        val s = pick(TamilCalendar.dayTimes(today))
        val h = now.hour + now.minute / 60.0
        val state = if (h in s) " It’s on now." else if (h >= s.to) " It’s over for today." else ""
        return say(Who.BOY, tamil, en, inTamil, "Today’s $en is ${s.text}.$state", "இன்றைய $inTamil ${tamilSpan(s)}.")
    }

    /** "Thai Pusam is on Friday, 22 January 2027. That's in 31 days." */
    private fun on(d: LocalDate, today: LocalDate, tamil: Boolean, en: String, inTamil: String): Reply {
        val n = ChronoUnit.DAYS.between(today, d)
        val e = d.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", english))
        val left = when (n) { 0L -> "That’s today."; 1L -> "That’s tomorrow."; else -> "That’s in $n days." }
        val leftTa = when (n) { 0L -> "அது இன்று."; 1L -> "அது நாளை."; else -> "இன்னும் $n நாட்கள்." }
        val k = TamilCalendar.tamil(d)
        return say(
            Who.BOY, tamil, en, inTamil.ifEmpty { d.format(DateTimeFormatter.ofPattern("d MMMM", ta)) }, "$en is on $e. $left",
            "${if (inTamil.isEmpty()) "" else "$inTamil "}${d.format(DateTimeFormatter.ofPattern("d MMMM yyyy", ta))}, ${TamilCalendar.weekdayLong(d)}, ${TamilCalendar.monthName(k.month).ta} ${k.day}. $leftTa",
        )
    }

    private class Feast(val en: String, val ta: String, val bits: List<String>, val match: (String) -> Boolean)

    private val feasts = listOf(
        Feast("Mattu Pongal", "மாட்டுப் பொங்கல்", listOf("mattu", "maattu", "மாட்டு")) { it == "Mattu Pongal" },
        Feast("Kaanum Pongal", "காணும் பொங்கல்", listOf("kaanum", "kanum", "காணும்")) { it == "Kaanum" },
        Feast("Bhogi", "போகி", listOf("bhogi", "bogi", "போகி")) { it == "Bhogi" },
        Feast("Thai Pusam", "தைப்பூசம்", listOf("pusam", "poosam", "pucham", "பூசம்")) { it == "Thai Pusam" },
        Feast("Thai Pongal", "தைப்பொங்கல்", listOf("pongal", "பொங்கல்")) { it == "Thai Pongal" },
        Feast("Deepavali", "தீபாவளி", listOf("deepavali", "dipavali", "diwali", "divali", "தீபாவளி")) { it == "Deepavali" },
        Feast("Karthigai Deepam", "கார்த்திகை தீபம்", listOf("deepam", "dipam", "தீபம்")) { it == "Deepam" },
        Feast("Vinayagar Chaturthi", "விநாயகர் சதுர்த்தி", listOf("vinayag", "ganesh", "chaturthi", "விநாயக")) { it == "Chaturthi" },
        Feast("Gokulashtami", "கோகுலாஷ்டமி", listOf("gokul", "krishna", "janmash", "கோகுல", "கிருஷ்ண")) { it == "Gokulashtami" },
        Feast("Navaratri", "நவராத்திரி", listOf("navarat", "navrat", "golu", "நவராத்")) { it == "Navaratri" },
        Feast("Ayudha Puja", "ஆயுத பூசை", listOf("ayudha", "ayutha", "ஆயுத")) { it == "Ayudha Puja" },
        Feast("Vijayadasami", "விஜயதசமி", listOf("vijaya", "dussehra", "dasara", "விஜயதச")) { it == "Vijayadasami" },
        Feast("Tamil New Year", "தமிழ்ப் புத்தாண்டு", listOf("tamil new year", "puthandu", "puttandu", "புத்தாண்டு")) { it == "New Year" },
        Feast("Aadi Perukku", "ஆடிப்பெருக்கு", listOf("perukku", "peruku", "பெருக்கு")) { it == "Aadi Perukku" },
        Feast("Panguni Uthiram", "பங்குனி உத்திரம்", listOf("uthiram", "uttiram", "உத்திரம்")) { it == "Uthiram" },
        Feast("Maasi Magam", "மாசி மகம்", listOf("maasi magam", "masi magam", "மாசி மக")) { it == "Maasi Magam" },
        Feast("Vaikasi Visakam", "வைகாசி விசாகம்", listOf("visakam", "vaisak", "விசாகம்")) { it == "Visakam" },
        Feast("Vaikunta Ekadasi", "வைகுண்ட ஏகாதசி", listOf("vaikun", "வைகுண்ட")) { it == "Ekadasi" },
        Feast("Arudra Darisanam", "ஆருத்ரா தரிசனம்", listOf("arudra", "aruthra", "ஆருத்ரா")) { it == "Arudra" },
    )

    private fun festival(q: String, today: LocalDate, tamil: Boolean): Reply? {
        for (f in feasts) if (f.bits.any { it in q }) {
            val d = (0L..420L).map { today.plusDays(it) }.firstOrNull { d -> TamilCalendar.festival(d)?.let { f.match(it.en) } == true }
            return if (d != null) on(d, today, tamil, f.en, f.ta)
            else say(Who.BOY, tamil, f.en, f.ta, "I don’t have the next date for ${f.en} yet.", "அடுத்த ${f.ta} தேதி இன்னும் என்னிடம் இல்லை.")
        }
        if (listOf("festival", "holiday", "பண்டிகை", "திருவிழா").any { it in q }) {
            val d = (0L..420L).map { today.plusDays(it) }.firstOrNull { TamilCalendar.festival(it) != null } ?: return null
            val n = TamilCalendar.festival(d)!!
            val f = feasts.find { it.match(n.en) }
            return on(d, today, tamil, f?.en ?: n.en, n.ta)
        }
        return null
    }

}
