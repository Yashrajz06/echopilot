package dev.echopilot

import android.os.Bundle
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import org.robolectric.shadows.ShadowSpeechRecognizer
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31,35])
class ActivityTest {
    private fun tree(v: View): List<View> = listOf(v) + if(v is ViewGroup)
        (0 until v.childCount).flatMap { tree(v.getChildAt(it)) } else emptyList()
    private fun MainActivity.nodes() = tree(window.decorView)
    private fun MainActivity.click(s: String) = nodes().filterIsInstance<Button>().single { it.text.toString() == s }.performClick()
    private fun MainActivity.enter(s: String) {
        nodes().filterIsInstance<EditText>().single().setText(s)
        click("Run")
    }
    private fun MainActivity.contains(s: String) = nodes().filterIsInstance<TextView>().any { it.text.contains(s) }

    @Test fun repriceAndFollowUp() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        with(controller.get()) {
            enter("cheapest before ten am")
            assertTrue(contains("Sahyadri Line • ₹440"))
            click("Save as My bus")
            click("Change fares")
            enter("open it")
            assertTrue(contains("current selection"))
            click("Run My bus")
            assertTrue(contains("Western Express • ₹380"))
            click("Open that one")
            val dialog = ShadowAlertDialog.getLatestAlertDialog()
            assertTrue(dialog.isShowing)
            assertTrue(tree(dialog.window!!.decorView).filterIsInstance<TextView>().any { it.text.contains("Fare  ₹380") })
            dialog.dismiss()
        }
        controller.pause().stop().destroy()
    }
    @Test fun reloadSavedRoutine() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        controller.get().apply { click("Cheapest before 10"); click("Save as My bus") }
        controller.recreate()
        controller.get().apply {
            click("Run My bus"); assertTrue(contains("Sahyadri Line • ₹440"))
            click("Forget"); enter("my bus"); assertTrue(contains("save as my bus” first"))
        }
        controller.pause().stop().destroy()
    }
    @Test fun voiceUnavailableTypingStillWorks() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        with(controller.get()) {
            nodes().single { it.contentDescription == "Speak a command" }.performClick()
            onRequestPermissionsResult(91,arrayOf(android.Manifest.permission.RECORD_AUDIO), intArrayOf(-1))
            assertTrue(contains("Typing still works"))
            enter("summary")
            assertTrue(contains("3 sample buses"))
        }
        controller.pause().stop().destroy()
    }
    // Robolectric 4.14 exposes the local recognizer hook from API 33. API 31 exercises fallback.
    @Config(sdk = [35])
    @Test fun speechCallbackSelectsTrip() {
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        with(controller.get()) {
            shadowOf(application).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
            nodes().single { it.contentDescription == "Speak a command" }.performClick()
            shadowOf(Looper.getMainLooper()).idle()
            val recognizer = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
            assertTrue(recognizer.lastRecognizerIntent.getBooleanExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,false))
            recognizer.triggerOnResults(Bundle().apply {
                putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION,arrayListOf("cheapest before ten am"))
            })
            assertTrue(contains("Sahyadri Line • ₹440"))
        }
        controller.pause().stop().destroy()
    }
    @Config(sdk = [35])
    @Test fun speechErrorThenManualRecovery() {
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        with(controller.get()) {
            shadowOf(application).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
            nodes().single { it.contentDescription == "Speak a command" }.performClick()
            shadowOf(Looper.getMainLooper()).idle()
            shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer()).triggerOnError(SpeechRecognizer.ERROR_NO_MATCH)
            assertTrue(contains("didn’t catch"))
            enter("summary")
            assertTrue(contains("3 sample buses"))
        }
        controller.pause().stop().destroy()
    }
    @Test fun unsupportedSpeechKeepsTextInput() {
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(false)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        with(controller.get()) {
            nodes().single { it.contentDescription == "Speak a command" }.performClick()
            assertTrue(contains("On-device speech unavailable"))
            enter("cheapest")
            assertTrue(contains("Deccan Rider • ₹350"))
        }
        controller.pause().stop().destroy()
    }
    @Test fun settingsIntentFromUi() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        with(controller.get()) {
            click("Phone controls")
            click("Settings")
            assertEquals(Settings.ACTION_SETTINGS, shadowOf(this).nextStartedActivity.action)
        }
        controller.pause().stop().destroy()
    }
    @Test fun unknownActionNeverLaunches() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        with(controller.get()) {
            enter("buy this")
            assertNull(shadowOf(this).nextStartedActivity)
            assertTrue(contains("Try “cheapest before"))
        }
        controller.pause().stop().destroy()
    }

    @Test fun studyAndCommute(){
        val c=Robolectric.buildActivity(MainActivity::class.java).setup()
        with(c.get()){
            enter("I'm studying")
            assertFalse(contains("Camera"))
            assertFalse(contains("Choose an app"))
            enter("Open camera")
            assertTrue(contains("limits launches"))
            enter("normal mode")
            enter("commute mode")
            assertTrue(contains("Sahyadri Line • ₹440"))
            enter("battery status")
            assertTrue(contains("Java heap"))
        }
        c.pause().stop().destroy()
    }
    @Test fun stepsPersistAndUseFreshData(){
        val c=Robolectric.buildActivity(MainActivity::class.java).setup()
        c.get().enter("create routine morning to battery status then cheapest before 10 am")
        c.recreate()
        with(c.get()) {
            enter("run morning")
            assertTrue(contains("Java heap"))
            assertTrue(contains("Sahyadri Line • ₹440"))
            click("Change fares")
            enter("run morning")
            assertTrue(contains("Western Express • ₹380"))
            enter("forget morning")
            assertTrue(contains("Routine removed"))
        }
        c.pause().stop().destroy()
    }

    @Test fun languageUpdatesOnResume() {
        val c=Robolectric.buildActivity(MainActivity::class.java).setup()
        c.pause()
        c.get().getSharedPreferences("speech",0).edit().putString("lang","mr-Deva").commit()
        c.resume()
        assertTrue(c.get().contains("मराठी"))
        c.pause().stop().destroy()
    }
}
