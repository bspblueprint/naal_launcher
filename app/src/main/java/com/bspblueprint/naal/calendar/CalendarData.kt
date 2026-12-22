package com.bspblueprint.naal.calendar

/** A Tamil name and what to call it in English. */
data class Names(val ta: String, val en: String)

/** Names and tables from the approved Naal design. */
object CalendarData {
    val months = listOf(
        Names("சித்திரை", "Chithirai"),
        Names("வைகாசி", "Vaikasi"),
        Names("ஆனி", "Aani"),
        Names("ஆடி", "Aadi"),
        Names("ஆவணி", "Aavani"),
        Names("புரட்டாசி", "Purattasi"),
        Names("ஐப்பசி", "Aippasi"),
        Names("கார்த்திகை", "Karthigai"),
        Names("மார்கழி", "Margazhi"),
        Names("தை", "Thai"),
        Names("மாசி", "Maasi"),
        Names("பங்குனி", "Panguni"),
    )

    /** Two months to a season; shown on a day with nothing else to say. */
    val seasons = listOf(
        Names("இளவேனில்", "Early summer"),
        Names("முதுவேனில்", "High summer"),
        Names("கார்", "Rains"),
        Names("கூதிர்", "Cold season"),
        Names("முன்பனி", "Early dew"),
        Names("பின்பனி", "Late dew"),
    )

    /** Sunday first. */
    val weekdays = listOf("ஞாயிறு", "திங்கள்", "செவ்வாய்", "புதன்", "வியாழன்", "வெள்ளி", "சனி")

    val hours = listOf(
        Names("வைகறை", "Before dawn"),
        Names("காலை", "Morning"),
        Names("நண்பகல்", "Midday"),
        Names("எற்பாடு", "Afternoon"),
        Names("மாலை", "Evening"),
        Names("யாமம்", "Midnight"),
    )

    val thithi = listOf(
        Names("பிரதமை", "Prathamai"),
        Names("துவிதியை", "Dwitiyai"),
        Names("திருதியை", "Thrithiyai"),
        Names("சதுர்த்தி", "Chathurthi"),
        Names("பஞ்சமி", "Panchami"),
        Names("சஷ்டி", "Sashti"),
        Names("சப்தமி", "Sapthami"),
        Names("அஷ்டமி", "Ashtami"),
        Names("நவமி", "Navami"),
        Names("தசமி", "Dasami"),
        Names("ஏகாதசி", "Ekadasi"),
        Names("துவாதசி", "Dwadasi"),
        Names("திரயோதசி", "Thrayodasi"),
        Names("சதுர்த்தசி", "Chathurdasi"),
        Names("பௌர்ணமி", "Pournami"),
        Names("அமாவாசை", "Amavasai"),
    )

    val stars = listOf(
        "Aswini", "Bharani", "Karthigai", "Rohini", "Mirugasirisham", "Thiruvathirai", "Punarpoosam", "Poosam", "Ayilyam",
        "Magam", "Pooram", "Uthiram", "Hastham", "Chithirai", "Swathi", "Visakam", "Anusham", "Kettai",
        "Moolam", "Pooradam", "Uthiradam", "Thiruvonam", "Avittam", "Sathayam", "Poorattathi", "Uthirattathi", "Revathi",
    )

    /** Festival days, from Tamil Nadu holiday lists. Moon-based dates are filled in up to December 2027. */
    val festivals = mapOf(
        "2026-04-14" to Names("தமிழ்ப் புத்தாண்டு", "New Year"),
        "2026-05-01" to Names("சித்ரா பௌர்ணமி", "Chithra Pournami"),
        "2026-05-30" to Names("வைகாசி விசாகம்", "Visakam"),
        "2026-08-03" to Names("ஆடிப்பெருக்கு", "Aadi Perukku"),
        "2026-08-12" to Names("ஆடி அமாவாசை", "New moon"),
        "2026-09-04" to Names("கோகுலாஷ்டமி", "Gokulashtami"),
        "2026-09-14" to Names("விநாயகர் சதுர்த்தி", "Chaturthi"),
        "2026-10-11" to Names("நவராத்திரி", "Navaratri"),
        "2026-10-20" to Names("ஆயுத பூசை", "Ayudha Puja"),
        "2026-10-21" to Names("விஜயதசமி", "Vijayadasami"),
        "2026-11-08" to Names("தீபாவளி", "Deepavali"),
        "2026-11-24" to Names("கார்த்திகை தீபம்", "Deepam"),
        "2026-12-20" to Names("வைகுண்ட ஏகாதசி", "Ekadasi"),
        "2026-12-24" to Names("ஆருத்ரா தரிசனம்", "Arudra"),
        "2027-01-14" to Names("போகி", "Bhogi"),
        "2027-01-15" to Names("தைப்பொங்கல்", "Thai Pongal"),
        "2027-01-16" to Names("மாட்டுப் பொங்கல்", "Mattu Pongal"),
        "2027-01-17" to Names("காணும் பொங்கல்", "Kaanum"),
        "2027-01-22" to Names("தைப்பூசம்", "Thai Pusam"),
        "2027-02-20" to Names("மாசி மகம்", "Maasi Magam"),
        "2027-03-22" to Names("பங்குனி உத்திரம்", "Uthiram"),
        "2027-04-14" to Names("தமிழ்ப் புத்தாண்டு", "New Year"),
        "2027-04-20" to Names("சித்ரா பௌர்ணமி", "Chithra Pournami"),
        "2027-08-02" to Names("ஆடி அமாவாசை", "New moon"),
        "2027-08-03" to Names("ஆடிப்பெருக்கு", "Aadi Perukku"),
        "2027-08-25" to Names("கோகுலாஷ்டமி", "Gokulashtami"),
        "2027-09-04" to Names("விநாயகர் சதுர்த்தி", "Chaturthi"),
        "2027-09-30" to Names("நவராத்திரி", "Navaratri"),
        "2027-10-08" to Names("ஆயுத பூசை", "Ayudha Puja"),
        "2027-10-09" to Names("விஜயதசமி", "Vijayadasami"),
        "2027-10-28" to Names("தீபாவளி", "Deepavali"),
        "2027-12-11" to Names("கார்த்திகை தீபம்", "Deepam"),
    )

    /** Which festival picture to draw. */
    val festivalScenes = mapOf(
        "2026-04-14" to "newyear",
        "2026-05-01" to "pournami",
        "2026-08-03" to "perukku",
        "2026-08-12" to "amavasai",
        "2026-09-04" to "gokul",
        "2026-09-14" to "vinayagar",
        "2026-10-11" to "golu",
        "2026-10-12" to "golu",
        "2026-10-13" to "golu",
        "2026-10-14" to "golu",
        "2026-10-15" to "golu",
        "2026-10-16" to "golu",
        "2026-10-17" to "golu",
        "2026-10-18" to "golu",
        "2026-10-19" to "golu",
        "2026-10-20" to "ayudha",
        "2026-10-21" to "golu",
        "2026-11-08" to "deepavali",
        "2026-11-24" to "deepam",
        "2027-01-14" to "bhogi",
        "2027-01-15" to "pongal",
        "2027-01-16" to "mattu",
        "2027-01-17" to "kaanum",
        "2027-01-22" to "pusam",
        "2027-02-20" to "magam",
        "2027-03-22" to "uthiram",
        "2027-04-14" to "newyear",
        "2027-04-20" to "pournami",
        "2027-08-02" to "amavasai",
        "2027-08-03" to "perukku",
        "2027-08-25" to "gokul",
        "2027-09-04" to "vinayagar",
        "2027-09-30" to "golu",
        "2027-10-01" to "golu",
        "2027-10-02" to "golu",
        "2027-10-03" to "golu",
        "2027-10-04" to "golu",
        "2027-10-05" to "golu",
        "2027-10-06" to "golu",
        "2027-10-07" to "golu",
        "2027-10-08" to "ayudha",
        "2027-10-09" to "golu",
        "2027-10-28" to "deepavali",
        "2027-12-11" to "deepam",
    )

    /** Muhurtham days of 2027 that two published Tamil calendars agree on. */
    val muhurtham = setOf(
        "2027-01-20", "2027-01-28", "2027-02-01", "2027-02-05", "2027-02-08", "2027-02-11", "2027-02-18", "2027-02-25",
        "2027-02-26", "2027-03-04", "2027-03-10", "2027-03-11", "2027-03-18", "2027-03-24", "2027-03-25", "2027-04-04",
        "2027-04-11", "2027-04-12", "2027-04-18", "2027-04-23", "2027-04-26", "2027-05-09", "2027-05-12", "2027-05-16",
        "2027-05-17", "2027-05-19", "2027-05-26", "2027-05-27", "2027-06-07", "2027-06-10", "2027-06-13", "2027-06-17",
        "2027-06-24", "2027-06-25", "2027-07-05", "2027-07-09", "2027-07-14", "2027-08-20", "2027-08-29", "2027-09-03",
        "2027-09-05", "2027-09-12", "2027-09-13", "2027-09-17", "2027-10-20", "2027-10-22", "2027-10-27", "2027-11-01",
        "2027-11-10", "2027-11-18", "2027-11-25", "2027-12-02", "2027-12-09", "2027-12-16",
    )
}
