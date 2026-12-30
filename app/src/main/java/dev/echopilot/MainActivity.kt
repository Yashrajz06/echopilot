package dev.echopilot

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.view.*
import android.widget.*
import dev.echopilot.core.*

class MainActivity : VoiceActivity() {
    private val preferences by lazy { getSharedPreferences("pilot",MODE_PRIVATE) }
    private lateinit var board: Board
    private lateinit var answer: TextView
    private lateinit var last: TextView
    private lateinit var body: LinearLayout
    private lateinit var tabs: LinearLayout
    private lateinit var scroll: ScrollView
    private var phone = false
    private val sequences by lazy { getSharedPreferences("sequences",MODE_PRIVATE) }
    private var scene=Scene.NORMAL
    private var changed = false
    private var audio = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        scene=Scene.entries.getOrNull(state?.getInt("scene") ?: 0) ?: Scene.NORMAL
        changed = state?.getBoolean("changed") ?: false
        phone = state?.getBoolean("phone") ?: false
        board = Board(sampleTrips(changed),preferences.getString("routine",null))
        val page = stack().apply { gravity = Gravity.TOP; pad(16,12); isFocusableInTouchMode = true }
        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(page,FrameLayout.LayoutParams(full,wrap))
            setOnApplyWindowInsetsListener { v,i ->
                val inset = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(inset.left,inset.top,inset.right,inset.bottom)
                i
            }
        }
        @Suppress("DEPRECATION")
        window.setDecorFitsSystemWindows(false)
        setContentView(scroll)
        val sound = button("Audio off",white,ink) {}
        sound.contentDescription = "Toggle spoken replies"
        sound.setOnClickListener {
            audio = !audio
            sound.text = if(audio) "Audio on" else "Audio off"
            if(audio) speak("Spoken replies enabled.") else silence()
        }
        page.put(stack(true).apply {
            put(ImageView(context).apply { setImageResource(R.drawable.mark) },34,34)
            put(label("EchoPilot",23,ink,true),0,wrap,1f,left=9)
            put(sound,wrap)
        })
        last = label(getString(R.string.on_device),11,mint,true).apply { letterSpacing = .13f; maxLines = 2 }
        answer = label(if(phone) "Say “open settings”." else "Try “cheapest bus before 10 am”.",18,white,true).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        page.put(stack().apply {
            background = round(ink,23); pad(14)
            put(stack(true).apply {
                put(stack().apply { put(last); put(answer,top=7) },0,wrap,1f)
                put(ImageButton(context).apply {
                    setImageResource(R.drawable.mic); background = round(mint,30)
                    contentDescription = "Speak a command"; setOnClickListener { listen() }
                },56,56,left=10)
            })
            put(entry(),top=14)
        },top=12)
        tabs = stack(true).apply { background = round("#E6E9F1"); pad(3) }
        body = stack()
        page.put(stack(true).apply {
            put(button("Screen AI",violet,white){submit("screen ai")},0,wrap,1f)
            put(languageButton(),0,wrap,1f,left=7)
        },top=11)
        page.put(tabs,top=11); page.put(body,top=14)
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("scene",scene.ordinal)
        outState.putBoolean("phone",phone); outState.putBoolean("changed",changed)
        super.onSaveInstanceState(outState)
    }
    override fun onResume() {
        super.onResume()
        if (::body.isInitialized && phone) render()
    }
    override fun status(message: String) { answer.text = message }
    private fun reply(message: String) { status(message); if(audio) speak(message) }
    private fun launch(intent: Intent) {
        runCatching { startActivity(intent) }.onFailure { status("No compatible app found on this phone.") }
    }
    override fun submit(raw: String) {
        cancel()
        last.text = raw.take(80)
        if(gesture(raw)) return
        val normalized=canonical(raw)
        val key=normalized.lowercase().replace(", then "," then ")
        if(shortcut(key)) return
        if(normalized.lowercase() in setOf("screen ai","open screen ai","screen reader")) {
            launch(Intent(this,ReaderActivity::class.java));return
        }
        val cmd = parse(raw)
        if(scene==Scene.STUDY && (cmd==Action.CAMERA || cmd==Action.UNKNOWN && normalized.startsWith("open ",true))) {
            status("Study mode limits launches. Say “normal mode” to leave.");return
        }
        when(cmd) {
            Action.CAMERA -> { status("Camera"); launch(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
            Action.CALCULATOR -> { status("Calculator"); launch(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN,Intent.CATEGORY_APP_CALCULATOR)) }
            Action.SETTINGS -> {
                phone = true
                val active = Navigator.current?.arm() == true
                status(if (active) "Look for the Pilot button in Settings." else "Settings opened. The optional remote is off.")
                launch(Intent(Settings.ACTION_SETTINGS))
            }
            Action.HOME -> launch(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
            Action.BACK -> if(phone) { phone = false; status("Back to trips.") } else moveTaskToBack(true)
            Action.DOWN,Action.UP -> {
                scroll.post { scroll.pageScroll(if(cmd == Action.DOWN) View.FOCUS_DOWN else View.FOCUS_UP) }
                status(if(cmd == Action.DOWN) "Scrolled down." else "Scrolled up.")
                return
            }
            is Tap -> { phone = true; status("Use the Pilot remote inside Settings for page commands.") }
            Action.UNKNOWN -> if(normalized.startsWith("open ",true)) chooseApp(normalized.drop(5))
                else reply("Try “cheapest before 10 am” or “open settings”.")
            else -> {
                phone = false
                val result = board.handle(cmd)
                if(cmd == Action.SAVE || cmd == Action.CLEAR)
                    preferences.edit().putString("routine",board.rule?.encode()).apply()
                reply(result.message)
                result.detail?.let { detail(it) }
            }
        }
        render()
        scroll.post { scroll.scrollTo(0,0) }
    }

    private fun shortcut(key:String):Boolean {
        val mode=sceneFor(key)
        when {
            mode!=null -> {
                scene=mode
                if(mode==Scene.STUDY) Navigator.current?.stopRemote()
                phone=mode==Scene.STUDY
                reply(when(mode){
                    Scene.NORMAL -> "Normal mode."
                    Scene.STUDY -> "Study mode. Use Screen AI, Calculator or Settings."
                    Scene.COMMUTE -> "Commute mode. "+board.handle(Find(board.rule ?: Query(600))).message
                })
            }
            key=="battery status" || key=="battery level" -> { phone=true;reply(stats()) }
            key=="battery saver" -> launch(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
            key.startsWith("create ") -> {
                val plan=SequencePlan.parseCommand(key)
                if(plan==null || plan.name=="my bus") status("Try “create routine study to study mode then open calculator”.")
                else if(sequences.contains(plan.name)) status("Name already saved. Forget it first.")
                else {
                    sequences.edit().putString(plan.name,plan.encode()).apply()
                    phone=true
                    reply("Saved ${plan.name}. Say “run ${plan.name}”.")
                }
            }
            key.startsWith("forget ") && sequences.contains(key.drop(7)) -> {
                sequences.edit().remove(key.drop(7)).apply()
                reply("Routine removed.")
            }
            key.startsWith("run ") && sequences.contains(key.drop(4)) -> {
                val name=key.drop(4)
                val body=sequences.getString(name,null)
                val plan=SequencePlan.parseCommand("create routine $name to $body") ?: return false
                val feedback=mutableListOf<String>()
                for(step in plan.steps) {
                    submit(step)
                    feedback+=answer.text.toString()
                    if(parse(step) is Find && board.selected==null) break
                }
                last.text=getString(R.string.running_routine,name)
                reply(feedback.joinToString("\n"))
            }
            else -> return false
        }
        render()
        scroll.post { scroll.scrollTo(0,0) }
        return true
    }

    private fun render() {
        tabs.removeAllViews()
        listOf("Trip board","Phone controls").forEachIndexed { index,title ->
            val selected = (index == 1) == phone
            tabs.put(button(title, if(selected) white else "#E6E9F1", if(selected) violet else muted) {
                phone = index == 1
                last.setText(R.string.on_device)
                status(if(phone) "Say “open settings” or “open camera”." else "Try “cheapest bus before 10 am”.")
                render()
            }.apply { isSelected = selected },0,wrap,1f)
        }
        body.removeAllViews()
        if(scene!=Scene.NORMAL) body.put(button("Exit ${scene.name.lowercase()} mode",ink,white){submit("normal mode")},top=5)
        if(phone) controls() else departures()
    }

    private fun departures() = with(body) {
        put(stack(true).apply {
            put(stack().apply {
                put(label("Pune → Mumbai",20,ink,true))
                put(label(if(changed) "Sample fares  •  Set B" else "Sample fares  •  Set A",13,muted),top=3)
            },0,wrap,1f)
            put(button("Change fares",white,violet) {
                changed = !changed; board.replace(sampleTrips(changed)); render()
                last.setText(R.string.fares_updated)
                reply(if(board.rule == null) "Fares changed. Try a new search." else "Fares changed. Say “my bus” to check again.")
                scroll.scrollTo(0,0)
            },wrap)
        })
        board.trips.forEach { trip ->
            val chosen = board.selected == trip
            put(stack(true).apply {
                background = round(if(chosen) lilac else white,17, if(chosen) violet else "#E0E4EE"); pad(13,12)
                put(stack().apply {
                    put(label(trip.name,16,if(chosen) violet else ink,true))
                    put(label("${clock(trip.departure)}  →  ${clock(trip.arrival)}",13,muted),top=4)
                },0,wrap,1f)
                put(label("₹${trip.fare}",18,if(chosen) violet else ink,true),wrap)
                put(label("›",24,muted),wrap,left=10)
                contentDescription = "${if(chosen) "Selected " else ""}${trip.name}, arrives ${clock(trip.arrival)}, ₹${trip.fare}. Show details"
                isFocusable = true
                setOnClickListener { detail(trip) }
            },top=8)
        }
        put(stack(true).apply {
            if(board.canSave) {
                put(button("Open that one",violet,white){submit("open that one")},0,wrap,1f)
                put(button("Save as My bus"){submit("save as my bus")},0,wrap,1f,left=8)
            } else {
                put(button("Cheapest before 10"){submit("cheapest before 10 am")},0,wrap,1f)
                put(button("Summary"){submit("summary")},wrap,left=8)
            }
        },top=12)
        val rule = board.rule
        put(stack().apply {
            background = round(white); pad(14)
            put(label("My bus",17,ink,true))
            put(label(rule?.label() ?: "Search first, then save the criteria to check new fares in one step.",14,muted),top=4)
            if(rule != null) put(stack(true).apply {
                put(button("Run My bus",violet,white){submit("my bus")},0,wrap,1f)
                put(button("Forget",paper,muted){submit("forget my bus")},wrap,left=8)
            },top=10)
        },top=12)
        put(label("Sample departures only. No live prices or booking.",12,muted),top=12)
    }
    private fun detail(trip: Trip) {
        AlertDialog.Builder(this).setTitle(trip.name).setMessage(
            "Pune → Mumbai\n\nLeaves at ${clock(trip.departure)}\nArrives at ${clock(trip.arrival)}\nFare  ₹${trip.fare}\n\nSample trip • No booking will be made."
        ).setPositiveButton("Done",null).show()
    }

    private fun controls() = with(body) {
        put(label(if(scene==Scene.STUDY) "Study tools" else "Launch an app",19,ink,true),top=8)
        if(scene!=Scene.STUDY) put(button("Choose an app",violet,white){chooseApp()},top=8)
        if(scene!=Scene.STUDY) put(label("Or say “open” and an app name. With navigation enabled, choose Use Pilot and tap the floating button in that app.",14,muted),top=8)
        put(stack(true).apply {
            put(button("Settings"){submit("open settings")},0,wrap,1f)
            if(scene!=Scene.STUDY) put(button("Camera"){submit("open camera")},0,wrap,1f,left=6)
            put(button("Calculator"){submit("open calculator")},if(scene==Scene.STUDY) 0 else wrap,wrap,if(scene==Scene.STUDY) 1f else 0f,left=6)
        },top=10)
        put(stack().apply {
            background=round(white); pad(14)
            put(label("Scenes & routines",18,ink,true))
            put(stack(true).apply {
                put(button("Study mode"){submit("study mode")},0,wrap,1f)
                put(button("Commute mode"){submit("commute mode")},0,wrap,1f,left=6)
            },top=10)
            put(label("Study limits app launches here. Commute checks your saved bus or the cheapest before 10 am.",14,muted),top=9)
            put(label("Say “create routine morning to battery status then cheapest before 10 am then open that one”.",14,muted),top=10)
            for(name in sequences.all.keys.sorted()) {
                put(stack(true).apply {
                    put(button("Run $name"){submit("run $name")},0,wrap,1f)
                    put(button("Forget",white,muted){submit("forget $name")},wrap,left=5)
                },top=8)
            }
        },top=14)
        put(stack().apply {
            background = round(white); pad(16)
            put(label("Settings remote",19,ink,true))
            val enabled = Navigator.current != null
            put(label(if(enabled) "Connected • Open Settings above, then tap the floating Pilot button." else
                "Optional • Enable EchoPilot 2 navigation in Accessibility, return here and open Settings.",15,muted),top=8)
            put(label("On request, Pilot reads visible labels inside the chosen app for local questions and navigation. Confirm before opening a result or filling an empty field. No automatic sending or screen uploads.",14,muted),top=8)
            put(button(if(enabled) "Manage access" else "Accessibility settings",violet,white) {
                launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },top=14)
        },top=16)
        put(button("Stop active remote",white,ink){ Navigator.current?.stopRemote(); status("Remote stopped.") },top=10)
        put(label(stats(),14,ink),top=12)
        put(button("Battery Saver settings"){ submit("battery saver") },top=8)
        put(label("Say “wave down” and pass a hand over the top sensor to scroll.",14,muted),top=12)
        put(label("Try “tap battery”, “tap display”, “scroll down” or “go back” in the remote. Page names depend on the device language.",14,muted),top=14)
    }
}
