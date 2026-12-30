package dev.echopilot

import dev.echopilot.core.*
import org.junit.Test
import org.junit.Assert.*

class ScreenTest {
    private val shop = Page.from("Budget ₹749 • 4.0 stars\nPlus ₹1,199 • 4.6 stars\nPro ₹2,000 • 4.9 stars")
    @Test fun ratingFilter() = assertTrue(Rule.parseRequest("cheapest above four stars")!!.choose(shop)!!.text.startsWith("Plus"))
    @Test fun highest() = assertTrue(Rule(Sort.RATING).choose(shop)!!.text.startsWith("Pro"))
    @Test fun secondPrice() = assertTrue(Rule(Sort.SECOND).choose(shop)!!.text.startsWith("Plus"))
    @Test fun arrival() = assertEquals("A ₹500 9:50 am", Rule.parseRequest("cheapest before ten am")!!.choose(Page.from("A ₹500 9:50 am\nB ₹450 10:00 am"))?.text)
    @Test fun uncertainPrice() = assertNull(Rule(Sort.PRICE).choose(Page.from("Price ₹300 was ₹500")))
    @Test fun noRupees() = assertNull(Rule(Sort.PRICE).choose(Page.from("X $49")))
    @Test fun ignoresIncompleteRule() { assertNull(Rule.decode("BEFORE/1600"));assertNull(Rule.decode("TAP/1")) }
    @Test fun ruleReplaysOnNewSource() {
        val saved = Rule.decode(Rule(Sort.PRICE).encode())!!
        assertTrue(saved.choose(shop)!!.text.startsWith("Budget"))
        assertTrue(saved.choose(Page.from("Budget ₹999\nPro ₹900"))!!.text.startsWith("Pro"))
    }
    @Test fun uniqueQuote() {
        val reading = Reading(shop)
        reading.selectAnswer("Plus");assertNotNull(reading.selection)
        reading.selectAnswer("stars");assertNull(reading.selection)
    }
    @Test fun noStaleFollowUp() {
        val reading = Reading(shop)
        reading.run(Rule(Sort.PRICE));reading.run(Rule(Sort.BEFORE,200));assertNull(reading.selection)
    }
    @Test fun summaryGrounded() { assertTrue(summarize(shop.source).lines().all { it in shop.source }) }
    @Test fun noSensitiveInput() { assertTrue(restricted("Your OTP is 15690"));assertTrue(restricted("Enter password")) }
    @Test fun denyUnsafeApp() { assertFalse(controlledApp("com.sample.bank"));assertFalse(controlledApp("com.android.systemui")) }
    @Test fun ambiguousTap() {assertNull(Page(listOf(Line("Home",0),Line("Home",1))).match("home"))}
    @Test fun onlyNamedNavigation() { assertFalse(safePageName("pay"));assertTrue(safePageName("Library")) }
}
