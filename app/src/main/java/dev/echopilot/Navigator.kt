package dev.echopilot

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Intent
import android.graphics.PixelFormat
import android.os.*
import android.view.*
import android.view.accessibility.*
import android.widget.*
import dev.echopilot.core.*

/** Same-process, user-started remote. No broadcasts and no persistent screen state. */
class Navigator : AccessibilityService() {
    companion object {
        private var connection = java.lang.ref.WeakReference<Navigator>(null)
        val current: Navigator? get() = connection.get()
        private const val SETTINGS = "com.android.settings"
    }
    private val main = Handler(Looper.getMainLooper())
    private var armed = false
    private var inPanel = false
    private var bubble: View? = null
    private var originalWindow = -1
    private val manager get() = getSystemService(WindowManager::class.java)
    override fun onServiceConnected() { connection = java.lang.ref.WeakReference(this) }

    private var target = SETTINGS
    var snapshot: Page? = null
        private set
    private var pending: RemoteOp? = null

    fun arm(pkg: String = SETTINGS): Boolean {
        if (pkg != SETTINGS && !controlledApp(pkg)) return false
        stopRemote()
        target = pkg
        armed = true
        main.postDelayed({ stopRemote() }, 300000)
        return true
    }
    fun stopRemote() {
        main.removeCallbacksAndMessages(null)
        snapshot = null
        pending = null
        armed = false
        inPanel = false
        originalWindow = -1
        hide()
    }
    override fun onInterrupt() { stopRemote() }
    override fun onUnbind(intent: Intent?): Boolean {
        stopRemote(); connection.clear()
        return super.onUnbind(intent)
    }
    override fun onDestroy() { stopRemote(); if (current === this) connection.clear(); super.onDestroy() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!armed || inPanel || event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (event.packageName?.toString() == target) show() else hide()
    }
    private fun hide() {
        bubble?.let { runCatching { manager.removeView(it) } }
        bubble = null
    }
    private fun show() {
        if (!armed || bubble != null || inPanel) return
        val chip = button("Pilot",violet,white) {
            val root = rootInActiveWindow
            if(root?.packageName?.toString() != target || getSystemService(KeyguardManager::class.java).isKeyguardLocked) {
                stopRemote(); return@button
            }
            if(target!=SETTINGS) {
                snapshot = LiveTree.read(root,target)?.page
                if(snapshot == null) {
                    Toast.makeText(this,"Unavailable on private, mixed or oversized screens.",Toast.LENGTH_LONG).show()
                    return@button
                }
            }
            originalWindow = root.windowId
            inPanel = true
            hide()
            runCatching {
                val dialog = if(target==SETTINGS) Intent(this,PanelActivity::class.java)
                    else Intent(this,ReaderActivity::class.java).putExtra("live",true)
                startActivity(dialog.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            }.onFailure { stopRemote() }
        }
        val params = WindowManager.LayoutParams(wrap,wrap, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = dp(8)
        }
        runCatching { manager.addView(chip,params); bubble = chip }.onFailure { stopRemote() }
    }

    // The dialog temporarily takes focus. Wait for the original window and discard stale work.
    fun returnFromReader(page: Page, op: RemoteOp?) {
        if (!armed || !inPanel || snapshot !== page) return
        pending = op
        resumeWith(null)
    }
    fun resumeWith(cmd: Command?) {
        if (!armed || !inPanel) return
        fun retry(attempt: Int) {
            if (!armed || !inPanel) return
            val root = rootInActiveWindow
            if(root == null || root.packageName?.toString() == packageName) {
                if(attempt < 8) main.postDelayed({ retry(attempt+1) },100) else stopRemote()
                return
            }
            inPanel = false
            if(root.packageName?.toString() != target || root.windowId != originalWindow ||
                getSystemService(KeyguardManager::class.java).isKeyguardLocked) {
                stopRemote()
                Toast.makeText(this,"Screen changed. Reopen the app from EchoPilot.",Toast.LENGTH_SHORT).show()
                return
            }
            val request = pending
            val expected = snapshot
            pending = null
            snapshot = null
            if (target==SETTINGS && cmd!=null) Toast.makeText(this,execute(root,cmd),Toast.LENGTH_LONG).show()
            if (target!=SETTINGS && request!=null && expected!=null) {
                val tree = LiveTree.read(root,target)
                val done = tree!=null && tree.page==expected && if(request==RemoteOp.Move(Action.BACK))
                    performGlobalAction(GLOBAL_ACTION_BACK) else tree.perform(expected,request)
                Toast.makeText(this,if(done) "Done" else "No action. Screen changed or control unavailable.",Toast.LENGTH_LONG).show()
            }
            show()
        }
        main.postDelayed({ retry(0) },200)
    }

    private fun execute(root: AccessibilityNodeInfo, cmd: Command): String {
        val queue = java.util.ArrayDeque<AccessibilityNodeInfo>()
        val visible = mutableListOf<AccessibilityNodeInfo>()
        queue.add(root)
        var count = 0
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            count++
            if(node.packageName?.toString() != SETTINGS || node.isPassword) return "Unavailable on this screen."
            if(node.isVisibleToUser && node.isEnabled) visible += node
            if (count + queue.size + node.childCount > 300) return "Too many controls. Try a simpler page."
            for(i in 0 until node.childCount) node.getChild(i)?.let { queue.add(it) }
        }
        if (cmd == Action.SUMMARY) {
            return Navigation.summary(visible.map { it.text?.toString().orEmpty() })
        }
        val success = when(cmd) {
            Action.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            Action.DOWN,Action.UP -> {
                val action = if(cmd == Action.DOWN) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                visible.filter { it.isScrollable && it.actionList.any { a -> a.id == action } }
                    .singleOrNull()?.performAction(action) == true
            }
            is Tap -> {
                val index = Navigation.target(SETTINGS,false,visible.map { it.text?.toString().orEmpty() },cmd)
                    ?: return "No unique supported label. Scroll or try another page."
                var n = visible[index]
                var depth = 0
                while (!n.isClickable && depth++ < 3) n = n.parent ?: return "Page unavailable."
                n.isClickable && !n.isCheckable && n.isEnabled && n.isVisibleToUser && n.packageName?.toString() == SETTINGS &&
                    n.windowId == originalWindow && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            else -> false
        }
        return if(success) "Done" else "No single available action."
    }
}

class PanelActivity : VoiceActivity() {
    private lateinit var message: TextView
    private var completed = false
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val box = stack().apply { pad(18) }
        message = label("Try “tap battery” or “scroll down”.",15,muted)
        box.put(label("Settings remote",20,ink,true))
        box.put(languageButton(),top=6)
        box.put(message,top=10)
        box.put(button("Speak a command",violet,white){listen()},top=12)
        box.put(entry(),top=8)
        box.put(stack(true).apply {
            listOf("Up" to "scroll up","Down" to "scroll down","Back" to "go back").forEach { (title,text) ->
                put(button(title){submit(text)},0,wrap,1f,left=3)
            }
        },top=8)
        box.put(button("What can I open?"){submit("summary")},top=8)
        box.put(button("Stop remote",paper,muted) { completed=true; Navigator.current?.stopRemote(); finish() },top=8)
        setContentView(box)
        window.setLayout((resources.displayMetrics.widthPixels * .92).toInt(),wrap)
    }
    override fun status(message: String) { this.message.text = message }
    override fun submit(raw: String) {
        if(gesture(raw)) return
        val cmd = parse(raw)
        if (cmd !in listOf<Command>(Action.BACK,Action.UP,Action.DOWN,Action.SUMMARY) && !(cmd is Tap && cmd.label in Navigation.pages)) {
            status("Use scroll, back or tap a supported Settings page.")
            return
        }
        if(completed) return
        completed = true
        Navigator.current?.resumeWith(cmd)
        finish()
    }
    override fun onDestroy() {
        if(!completed && !isChangingConfigurations) Navigator.current?.resumeWith(null)
        super.onDestroy()
    }
}
