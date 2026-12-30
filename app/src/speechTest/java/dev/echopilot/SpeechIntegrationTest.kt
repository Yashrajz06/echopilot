package dev.echopilot

import dev.echopilot.core.*
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.nio.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
class SpeechIntegrationTest {
    private fun decode(file:String, lang:String):Command {
        val bytes=File("src/androidTest/assets/$file.f32").readBytes()
        val audio=FloatArray(bytes.size/4)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(audio)
        val result=TinySpeech.transcribe(RuntimeEnvironment.getApplication(),lang,audio)
        return parse(result)
    }
    @Test fun english() { assertEquals(Action.SETTINGS,decode("voice","en")) }
    @Test fun hindi() { assertEquals(Action.SETTINGS,decode("hi","hi-Deva")) }
    @Test fun marathi() { assertEquals(Find(Query()),decode("mr","mr-Deva")) }
}
