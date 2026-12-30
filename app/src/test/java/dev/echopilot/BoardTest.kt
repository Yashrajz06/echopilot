package dev.echopilot

import org.junit.Assert.*
import org.junit.Test
import dev.echopilot.core.*

class BoardTest {
    private val board = Board(sampleTrips(false))
    private fun ask(text: String) = board.handle(parse(text))
    @Test fun cannotInventSelection() = assertNull(ask("open it").detail)
    @Test fun openingFollowsResult() { ask("cheapest before 10"); assertEquals("S2",ask("open it").detail?.id) }
    @Test fun changedBoardInvalidates() { ask("cheapest"); board.replace(board.trips.reversed()); assertNull(ask("open it").detail) }
    @Test fun emptyResultInvalidates() { ask("cheapest"); ask("cheapest before 5 am"); assertNull(ask("open it").detail) }
    @Test fun saveRequiresMatch() { ask("save"); assertNull(board.rule) }
    @Test fun reloadAndReprice() {
        ask("cheapest before 10 am"); ask("save this as my bus")
        val later = Board(sampleTrips(true),board.rule!!.encode())
        later.handle(Action.RUN)
        assertEquals("W1",later.selected?.id)
        assertEquals(380,later.selected?.fare)
    }
    @Test fun saveIsRule() { ask("second cheapest before 11"); ask("save"); assertEquals("v1/660/2",board.rule?.encode()) }
    @Test fun forget() { ask("cheapest"); ask("save"); ask("forget my bus"); assertNull(board.rule) }
    @Test fun brokenDataIgnored() {
        listOf(null,"","v1/1234","v1/-1/1","v1/0/3","v1/1650/2","v1/x/1","v2/1/1").forEach { assertNull(decodeRule(it)) }
    }
    @Test fun duplicateId() { board.replace(board.trips + board.trips.last()); ask("cheapest"); assertNull(board.selected) }
    @Test fun summary() { assertTrue(ask("summary").message.contains("₹350")) }
    @Test fun reordersDoNotChangeWinner() {
        repeat(50) { assertEquals("S2", Query(600).choose(board.trips.shuffled())?.id) }
    }
    private fun target(labels: List<String>, name: String="battery", app: String="com.android.settings", locked: Boolean=false) =
        Navigation.target(app,locked,labels,Tap(name))
    @Test fun summaryExposesKnownPagesOnly() { assertEquals("Visible pages • battery",Navigation.summary(listOf("Battery","A username","Personal text"))) }
    @Test fun skipsDuplicateLabels() { assertEquals("No supported pages visible.",Navigation.summary(listOf("Display","Display"))) }
    @Test fun exactMatch() = assertEquals(1,target(listOf("Battery usage","Battery")))
    @Test fun duplicatesRejected() = assertNull(target(listOf("battery","Battery")))
    @Test fun partialRejected() = assertNull(target(listOf("Battery saver")))
    @Test fun unsupportedRejected() = assertNull(target(listOf("Pay"),"pay"))
    @Test fun sensitiveRejected() = assertNull(target(listOf("Battery"),locked=true))
    @Test fun otherPackageRejected() = assertNull(target(listOf("Battery"),app="other"))
}
