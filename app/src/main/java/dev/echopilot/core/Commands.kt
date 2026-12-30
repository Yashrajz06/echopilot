package dev.echopilot.core

import java.util.Locale

data class Trip(val id: String, val name: String, val departure: Int, val arrival: Int, val fare: Int)
fun clock(minutes: Int): String = String.format(Locale.US, "%d:%02d %s",
    (minutes / 60 + 11) % 12 + 1, minutes % 60, if (minutes < 720) "am" else "pm")

data class Query(val before: Int = 1440, val rank: Int = 1) {
    init { require(before in 0..1440 && rank in 1..2) }
    fun choose(trips: List<Trip>): Trip? = trips.filter { it.arrival < before }
        .sortedWith(compareBy(Trip::fare, Trip::arrival, Trip::id)).getOrNull(rank - 1)
    fun label() = (if (rank == 2) "Second cheapest" else "Cheapest") +
        if (before < 1440) " before ${clock(before)}" else " today"
}

sealed interface Command
data class Find(val query: Query) : Command
data class Tap(val label: String) : Command
enum class Action : Command {
    OPEN, SAVE, RUN, CLEAR, SUMMARY, SETTINGS, CAMERA, CALCULATOR, BACK, DOWN, UP, HOME, UNKNOWN
}

private val search = Regex("""(?:(?:find|show)(?: me)? )?(?:the )?(second )?cheapest(?: bus)?(?: to mumbai)?(?:(?: that)?(?: arrives?| arriving| reaches(?: mumbai)?)? before (.+))?""")
private val at = Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""")
private val numbers = listOf("zero","one","two","three","four","five","six","seven","eight","nine","ten","eleven","twelve")

private fun time(raw: String): Int? {
    val normalized = raw.replace("a m","am").replace("p m","pm")
    val first = normalized.substringBefore(" ")
    val value = if (first in numbers) normalized.replaceFirst(first, numbers.indexOf(first).toString()) else normalized
    val (h, m, suffix) = at.matchEntire(value)?.destructured ?: return null
    val hour = h.toInt()
    val minute = m.toIntOrNull() ?: 0
    if (minute > 59) return null
    if (suffix.isEmpty()) return if (hour < 24) hour * 60 + minute else null
    if (hour !in 1..12) return null
    return (hour % 12) * 60 + minute + if (suffix == "pm") 720 else 0
}

fun parse(raw: String): Command {
    if (raw.length > 180) return Action.UNKNOWN
    val s = canonical(raw).lowercase(Locale.ROOT).replace(Regex("[.,?!]"),"").trim()
        .replace(Regex("\\s+")," ").removePrefix("please ")
    return when(s) {
        "open that one", "open it", "open that", "isko open karo", "ye wala kholo" -> Action.OPEN
        "save", "save my bus", "save as my bus", "save this as my bus" -> Action.SAVE
        "my bus", "find my bus", "run my bus" -> Action.RUN
        "forget my bus", "clear my bus" -> Action.CLEAR
        "summary", "what can i open", "summarize", "what's on my screen", "what is on my screen", "read screen" -> Action.SUMMARY
        "open settings", "settings kholo" -> Action.SETTINGS
        "open camera", "camera kholo" -> Action.CAMERA
        "open calculator", "calculator kholo" -> Action.CALCULATOR
        "back", "go back", "wapas" -> Action.BACK
        "home", "go home" -> Action.HOME
        "scroll down", "neeche karo" -> Action.DOWN
        "scroll up", "upar karo" -> Action.UP
        "sabse sasta bus", "sabse sasta wala dikhao" -> Find(Query())
        else -> {
            if (s.startsWith("tap ") && s.length in 5..64) return Tap(s.drop(4))
            val match = search.matchEntire(s) ?: return Action.UNKNOWN
            val deadline = match.groups[2]?.let { time(it.value) ?: return Action.UNKNOWN } ?: 1440
            Find(Query(deadline, if (match.groups[1] == null) 1 else 2))
        }
    }
}
