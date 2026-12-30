package dev.echopilot

import dev.echopilot.core.*
import org.junit.Test
import org.junit.Assert.*

class LanguageTest {
    @Test fun devanagari(){
        assertEquals(Action.SETTINGS,parse("सेटिंग्स खोलो।"))
        assertEquals(Action.CAMERA,parse("कॅमेरा उघडा."))
        assertEquals(Action.RUN,parse("माझी बस"))
        assertEquals(Action.OPEN,parse("हे उघडा."))
        assertEquals(Find(Query(600)),parse("दस बजे से पहले।"))
    }
    @Test fun urdu(){ assertEquals(Action.BACK,parse("واپس۔"));assertEquals(Action.SUMMARY,parse("خلاصہ")) }
    @Test fun slavic(){
        assertEquals(Action.CAMERA,parse("Открой камеру."))
        assertEquals(Action.SETTINGS,parse("Відкрий налаштування!"))
    }
    @Test fun aliasedRules(){
        listOf("cheapest","सबसे सस्ता।","सर्वात स्वस्त","سب سے سستا","Самый дешевый.","Найдешевший").forEach {
            assertEquals(Rule(Sort.PRICE),Rule.parseRequest(it))
        }
    }
}
