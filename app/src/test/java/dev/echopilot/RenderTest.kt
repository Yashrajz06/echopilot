package dev.echopilot

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RenderTest {
    @Test fun compactScreen() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        var view = activity.window.decorView
        fun capture(name: String) {
            view.measure(View.MeasureSpec.makeMeasureSpec(786,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1704,View.MeasureSpec.EXACTLY))
            view.layout(0,0,786,1704)
            val frame = Bitmap.createBitmap(786,1704,Bitmap.Config.ARGB_8888)
            view.draw(Canvas(frame))
            val file = File("build/previews/$name.png")
            file.parentFile?.mkdirs()
            file.outputStream().use { frame.compress(Bitmap.CompressFormat.PNG,100,it) }
            assertTrue(file.length() > 5000)
        }
        capture("home")
        activity.submit("cheapest before 10 am")
        capture("result")
        activity.submit("study mode")
        capture("study")
        controller.pause().stop().destroy()
        val reader = Robolectric.buildActivity(ReaderActivity::class.java).setup()
        view=reader.get().window.decorView
        capture("reader")
        reader.get().submit("cheapest above four stars")
        capture("filtered")
        reader.pause().stop().destroy()
    }
}
