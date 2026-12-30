package dev.echopilot

import android.app.AlertDialog
import android.content.Intent
import android.os.BatteryManager
import android.content.IntentFilter
import android.content.ComponentName
import dev.echopilot.core.controlledApp

@Suppress("DEPRECATION")
fun MainActivity.chooseApp(name: String?=null) {
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val choices = packageManager.queryIntentActivities(query,0)
        .filter { it.activityInfo.exported && it.activityInfo.packageName!=packageName }
        .map { it.loadLabel(packageManager).toString() to ComponentName(it.activityInfo.packageName,it.activityInfo.name) }
        .filter { name==null || it.first.equals(name,true) }
        .distinctBy { it.second }.sortedBy { it.first.lowercase() }
    fun choose(index: Int) {
        val (label,component)=choices[index]
        val service=Navigator.current
        fun open(withRemote:Boolean) {
            if(withRemote) service?.arm(component.packageName) else service?.stopRemote()
            runCatching { startActivity(Intent.makeMainActivity(component)) }
                .onFailure { service?.stopRemote(); status("Could not launch this app.") }
        }
        if(service==null || !controlledApp(component.packageName)) open(false) else {
            AlertDialog.Builder(this).setTitle("Open $label")
                .setMessage("Enable Pilot for five minutes in ${component.packageName}? Tap Pilot to inspect visible text locally. Avoid private screens.")
                .setNegativeButton("Open only"){_,_->open(false)}
                .setPositiveButton("Use Pilot"){_,_->open(true)}.show()
        }
    }
    if(choices.isEmpty()) return status("No matching installed app. Try the app picker.")
    if(name!=null && choices.size==1) return choose(0)
    AlertDialog.Builder(this).setTitle("Choose an app").setNegativeButton("Cancel",null)
        .setItems(choices.map { "${it.first}\n${it.second.packageName}" }.toTypedArray()){_,i->choose(i)}.show()
}

fun MainActivity.stats():String {
    val value=registerReceiver(null,IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val battery=getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    val temp=value?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1) ?: -1
    val ram=Runtime.getRuntime().let { (it.totalMemory()-it.freeMemory())/1048576 }
    val power=getSystemService(android.os.PowerManager::class.java)
    val advice=dev.echopilot.core.powerAdvice(battery,power.isPowerSaveMode,
        power.currentThermalStatus>=android.os.PowerManager.THERMAL_STATUS_SEVERE)
    return listOfNotNull(if(battery in 0..100) "$battery% battery" else null,if(temp>0) "${temp/10.0} °C battery" else null,
        "$ram MB Java heap").joinToString("   ·   ")+"\n"+advice
}
