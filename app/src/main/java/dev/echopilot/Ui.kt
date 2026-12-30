package dev.echopilot

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import kotlin.math.roundToInt

const val ink = "#182039"
const val muted = "#59647B"
const val violet = "#5146D9"
const val lilac = "#EAE8FF"
const val mint = "#76F1CB"
const val white = "#FFFFFF"
const val paper = "#F5F6FA"
const val full = ViewGroup.LayoutParams.MATCH_PARENT
const val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
fun Context.dp(n: Int) = (resources.displayMetrics.density * n).roundToInt()
fun Context.round(hex: String,r: Int = 16,border: String? = null) = GradientDrawable().apply {
    setColor(Color.parseColor(hex))
    cornerRadius = dp(r).toFloat()
    if (border != null) setStroke(dp(1),Color.parseColor(border))
}
fun View.pad(x: Int,y: Int = x) = setPadding(context.dp(x),context.dp(y),context.dp(x),context.dp(y))
fun Context.stack(horizontal: Boolean = false) = LinearLayout(this).apply {
    orientation = if(horizontal) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
    gravity = Gravity.CENTER_VERTICAL
    isBaselineAligned = false
}
fun LinearLayout.put(child: View,w: Int=full,h: Int=wrap,weight: Float=0f,top: Int=0,left: Int=0) {
    addView(child,LinearLayout.LayoutParams(if(w<0) w else context.dp(w),if(h<0) h else context.dp(h),weight).apply {
        topMargin = context.dp(top); leftMargin = context.dp(left)
    })
}
fun Context.label(s: String,size: Int=15,color: String=ink,bold: Boolean=false) = TextView(this).apply {
    text = s; textSize = size.toFloat(); setTextColor(Color.parseColor(color))
    if(bold) typeface = Typeface.create("sans-serif-medium",Typeface.NORMAL)
    includeFontPadding = false
    gravity = Gravity.CENTER_VERTICAL
}
fun Context.button(s: String,bg: String=lilac,fg: String=violet,action: () -> Unit) = Button(this).apply {
    text = s; isAllCaps = false; textSize = 14f; setTextColor(Color.parseColor(fg))
    typeface = Typeface.create("sans-serif-medium",Typeface.NORMAL)
    stateListAnimator = null; background = android.graphics.drawable.RippleDrawable(
        android.content.res.ColorStateList.valueOf(0x334A41D3),round(bg,14),null)
    minimumWidth = 0; minWidth = 0; minimumHeight = dp(48); minHeight = dp(48); pad(10,8)
    setOnClickListener { action() }
}
fun VoiceActivity.entry() = stack(true).apply {
    background = round(white,14,"#DDE1EC")
    val field = EditText(context).apply {
        hint = "Type a command"; setHintTextColor(Color.parseColor(muted)); textSize = 16f
        setTextColor(Color.parseColor(ink)); isSingleLine = true; background = null; pad(12,10)
        imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }
    fun send() {
        val command = field.text.toString().trim()
        if(command.isBlank()) { status("Type a command or tap the microphone."); return }
        cancel()
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(field.windowToken,0)
        field.text.clear(); field.clearFocus(); submit(command)
    }
    field.setOnEditorActionListener { _,action,event ->
        if(action == EditorInfo.IME_ACTION_GO || (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)) {
            send(); true
        } else false
    }
    put(field,0,wrap,1f)
    put(button("Run",violet,white){send()},64)
}
