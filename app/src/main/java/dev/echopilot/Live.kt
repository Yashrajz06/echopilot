package dev.echopilot

import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import dev.echopilot.core.*

sealed interface RemoteOp {
    data class Open(val row: Line): RemoteOp
    data class Type(val text: String): RemoteOp
    data class Move(val action: Action): RemoteOp
}

private val risky = Regex("""(?i)\b(buy|delete|remove|pay|order|subscribe|install|send|transfer|confirm|allow|grant|submit|call|checkout|book|sign|enable|disable|cancel|reset|share|purchase|accept|agree|approve)\b""")
fun navigable(row: Line): Boolean = row.target!=null && !risky.containsMatchIn(row.text) &&
    (safePageName(row.text) || Rule(Sort.PRICE).choose(Page(listOf(row))) != null)

/** Node objects are used only for one read or action. Only Page survives showing the dialog. */
class LiveTree private constructor(val page: Page,private val nodes: List<AccessibilityNodeInfo>) {
    fun perform(expected: Page, operation: RemoteOp): Boolean {
        if (page != expected) return false
        return when(operation) {
            is RemoteOp.Open -> {
                val line = page.match(operation.row.text) ?: return false
                if(line!=operation.row || !navigable(line)) return false
                val n = nodes[line.target!!]
                n.isClickable && !n.isCheckable && n.isEnabled && !n.isEditable && n.isVisibleToUser &&
                    n.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            is RemoteOp.Type -> {
                val n = nodes[page.input ?: return false]
                val s = operation.text
                if (s.isBlank() || s.length>160 || restricted(s) || s.any { it.isISOControl() }) return false
                n.isFocused && n.isEditable && !n.isPassword && n.isEnabled && n.isVisibleToUser &&
                    (n.text.isNullOrBlank() || n.isShowingHintText) &&
                    n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,s)
                    })
            }
            is RemoteOp.Move -> {
                val key = when(operation.action) {
                    Action.UP -> AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                    Action.DOWN -> AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                    else -> return false
                }
                nodes.singleOrNull { it.isVisibleToUser && it.isEnabled && it.isScrollable &&
                    it.actionList.any { a -> a.id==key } }?.performAction(key)==true
            }
        }
    }

    companion object {
        fun read(root: AccessibilityNodeInfo, pkg: String): LiveTree? {
            if(!controlledApp(pkg)) return null
            val nodes = mutableListOf<AccessibilityNodeInfo>()
            val groups = linkedMapOf<Int,MutableList<String>>()
            val fields = mutableListOf<Int>()
            var letters = 0
            fun visit(n: AccessibilityNodeInfo, owner: Int?, depth: Int): Boolean {
                if(n.packageName?.toString()!=pkg || n.windowId!=root.windowId || n.isPassword ||
                    depth>40 || nodes.size>=400 || n.childCount > 400) return false
                val id = nodes.size
                nodes += n
                val visible = n.isVisibleToUser
                val group = when {
                    n.isEditable || n.isCheckable -> null
                    n.isClickable -> if(visible && n.isEnabled) id else null
                    else -> owner
                }
                if(visible && n.isEditable && n.isFocused && n.isEnabled && (n.text.isNullOrBlank() || n.isShowingHintText)) fields += id
                if(visible && !n.isEditable) {
                    val content = (n.text?.takeIf { it.isNotBlank() } ?: n.contentDescription ?: "").toString().trim()
                    letters+=content.length
                    if(letters>12000 || restricted(content)) return false
                    if(content.isNotEmpty()) groups.getOrPut(group ?: -id-1){mutableListOf()}.add(content)
                }
                for (i in 0 until n.childCount) {
                    val c = n.getChild(i) ?: continue
                    if(!visit(c,group,depth+1)) return false
                }
                return true
            }
            if (!visit(root,null,0)) return null
            val page = Page(groups.map { (i,labels) ->
                Line(labels.distinct().joinToString(" • "),i.takeIf { it>=0 })
            },fields.singleOrNull())
            if(restricted(page.source)) return null
            return LiveTree(page,nodes)
        }
    }
}
