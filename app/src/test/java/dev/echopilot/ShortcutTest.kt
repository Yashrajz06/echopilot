package dev.echopilot

import dev.echopilot.core.*
import org.junit.Test
import org.junit.Assert.*

class ShortcutTest {
    @Test fun sequence() {
        val plan=SequencePlan.parseCommand("create routine morning to battery status then cheapest before 10 am then open that one")!!
        assertEquals("morning",plan.name)
        assertEquals(3,plan.steps.size)
        assertEquals(plan,SequencePlan.parseCommand("create morning to "+plan.encode()))
    }
    @Test fun invalid() {
        for(command in listOf("summary","open that one then summary","battery status then open that one","summary then type hello",
            "open calculator then summary","summary then run a","study mode then commute mode","summary then tap library",
            "summary then summary then summary then summary then summary then summary")) {
            assertNull(command,SequencePlan.parseCommand("create routine work to $command"))
        }
    }
    @Test fun scene() {
        assertEquals(Scene.STUDY,sceneFor("i'm studying"))
        assertEquals(Scene.NORMAL,sceneFor("normal mode"))
        assertNull(sceneFor("study mode off tomorrow"))
    }
    @Test fun wave() {
        val w=Wave()
        assertFalse(w.accept(true,10))
        assertFalse(w.accept(false,200))
        assertFalse(w.accept(true,300))
        assertTrue(w.accept(false,550))
        assertFalse(w.accept(false,650))
        assertFalse(w.accept(true,800))
        assertFalse(w.accept(false,801))
        assertFalse(w.accept(true,850))
        assertFalse(w.accept(false,3200))
    }
    @Test fun advice() {
        assertTrue(powerAdvice(20,false,false).contains("Low battery"))
        assertFalse(powerAdvice(-1,false,false).contains("Low battery"))
        assertTrue(powerAdvice(1,true,false).contains("is on"))
        assertTrue(powerAdvice(50,true,true).contains("thermal"))
    }
}
