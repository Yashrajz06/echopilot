package dev.echopilot

import android.view.accessibility.AccessibilityNodeInfo
import dev.echopilot.core.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

/** Simulated control trees exercise the service without granting accessibility on a device. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class NavigationTest {
    private val service by lazy { Robolectric.buildService(Navigator::class.java).create().get() }
    private fun node(label: String) = AccessibilityNodeInfo.obtain().apply {
        packageName = "com.android.settings"
        text = label
        isClickable = true
        isEnabled = true
        isVisibleToUser = true
        shadowOf(this).setOnPerformActionListener { _,_ -> true }
    }
    private fun runAction(root: AccessibilityNodeInfo, phrase: String): String {
        ReflectionHelpers.setField(service,"originalWindow",root.windowId)
        return ReflectionHelpers.callInstanceMethod(service,"execute",
            ClassParameter.from(AccessibilityNodeInfo::class.java,root),
            ClassParameter.from(Command::class.java,parse(phrase)))
    }
    @Test fun opensVisiblePage() {
        val root = node("Battery")
        assertEquals("Done",runAction(root,"tap battery"))
        assertEquals(listOf(AccessibilityNodeInfo.ACTION_CLICK),shadowOf(root).performedActions)
    }
    @Test fun declinesToggle() {
        val root = node("Display").apply { isCheckable = true }
        assertNotEquals("Done",runAction(root,"tap display"))
        assertTrue(shadowOf(root).performedActions.isEmpty())
    }
    @Test fun skipsPasswordWindow() {
        val root = node("Battery").apply { isPassword = true }
        assertNotEquals("Done",runAction(root,"tap battery"))
        assertTrue(shadowOf(root).performedActions.isEmpty())
    }
    @Test fun visibleSummaryDoesNotTap() {
        val root = node("Display")
        assertEquals("Visible pages • display",runAction(root,"what can I open"))
        assertTrue(shadowOf(root).performedActions.isEmpty())
    }
    @Test fun scrollsForward() {
        val root = node("List").apply {
            isScrollable = true
            addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
        }
        assertEquals("Done",runAction(root,"scroll down"))
        assertEquals(listOf(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD),shadowOf(root).performedActions)
    }
}
