package dev.echopilot

import dev.echopilot.core.*
import org.junit.Test
import org.junit.Assert.*

class CommandsTest {
    private val rows = listOf(Trip("a","A",350,570,450), Trip("b","B",350,600,300), Trip("c","C",350,550,450))
    @Test fun natural() = assertEquals(Find(Query(600)),parse("Find me the cheapest bus to Mumbai that arrives before 10 a.m."))
    @Test fun spoken() = assertEquals(Find(Query(600)),parse("Cheapest before ten AM"))
    @Test fun minutes() = assertEquals(Find(Query(570,2)),parse("second cheapest bus before 9:30am"))
    @Test fun midnight() = assertEquals(Find(Query(0)),parse("cheapest before 12 AM"))
    @Test fun noon() = assertEquals(Find(Query(720)),parse("cheapest before 12 PM"))
    @Test fun rejectMalformed() {
        listOf("cheapest before 29:30","cheapest before 9:60","cheapest before 13 am","cheapest before",
            "cheapest in Delhi","buy this","send a message","","tap","not open settings","a".repeat(500)).forEach {
            assertEquals(it,Action.UNKNOWN,parse(it))
        }
    }
    @Test fun strictDeadlineAndTieBreak() = assertEquals("c", Query(600).choose(rows)?.id)
    @Test fun cheapestUsesPrice() = assertEquals("b",Query().choose(rows)?.id)
    @Test fun secondPrice() = assertEquals("a",Query(600,2).choose(rows)?.id)
    @Test fun noDepartures() = assertNull(Query().choose(emptyList()))
    @Test fun tooFew() = assertNull(Query(560,2).choose(rows))
    @Test fun numericClock() { assertEquals("12:00 am",clock(0)); assertEquals("12:03 pm",clock(723)) }
    @Test fun aliases() { assertEquals(Action.OPEN,parse("Isko open karo")); assertEquals(Action.SETTINGS,parse("settings kholo")) }
    @Test fun tap() = assertEquals(Tap("battery"),parse("Tap   Battery!"))
}
