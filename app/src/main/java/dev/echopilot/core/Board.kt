package dev.echopilot.core

fun sampleTrips(changed: Boolean) = listOf(
    Trip("W1", "Western Express", 340, 555, if (changed) 380 else 520),
    Trip("S2", "Sahyadri Line", 365, 585, if (changed) 590 else 440),
    Trip("D3", "Deccan Rider", 390, 610, 350)
).let { if (changed) it.reversed() else it }

fun Query.encode() = "v1/$before/$rank"
fun decodeRule(raw: String?): Query? {
    val p = raw?.split('/') ?: return null
    if (p.size != 3 || p[0] != "v1") return null
    val time = p[1].toIntOrNull()?.takeIf { it in 0..1440 } ?: return null
    val rank = p[2].toIntOrNull()?.takeIf { it in 1..2 } ?: return null
    return Query(time,rank)
}

data class Reply(val message: String, val detail: Trip? = null)
class Board(rows: List<Trip>, saved: String? = null) {
    var trips = rows.toList()
        private set
    var rule = decodeRule(saved)
        private set
    private var last: Query? = null
    private var revision = 0
    private var selection: Pair<Int, String>? = null
    val selected: Trip? get() = selection?.takeIf { it.first == revision }?.let { ref ->
        trips.singleOrNull { it.id == ref.second }
    }
    val canSave get() = last != null && selected != null

    fun replace(rows: List<Trip>) {
        trips = rows.toList()
        revision++
        last = null
        selection = null
    }

    private fun find(query: Query): Reply {
        val trip = query.choose(trips)
        selection = trip?.let { revision to it.id }
        last = query
        if (trip == null || selected == null) return Reply("No unique match. Try a later time or a different rank.")
        return Reply("${trip.name} • ₹${trip.fare}, arrives ${clock(trip.arrival)}. Say “open that one”.")
    }

    fun handle(command: Command): Reply = when(command) {
        is Find -> find(command.query)
        Action.SAVE -> if (!canSave) Reply("Find a bus first.") else {
            rule = last
            Reply("Saved as My bus. I’ll check current fares each time.")
        }
        Action.RUN -> rule?.let { find(it) } ?: Reply("Find a bus and say “save as my bus” first.")
        Action.CLEAR -> { rule = null; Reply("My bus removed.") }
        Action.OPEN -> selected?.let { Reply("Opening ${it.name}.",it) } ?: Reply("Find a bus first. I need a current selection.")
        Action.SUMMARY -> Reply(if (trips.isEmpty()) "No departures." else
            "${trips.size} sample buses to Mumbai. Fares start at ₹${trips.minOf { it.fare }}. First arrival at ${clock(trips.minOf { it.arrival })}.")
        else -> Reply("Try “cheapest before 10 am” or “open settings”.")
    }
}

/** Navigation labels only. Never infer a target from partial or fuzzy text. */
object Navigation {
    val pages = setOf("battery", "display", "storage", "apps", "sound", "sound & vibration", "wallpaper & style", "notifications")
    fun summary(labels: List<String>): String {
        val names = pages.filter { target("com.android.settings",false,labels,Tap(it)) != null }
        return if (names.isEmpty()) "No supported pages visible." else "Visible pages • " + names.joinToString(", ")
    }
    fun target(packageName: String, sensitive: Boolean, labels: List<String>, tap: Tap): Int? {
        if (packageName != "com.android.settings" || sensitive || tap.label !in pages) return null
        return labels.indices.singleOrNull { labels[it].trim().equals(tap.label, ignoreCase = true) }
    }
}
