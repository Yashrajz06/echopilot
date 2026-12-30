package dev.echopilot

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputFilter
import android.view.*
import android.widget.*
import dev.echopilot.core.*
import java.util.Locale

class ReaderActivity : VoiceActivity() {
    private val rules by lazy { getSharedPreferences("screen-rules",MODE_PRIVATE) }
    private var live = false
    private var done = false
    private var audio = false
    private var ticket = 0
    private lateinit var reading: Reading
    private lateinit var message: TextView
    private lateinit var contextText: TextView
    private lateinit var saved: LinearLayout
    private lateinit var actions: LinearLayout
    private lateinit var scroll: ScrollView
    private val namePattern = Regex("[a-z][a-z0-9 ]{0,29}")
    private val sample = """Campus bulletin
The robotics workshop will take place in Pune on Saturday at 10 am.
Registration closes on Thursday. The venue is Seminar Hall B.
Student tickets ₹350 • 4.2 stars
Weekend pass ₹550 • 4.8 stars
Visitor tickets ₹250 • 3.9 stars"""

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        live = intent.getBooleanExtra("live",false)
        val page = if (live) Navigator.current?.snapshot else Page.from(sample)
        if(page==null) { finish(); return }
        reading = Reading(page)
        val container = stack().apply { pad(16); isFocusableInTouchMode=true }
        scroll = ScrollView(this).apply {
            addView(container)
            setOnApplyWindowInsetsListener { v,i ->
                val edges = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(edges.left,edges.top,edges.right,edges.bottom); i
            }
        }
        @Suppress("DEPRECATION")
        window.setDecorFitsSystemWindows(false)
        setContentView(scroll)
        message = label(if(live) "Ask about the visible text." else "Where is the robotics workshop?",18,white,true)
        message.accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
        contextText = label(page.source.ifBlank { "No text exposed. Try importing a screenshot." },15,ink)
        contextText.isSaveEnabled=false
        saved=stack()
        actions=stack()
        with(container) {
            put(stack(true).apply {
                put(button("‹  Back",white,ink){leave(null)},wrap)
                put(label("Screen AI",22,ink,true),0,wrap,1f,left=12)
                put(button("Audio off",white,ink){}.apply {
                    setOnClickListener {
                        audio=!audio
                        text=if(audio) "Audio on" else "Audio off"
                        if(audio) speak(message.text.toString()) else silence()
                    }
                },wrap)
            })
            put(stack().apply {
                pad(15); background=round(ink,22)
                put(label(if(live) "LIVE SNAPSHOT   •   LOCAL" else "ON DEVICE   •   DISTILBERT",11,mint,true))
                put(message,top=10)
                put(languageButton(),top=8)
                put(entry(),top=14)
                put(button("Speak a question",mint,ink){listen()},top=10)
            },top=12)
            put(actions,top=10)
            if(live) {
                put(stack(true).apply {
                    listOf("Up" to "scroll up","Down" to "scroll down","Go back" to "go back").forEach { (t,c) ->
                        put(button(t){submit(c)},0,wrap,1f,left=3)
                    }
                },top=8)
                put(label("Try “tap Library” or “type hello” in a focused empty field. Review each action before it runs.",13,muted),top=9)
            } else {
                put(stack(true).apply {
                    put(button("Paste text",violet,white){paste()},0,wrap,1f)
                    put(button("Pick screenshot",violet,white){pickImage()},0,wrap,1f,left=8)
                },top=5)
            }
            put(stack(true).apply {
                put(button("Summary"){submit("summary")},0,wrap,1f)
                put(button("Cheapest"){submit("cheapest")},0,wrap,1f,left=5)
                put(button("Top rated"){submit("highest rated")},0,wrap,1f,left=5)
            },top=9)
            put(stack().apply {
                pad(15); background=round(white)
                put(label(if(live) "Visible text" else "Source text",16,violet,true))
                put(contextText,top=8)
            },top=12)
            put(label("Saved routines",18,ink,true),top=18)
            put(saved,top=8)
            put(label("English questions return a possible quote from the source. Verify the answer. Comparisons need one ₹ price per row.",13,muted),top=12)
            if(live) put(button("Stop remote",white,ink) {
                done=true; Navigator.current?.stopRemote(); finish()
            },top=10)
        }
        refresh()
    }

    private fun paste() {
        val field = EditText(this).apply {
            hint="Paste your text here"; minLines=4; maxLines=8; isSaveEnabled=false
            filters=arrayOf(InputFilter.LengthFilter(12000)); importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO
        }
        AlertDialog.Builder(this).setTitle("Read local text").setView(field)
            .setNegativeButton("Cancel",null).setPositiveButton("Use text") { _,_ -> replace(field.text.toString()) }.show()
    }
    private fun replace(content: String?) {
        cancel(); ticket++
        val valid = !content.isNullOrBlank() && !restricted(content)
        reading=Reading(Page.from(if(valid) content!! else ""))
        contextText.text=reading.page.source
        refresh()
        status(when { valid -> "Text ready. Ask a question or run a saved routine."
            content.isNullOrBlank() -> "No readable text. Try another image or paste text."
            else -> "This may contain private credentials. Choose another source." })
    }
    @Suppress("DEPRECATION")
    private fun pickImage() {
        runCatching { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type="image/*"; addCategory(Intent.CATEGORY_OPENABLE)
        },20) }.onFailure { status("No image picker. Try paste instead.") }
    }
    @Deprecated("Platform document result")
    override fun onActivityResult(code: Int,result: Int,data: Intent?) {
        super.onActivityResult(code,result,data)
        if(live || code!=20 || result!=RESULT_OK) return
        val uri = data?.data ?: return
        replace(null)
        val job=ticket
        status("Reading image on this device…")
        LocalReader.worker.execute {
            val bmp=runCatching { LocalReader.decode(applicationContext,uri) }.getOrNull()
            runOnUiThread {
                if(job!=ticket || isFinishing || isDestroyed) return@runOnUiThread
                if(bmp==null) replace(null) else runCatching {
                    LocalReader.recognize(bmp) { if(job==ticket && !isDestroyed && !isFinishing) replace(it) }
                }.onFailure { replace(null) }
            }
        }
    }
    override fun status(message: String) { this.message.text=message; scroll.post { scroll.scrollTo(0,0) } }
    private fun report(text: String) { status(text); if(audio) speak(text); refresh() }

    private fun refresh() {
        actions.removeAllViews()
        if(reading.selection!=null) actions.put(button(if(live) "Open that one" else "Show selected row",violet,white){submit("open that one")})
        if(reading.lastRule!=null) actions.put(button("Save this routine") {
            val field = EditText(this).apply { hint="E.g. morning deals";isSingleLine=true }
            AlertDialog.Builder(this).setTitle("Name the rule").setView(field)
                .setPositiveButton("Save"){_,_->save(field.text.toString().trim().lowercase(Locale.ROOT))}
                .setNegativeButton("Cancel",null).show()
        },top=6)
        saved.removeAllViews()
        if(rules.all.isEmpty()) saved.put(label("After a comparison or summary, say “save as deals”. Later say “run deals”.",14,muted))
        for ((name,value) in rules.all.toSortedMap()) {
            val rule=Rule.decode(value as? String) ?: continue
            saved.put(stack(true).apply {
                put(button("$name · ${rule.label()}"){submit("run $name")},0,wrap,1f)
                put(button("Forget",white,muted){submit("forget $name")},wrap,left=5)
            },top=5)
        }
    }
    private fun save(name: String) {
        val rule=reading.lastRule ?: return status("Run a comparison or summary first.")
        if(!namePattern.matches(name) || restricted(name)) return status("Use a short name with letters, spaces and numbers.")
        if(rules.contains(name)) return status("That name is taken. Forget it first or use another name.")
        rules.edit().putString(name,rule.encode()).apply()
        report("Saved “$name”. Say “run $name” on another page.")
    }

    override fun submit(raw: String) {
        if(gesture(raw)) return
        cancel(); ticket++
        val s=raw.trim().lowercase(Locale.ROOT).trimEnd('?','!','.')
        val cmd=parse(raw)
        when {
            !live && (cmd==Action.UP || cmd==Action.DOWN) -> scroll.pageScroll(if(cmd==Action.DOWN) View.FOCUS_DOWN else View.FOCUS_UP)
            live && cmd in listOf<Command>(Action.UP,Action.DOWN,Action.BACK) -> leave(RemoteOp.Move(cmd as Action))
            live && s.startsWith("type ") -> {
                val value=raw.trim().drop(5).trim()
                if(reading.page.input==null || value.length !in 1..160 || restricted(value)) return status("Focus an empty, non-private field first.")
                confirm("Fill the empty field with “$value”? Nothing will be sent.",RemoteOp.Type(value))
            }
            live && cmd is Tap -> open(reading.page.match(cmd.label))
            cmd==Action.OPEN -> open(reading.selection)
            s.startsWith("save as ") -> save(s.removePrefix("save as "))
            s.startsWith("forget ") -> {
                val name=s.removePrefix("forget ")
                if(!rules.contains(name)) return status("Unknown routine.")
                rules.edit().remove(name).apply(); report("Routine removed.")
            }
            s.startsWith("run ") -> {
                val rule=Rule.decode(rules.getString(s.removePrefix("run "),null)) ?: return status("Unknown routine.")
                report(reading.run(rule))
            }
            else -> {
                val rule=Rule.parseRequest(raw)
                if(rule!=null) return report(reading.run(rule))
                if(reading.page.source.isBlank()) return status("No readable text. Try a different source.")
                val job=ticket
                reading.selectAnswer(null); refresh()
                status("Finding a passage on this device…")
                val source=reading.page.source
                LocalReader.worker.execute {
                    val value=runCatching { LocalReader.answer(applicationContext,raw,source) }
                    runOnUiThread {
                        if(job!=ticket || isDestroyed || isFinishing) return@runOnUiThread
                        val quote=value.getOrNull()
                        reading.selectAnswer(quote)
                        report(when {
                            value.isFailure -> "Model unavailable. Summary and price comparison still work."
                            quote==null -> "I couldn’t locate a clear answer."
                            else -> "Possible answer • “$quote”"
                        })
                    }
                }
            }
        }
    }
    private fun open(row: Line?) {
        if(row==null) return status("No unique match. Select a result first.")
        if(!live || !navigable(row)) {
            AlertDialog.Builder(this).setTitle(if(live) "Read-only result" else "Selected row")
                .setMessage(row.text).setPositiveButton("Done",null).show()
        } else confirm("Open this visible item?\n\n${row.text}", RemoteOp.Open(row))
    }
    private fun confirm(prompt: String,op: RemoteOp) {
        AlertDialog.Builder(this).setMessage(prompt).setNegativeButton("Cancel",null)
            .setPositiveButton("Confirm"){_,_->leave(op)}.show()
    }
    private fun leave(op: RemoteOp?) {
        if(live && !done) Navigator.current?.returnFromReader(reading.page,op)
        done=true; finish()
    }
    override fun onDestroy() {
        ticket++
        if(live && !done && !isChangingConfigurations && ::reading.isInitialized)
            Navigator.current?.returnFromReader(reading.page,null)
        super.onDestroy()
    }
}
