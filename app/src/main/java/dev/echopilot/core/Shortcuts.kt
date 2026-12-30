package dev.echopilot.core

enum class Scene { NORMAL, STUDY, COMMUTE }

fun sceneFor(text:String) = when(text) {
    "study mode","i'm studying","i am studying","studying" -> Scene.STUDY
    "commute mode","i'm commuting","i am commuting" -> Scene.COMMUTE
    "normal mode","exit mode","stop studying" -> Scene.NORMAL
    else -> null
}

fun powerAdvice(percent:Int, saver:Boolean, hot:Boolean):String = when {
    hot -> "High thermal load. Consider pausing heavy tasks."
    saver -> "Battery Saver is on."
    percent in 0..20 -> "Low battery. Consider Battery Saver."
    else -> "Battery Saver is off."
}

/** A complete far-near-far pass, ignoring an already covered sensor and brief noise. */
class Wave {
    private var clear = false
    private var since:Long? = null
    fun accept(near:Boolean, ms:Long):Boolean {
        if(near) {
            if(clear && since==null) since=ms
            return false
        }
        clear=true
        val first=since
        since=null
        return first!=null && ms-first in 100..1800
    }
}

/** No recursion, field entry, arbitrary launches or background tasks in spoken sequences. */
data class SequencePlan(val name:String,val steps:List<String>) {
    fun encode()=steps.joinToString(" then ")
    companion object {
        private val header=Regex("create (?:routine )?([a-z][a-z0-9 ]{0,23}?) (?:to|that) (.+)")
        fun parseCommand(text:String):SequencePlan? {
            if(text.length>240 || restricted(text)) return null
            val (name,body)=header.matchEntire(text)?.destructured ?: return null
            val steps=body.split(Regex(",? (?:and )?then ")).map { it.trim() }
            if(steps.size !in 2..5 || name.trim()!=name) return null
            var selected=false
            var study=false
            for((i,s) in steps.withIndex()) {
                val last=i==steps.lastIndex
                when {
                    s=="battery status" || s=="summary" -> Unit
                    s=="study mode" -> study=true
                    s=="commute mode" -> if(study) return null
                    parse(s) is Find -> selected=true
                    s=="open that one" && selected && last -> Unit
                    s in setOf("open calculator","screen ai") && last -> Unit
                    else -> return null
                }
            }
            return SequencePlan(name,steps)
        }
    }
}
