package dev.echopilot.core

import java.util.Locale

data class Line(val text: String, val target: Int? = null)
data class Page(val rows: List<Line>, val input: Int? = null) {
    val source get() = rows.joinToString("\n") { it.text }.take(12000)
    fun match(label: String) = rows.singleOrNull { it.text.equals(label.trim(),true) && it.target != null }
    companion object {
        fun from(text: String) = Page(text.take(12000).lineSequence().map(String::trim)
            .filter(String::isNotBlank).take(220).map { Line(it) }.toList())
    }
}
private val secret = Regex("""(?i)\b(otp|one.time (?:passcode|password|code)|passcode|password|verification code|cvv|upi pin|pin code|security code|sign in|log in)\b|(?:\d[ -]?){13,19}""")
fun restricted(text: String) = secret.containsMatchIn(text)
fun safePageName(name: String) = name.lowercase(Locale.ROOT) in setOf("home","library","downloads","photos","videos",
    "explore","search","recent","recents","favorites","favourites","news","saved","categories","details","more info",
    "view details","next page","previous page","about","history","albums","files","calendar","today","updates")
fun controlledApp(pkg: String): Boolean {
    val p = pkg.lowercase(Locale.ROOT)
    return p.isNotBlank() && p !in setOf("android","com.android.systemui","com.android.settings") &&
        !Regex("bank|wallet|payment|google.android.apps.nbu|phonepe|paytm|authenticator|password|keychain|permissioncontroller|packageinstaller|echopilot").containsMatchIn(p)
}

private val currency = Regex("""(?i)(?:₹|\binr\s*|\brs\.?\s*)\s*(\d[\d,]*(?:\.\d{1,2})?)(?![\d,.])""")
private val stars = Regex("""(?i)(?:[★⭐]\s*([0-5](?:\.\d+)?)|([0-5](?:\.\d+)?)\s*(?:stars?\b|★|⭐|/5))""")
private val hour = Regex("""(?i)\b(\d{1,2}:\d\d\s*(?:am|pm)?|\d{1,2}\s*(?:am|pm))\b""")
private fun Line.price(): Double? = currency.findAll(text).singleOrNull()?.groupValues?.get(1)?.replace(",","")?.toDoubleOrNull()?.takeIf { it.isFinite() }
private fun Line.rating(): Double? = stars.find(text)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toDoubleOrNull()?.takeIf { it<=5 }
private fun Line.arrival(): Int? {
    val t = hour.findAll(text).lastOrNull()?.value ?: return null
    return (parse("cheapest before $t") as? Find)?.query?.before
}

enum class Sort { PRICE, SECOND, RATING, ABOVE_FOUR, BEFORE, SUMMARY }
data class Rule(val mode: Sort, val deadline: Int = 1440) {
    fun label(): String = when(mode) {
        Sort.PRICE -> "Cheapest"
        Sort.SECOND -> "Second cheapest"
        Sort.RATING -> "Highest rated"
        Sort.ABOVE_FOUR -> "Cheapest above 4 stars"
        Sort.BEFORE -> "Cheapest before ${clock(deadline)}"
        Sort.SUMMARY -> "Summary"
    }
    fun choose(page: Page): Line? {
        if(mode==Sort.SUMMARY) return null
        if(mode==Sort.RATING) return page.rows.mapNotNull { row -> row.rating()?.let { row to it } }
            .maxByOrNull { it.second }?.first
        return page.rows.filter {
            when(mode) {
                Sort.ABOVE_FOUR -> (it.rating() ?: -1.0)>4
                Sort.BEFORE -> (it.arrival() ?: 1440)<deadline
                else -> true
            }
        }.mapNotNull { row -> row.price()?.let { row to it } }.sortedBy { it.second }
            .getOrNull(if(mode==Sort.SECOND) 1 else 0)?.first
    }
    fun encode() = "${mode.name}/$deadline"
    companion object {
        fun decode(s: String?): Rule? {
            val bits = s?.split('/') ?: return null
            if(bits.size != 2) return null
            val sort = Sort.entries.find { it.name==bits[0] } ?: return null
            val n = bits[1].toIntOrNull() ?: return null
            if(if (sort==Sort.BEFORE) n !in 0..1439 else n!=1440) return null
            return Rule(sort,n)
        }
        fun parseRequest(raw: String): Rule? {
            val s = canonical(raw).lowercase(Locale.ROOT).trimEnd('?', '.', '!').removePrefix("show me ").removePrefix("the ")
            return when(s) {
                "which is cheapest","which is the cheapest","cheapest one","cheapest product","sabse sasta","sabse sasta wala dikhao" -> Rule(Sort.PRICE)
                "second cheapest one" -> Rule(Sort.SECOND)
                "best rated","highest rated","highest rating" -> Rule(Sort.RATING)
                "cheapest above 4 stars","cheapest above four stars","cheapest over 4 stars","cheapest above 4","cheapest with a rating above four stars" -> Rule(Sort.ABOVE_FOUR)
                else -> when(val cmd = parse(s)) {
                    is Find -> when {
                        cmd.query.before < 1440 && cmd.query.rank == 2 -> null
                        cmd.query.before < 1440 -> Rule(Sort.BEFORE, cmd.query.before)
                        cmd.query.rank == 2 -> Rule(Sort.SECOND)
                        else -> Rule(Sort.PRICE)
                    }
                    Action.SUMMARY -> Rule(Sort.SUMMARY)
                    else -> null
                }
            }
        }
    }
}

/** Extractive graph ranking. The result only contains original sentences in source order. */
fun summarize(source: String): String {
    val sentences = source.take(12000).split(Regex("""\n+|(?<=[.!?])\s+"""))
        .map { it.trim().take(260) }.filter { it.length>2 }.distinct().take(75)
    if (sentences.isEmpty()) return "No readable text found."
    val stop = setOf("with","this","that","from","your","will","have","more","here","there")
    val tokens = sentences.map { row -> Regex("""[\p{L}\d]{3,}""").findAll(row.lowercase(Locale.ROOT)).map { it.value }.toSet()-stop }
    val edges = tokens.indices.map { i -> tokens.indices.map { j ->
        if (i==j) 0.0 else tokens[i].intersect(tokens[j]).size.toDouble() / (1+tokens[i].size+tokens[j].size)
    } }
    val sums = edges.map { it.sum().coerceAtLeast(0.001) }
    var scores = tokens.map { 1.0 }
    repeat(8) {
        scores = tokens.indices.map { i -> 0.15+0.85*tokens.indices.sumOf { j -> edges[j][i]*scores[j]/sums[j] } }
    }
    return sentences.indices.sortedByDescending { scores[it]+0.35/(1+it)+minOf(12,tokens[it].size)*0.035 }
        .take(3).sorted().joinToString("\n") { sentences[it] }
}

class Reading(val page: Page) {
    var selection: Line? = null
        private set
    var lastRule: Rule? = null
        private set
    fun run(rule: Rule): String {
        selection = rule.choose(page)
        lastRule = if(selection!=null || rule.mode==Sort.SUMMARY) rule else null
        if (rule.mode==Sort.SUMMARY) return summarize(page.source)
        return selection?.let { "${rule.label()}\n${it.text}" }
            ?: "No matching row. Use one ₹ price and its details per item."
    }
    fun selectAnswer(quote: String?) {
        lastRule = null
        selection = if(quote==null) null else page.rows.singleOrNull { it.text.contains(quote,ignoreCase=true) }
    }
}
