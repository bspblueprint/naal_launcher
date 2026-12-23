package com.bspblueprint.naal

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bspblueprint.naal.apps.Desk
import com.bspblueprint.naal.talk.Who
import java.time.LocalDateTime
import kotlin.reflect.KProperty

/** Everything the person has chosen, kept on the phone only. */
class Store(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("naal", Context.MODE_PRIVATE)

    private inner class Saved<T>(start: T, private val write: SharedPreferences.Editor.(T) -> Unit) {
        private var now by mutableStateOf(start)
        operator fun getValue(owner: Any?, p: KProperty<*>): T = now
        operator fun setValue(owner: Any?, p: KProperty<*>, value: T) {
            now = value
            prefs.edit().apply { write(value) }.apply()
        }
    }

    private fun flag(key: String, d: Boolean) = Saved(prefs.getBoolean(key, d)) { putBoolean(key, it) }
    private fun number(key: String, d: Int) = Saved(prefs.getInt(key, d)) { putInt(key, it) }
    private fun pairs(key: String) = Saved(prefs.getStringSet(key, emptySet())!!.associate { it.substringBefore('=') to it.substringAfter('=') }) { v -> putStringSet(key, v.map { "${it.key}=${it.value}" }.toSet()) }
    private fun text(key: String, d: String) = Saved(prefs.getString(key, d) ?: d) { putString(key, it) }

    /** Look for a newer Naal once a day. */
    var updateCheck by flag("updateCheck", true)
    var updateCheckedAt by Saved(prefs.getLong("updateCheckedAt", 0L)) { putLong("updateCheckedAt", it) }

    /** App names: "ta", "both" or "en". */
    var names by text("names", "both")
    /** The black theme, in place of the colors of the Tamil month. */
    var black by flag("black", false)
    /** Whether the app list has said where Naal's settings are now. */
    var settingsTold by flag("settingsTold", false)
    var wordOfDay by flag("word", false)

    /** Open the screen saver when the charger is plugged in on the home screen. */
    var saverOnCharge by flag("saverOnCharge", true)

    /** Naal's picture on the lock screen: wanted or not, which one is there now, when it was put there, and the number Android gave it. */
    var lockPicture by flag("lockPicture", false)
    var lockShown by text("lockShown", "")
    var lockId by number("lockId", 0)
    var lockSetAt by Saved(prefs.getLong("lockSetAt", 0L)) { putLong("lockSetAt", it) }

    /** The language he listens and answers in: "en" or "ta". */
    var talk by text("talk", "en")
    var aloud by flag("aloud", true)
    var micAsked by flag("micAsked", false)

    /** The phone's voices chosen for each person and language (in Tamil, none means Naal's own), and how high each voice was found to be, in Hz. */
    private var voices by pairs("voices")
    var voiceHz by pairs("voiceHz")
    private fun voiceKey(who: Who, tamil: Boolean) = if (tamil) "$who-ta" else "$who-false"
    fun voiceOf(who: Who, tamil: Boolean): String? = voices[voiceKey(who, tamil)]
    fun setVoice(who: Who, tamil: Boolean, name: String?) { voices = if (name == null) voices - voiceKey(who, tamil) else voices + (voiceKey(who, tamil) to name) }

    /** He says which app a notification came from. */
    var bell by flag("bell", false)
    /** The phone's question about contacts and calls has been asked. */
    var callAsked by flag("callAsked", false)

    /** How often he does something by himself, in minutes. */
    var actEvery by number("actEvery", 60)

    var waterOn by flag("waterOn", true)
    var waterStart by number("waterStart", 6 * 60)
    var waterEnd by number("waterEnd", 21 * 60)
    var waterEvery by number("waterEvery", 60)
    val water get() = WaterClock(waterOn, waterStart, waterEnd, waterEvery.coerceAtLeast(5))

    var waterAnswered by Saved(prefs.getString("waterAnswered", null)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }) { putString("waterAnswered", it?.toString()) }
    var actedAt by Saved(prefs.getLong("actedAt", 0L)) { putLong("actedAt", it) }

    /** The last day he was seen waking up. */
    var wokeOn by text("wokeOn", "")

    var learned by Saved(prefs.getStringSet("learned", emptySet())!!.mapNotNull { it.toIntOrNull() }.toSet()) { v -> putStringSet("learned", v.map { it.toString() }.toSet()) }

    /** Apps under the street, in order; null until the first list is made. */
    var home by Saved(prefs.getString("home", null)?.let { if (it.isEmpty()) emptyList() else it.split("\n") }) { putString("home", it?.joinToString("\n")) }

    /** The pages after the first, as [Desk.write] writes them. */
    var pagesNow by text("pages", ""); private set
    var desk: Desk
        get() = Desk(home.orEmpty(), Desk.pages(pagesNow))
        set(d) { if (d.dock != home) home = d.dock; pagesNow = d.write() }

    companion object {
        /** The most apps under the street. */
        const val HOME_SLOTS = 8
        @Volatile private var one: Store? = null
        fun of(context: Context): Store = one ?: synchronized(this) { one ?: Store(context.applicationContext).also { one = it } }
    }
}
