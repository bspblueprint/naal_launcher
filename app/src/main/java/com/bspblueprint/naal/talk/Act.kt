package com.bspblueprint.naal.talk

/** Something he does because he was asked to, besides answering. */
sealed interface Act {
    data class Open(val key: String) : Act
    data class Call(val number: String) : Act
    /** Android asks whether Naal may see the contacts and place calls; then the same question is answered again. */
    data class LetCall(val question: String) : Act
    data class Torch(val on: Boolean) : Act
    /** Louder or quieter by so many steps; 0 is silent, [FULL] as loud as it goes. */
    data class Volume(val steps: Int) : Act { companion object { const val FULL = 100 } }
    data class Alarm(val hour: Int, val minute: Int) : Act
    data class Timer(val seconds: Int) : Act
    data object Water : Act
    data class Go(val to: Room) : Act
    data class Black(val on: Boolean) : Act
    data object Sleep : Act

    /** These come before the answer; the others take the home screen away, so the answer comes first. */
    val first get() = this is Torch || this is Volume || this is Water || this is Black
}

/** Where Naal can take someone. */
enum class Room { CALENDAR, PAGES, APPS, SETTINGS }

/** What the phone can tell him: its apps, the people in it, and its battery. */
interface Phone {
    /** Each app's key, and the names it goes by. */
    fun apps(): List<Pair<String, List<String>>>
    /** Names and numbers, or null while Naal may not see them. */
    fun people(): List<Pair<String, String>>?
    /** In percent, and whether it is charging. */
    fun battery(): Pair<Int, Boolean>
}
