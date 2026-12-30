package dev.echopilot

import android.app.AlertDialog
import android.content.DialogInterface
import android.view.*
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.*
import dev.echopilot.core.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31,35])
class ReaderTest {
    private fun nodes(v: View): List<View> = listOf(v) + if(v is ViewGroup)
        (0 until v.childCount).flatMap { nodes(v.getChildAt(it)) } else emptyList()
    private fun ReaderActivity.btn(text:String) = nodes(window.decorView).filterIsInstance<Button>().single { it.text.toString()==text }
    private fun ReaderActivity.found(text:String) = nodes(window.decorView).filterIsInstance<TextView>().any { text in it.text }
    private fun ReaderActivity.paste(value:String) {
        btn("Paste text").performClick()
        val dialog = ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
        nodes(dialog.window!!.decorView).filterIsInstance<EditText>().single().setText(value)
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
    @Test fun namedRoutineMovesToFreshText() {
        val host = Robolectric.buildActivity(ReaderActivity::class.java).setup()
        with(host.get()) {
            paste("Green ₹260\nRed ₹450")
            submit("cheapest");assertTrue(found("Cheapest\nGreen"))
            submit("save as my comparison")
            paste("Red ₹210\nGreen ₹540")
            submit("run my comparison");assertTrue(found("Cheapest\nRed"))
            submit("forget my comparison");assertTrue(found("Routine removed"))
        }
        host.pause().stop().destroy()
    }
    @Test fun sensitiveTextClearsPreviousSelection() {
        val host=Robolectric.buildActivity(ReaderActivity::class.java).setup()
        with(host.get()) {
            submit("cheapest")
            paste("Your OTP is 123456")
            assertFalse(found("123456"))
            submit("open it")
            assertTrue(found("No unique match"))
        }
        host.pause().stop().destroy()
    }
    @Test fun savedRuleHasNoRawData() {
        val host=Robolectric.buildActivity(ReaderActivity::class.java).setup()
        with(host.get()) {
            submit("highest rated")
            submit("save as good")
            assertEquals("RATING/1440",getSharedPreferences("screen-rules",0).getString("good",null))
        }
        host.pause().stop().destroy()
    }
    @Suppress("DEPRECATION")
    private fun control(label:String)=AccessibilityNodeInfo.obtain().apply {
        packageName="sample.reader"
        isEnabled=true; isVisibleToUser=true; isClickable=true
        text=label
        org.robolectric.Shadows.shadowOf(this).setOnPerformActionListener { _,_ -> true }
    }
    @Test fun appSwitchAndPasswordsFailClosed() {
        val node=control("Photos")
        assertNull(LiveTree.read(node,"different"))
        node.isPassword=true
        assertNull(LiveTree.read(node,"sample.reader"))
    }
    @Test fun staleWindowCannotTap() {
        val first=LiveTree.read(control("Library"),"sample.reader")!!
        val next=LiveTree.read(control("Home"),"sample.reader")!!
        val tap=RemoteOp.Open(first.page.rows.single())
        assertTrue(first.perform(first.page,tap))
        assertFalse(next.perform(first.page,tap))
    }
    @Test fun neverSubmitOrBuy() {
        for(label in listOf("Send","Buy now ₹490","Delete","Pay","Install","Submit")) {
            val tree=LiveTree.read(control(label),"sample.reader")!!
            assertFalse(tree.perform(tree.page,RemoteOp.Open(tree.page.rows.single())))
        }
    }
    @Test fun emptyFieldOnly() {
        val node=control("").apply { isEditable=true; isFocused=true }
        val tree=LiveTree.read(node,"sample.reader")!!
        assertTrue(tree.perform(tree.page,RemoteOp.Type("robotics")))
        assertFalse(tree.perform(tree.page,RemoteOp.Type("password")))
        node.text="existing"
        assertFalse(tree.perform(tree.page,RemoteOp.Type("replacement")))
    }
    @Test fun activeSelectedResult() {
        val tree=LiveTree.read(control("Rail ticket ₹485"),"sample.reader")!!
        val row=Rule(Sort.PRICE).choose(tree.page)!!
        assertTrue(tree.perform(tree.page,RemoteOp.Open(row)))
    }
}
