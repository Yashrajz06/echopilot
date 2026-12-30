package dev.echopilot

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.*

/** Small APK-level smoke run with no test framework dependency. Run via scripts/device-test.sh. */
class SmokeRunner : Instrumentation() {
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    private val passed = mutableListOf<String>()
    private fun descendants(v: View): List<View> {
        val out = mutableListOf(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) out.addAll(descendants(v.getChildAt(i)))
        return out
    }
    private lateinit var app: Activity
    private fun views() = descendants(app.window.decorView)
    private fun click(text: String) {
        check(views().filterIsInstance<Button>().single { it.text.toString() == text }.performClick())
    }
    private fun enter(text: String) {
        views().filterIsInstance<EditText>().single().setText(text)
        click("Run")
    }
    private fun expect(text: String) {
        val labels = views().filterIsInstance<TextView>().map { it.text.toString() }
        check(labels.any { it.contains(text) }) { "Missing $text in $labels" }
    }
    private fun step(label: String, work: () -> Unit) {
        var issue: Throwable? = null
        runOnMainSync { try { work() } catch (t: Throwable) { issue = t } }
        issue?.let { throw it }
        passed.add(label)
        sendStatus(0, Bundle().apply { putString("stream","PASS $label\n") })
    }
    private fun launch() {
        app = startActivitySync(Intent(targetContext,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as MainActivity
    }
    override fun onStart() {
        val prefs = targetContext.getSharedPreferences("pilot",0)
        val previous = prefs.getString("routine",null)
        try {
            prefs.edit().remove("routine").commit()
            launch()
            step("sample board") { expect("Pune → Mumbai"); expect("₹440") }
            step("no stale open") { enter("open that one"); expect("current selection") }
            step("typed time query") { enter("cheapest before 10 am"); expect("Sahyadri Line • ₹440") }
            step("save routine") { click("Save as My bus"); expect("Saved as My bus") }
            step("fare change invalidates choice") { click("Change fares"); enter("open it"); expect("current selection") }
            step("run saved rule") { click("Run My bus"); expect("Western Express • ₹380") }
            step("summary") { enter("summary"); expect("3 sample buses") }
            step("phone tab") { click("Phone controls"); expect("Settings remote"); expect("Calculator") }
            step("study scene") { enter("study mode"); enter("open camera"); expect("limits launches"); enter("normal mode"); click("Phone controls") }
            step("back to board") { enter("go back"); expect("Pune → Mumbai") }
            runOnMainSync { app.finish() }
            waitForIdleSync()
            launch()
            step("reload persisted rule") { click("Run My bus"); expect("Sahyadri Line • ₹440") }
            step("forget routine") { click("Forget"); enter("my bus"); expect("save as my bus” first") }
            step("unsupported input") { enter("pay now"); expect("Try “cheapest before") }
            step("open details") { enter("cheapest before 10 am"); click("Open that one"); expect("Opening Sahyadri Line") }
            prefs.edit().putString("routine",previous).commit()
            runOnMainSync { app.finish() }
            waitForIdleSync()
            app = startActivitySync(Intent(targetContext,ReaderActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            step("screen reader") { expect("Campus bulletin"); expect("Pick screenshot") }
            step("screen ranking") { click("Cheapest"); expect("Cheapest\nVisitor tickets") }
            // Change the result first so a stale "Cheapest" message cannot pass.
            for ((language, phrase) in listOf(
                "Hindi" to "सबसे सस्ता।",
                "Marathi" to "सर्वात स्वस्त",
                "Urdu" to "سب سے سستا۔",
                "Russian" to "Самый дешёвый.",
                "Ukrainian" to "Найдешевший!"
            )) {
                step("$language typed command") {
                    click("Top rated")
                    expect("Highest rated\nWeekend pass")
                    enter(phrase)
                    expect("Cheapest\nVisitor tickets")
                }
            }
            step("screen rating") { click("Top rated"); expect("Highest rated\nWeekend pass") }
            // Run real native dependencies away from the UI thread.
            val modelAnswer = LocalReader.answer(targetContext,"Where will the workshop take place?",
                "The workshop will take place in Pune on Saturday.")
            step("on-device answer model → $modelAnswer") { check(modelAnswer=="Pune") { "Unexpected model answer $modelAnswer" } }
            for((file,lang,expected) in listOf(
                Triple("voice","en",dev.echopilot.core.Action.SETTINGS),
                Triple("hi","hi-Deva",dev.echopilot.core.Action.SETTINGS),
                Triple("mr","mr-Deva",dev.echopilot.core.Find(dev.echopilot.core.Query())))) {
                val audio = context.assets.open("$file.f32").use { it.readBytes() }
                check(audio.isNotEmpty() && audio.size % 4 == 0) { "Invalid audio fixture $file" }
                val samples = FloatArray(audio.size / 4)
                java.nio.ByteBuffer.wrap(audio).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                    .asFloatBuffer().get(samples)
                val transcript = TinySpeech.transcribe(targetContext, lang, samples)
                val command = dev.echopilot.core.parse(transcript)
                step("TinyASR $lang → $transcript → $command") {
                    check(command == expected) { "$lang decoded '$transcript' as $command, expected $expected" }
                }
            }
            // Only speech fixtures above measure a transcription. Silence checks the other
            // decoder paths without implying any spoken-language accuracy.
            for (lang in listOf("ur", "ru", "uk")) {
                val result = TinySpeech.transcribe(targetContext, lang, FloatArray(16000))
                step("TinyASR $lang silence") {
                    check(result.isBlank()) { "$lang produced '$result' for silence" }
                }
            }
            val bitmap=android.graphics.Bitmap.createBitmap(1100,240,android.graphics.Bitmap.Config.ARGB_8888)
            val canvas=android.graphics.Canvas(bitmap)
            canvas.drawColor(android.graphics.Color.WHITE)
            canvas.drawText("Campus meeting in Pune",45f,150f,android.graphics.Paint(1).apply { textSize=64f })
            val text=java.util.concurrent.CompletableFuture<String?>()
            runOnMainSync { LocalReader.recognize(bitmap) { text.complete(it) } }
            val recognized=text.get(150,java.util.concurrent.TimeUnit.SECONDS)
            step("bundled OCR → $recognized") { check(recognized?.contains("Pune",true)==true) { "OCR result $recognized" } }
            finish(Activity.RESULT_OK,Bundle().apply { putString("stream","PASS: ${passed.size} device checks\n") })
        } catch (t: Throwable) {
            prefs.edit().putString("routine",previous).commit()
            finish(Activity.RESULT_CANCELED,Bundle().apply { putString("stream","FAIL after ${passed.size}: ${t.stackTraceToString()}") })
        }
    }
}
