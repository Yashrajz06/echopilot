package dev.echopilot

import dev.echopilot.core.AnswerModel
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ModelTest {
    @Test fun inferFromUnseenText() {
        val assets = File("src/main/assets")
        AnswerModel(File(assets,"answers.onnx"),File(assets,"vocab.txt").readLines()).use { model ->
            for(city in listOf("Pune","Nagpur","Kochi")) {
                val source = "The robotics workshop will take place in $city on Saturday. Registration closes on Thursday."
                assertEquals(city,model.answer("Where will the robotics workshop take place?",source))
                assertEquals("Thursday",model.answer("When does registration close?",source))
            }
            assertNull(model.answer("", "Nobody."))
            assertNull(model.answer("Where?", ""))
        }
    }
}
