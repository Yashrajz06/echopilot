package dev.echopilot

import android.hardware.*
import android.os.Handler
import android.os.Looper
import dev.echopilot.core.Wave

class WaveControl(private val host:VoiceActivity):SensorEventListener {
    private val manager by lazy { host.getSystemService(SensorManager::class.java) }
    private val timer=Handler(Looper.getMainLooper())
    private var wave=Wave()
    private var pending:String?=null
    fun stop(){
        if(pending!=null) manager.unregisterListener(this)
        pending=null
        timer.removeCallbacksAndMessages(null)
    }
    fun await(direction:String) {
        stop()
        val sensor=manager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        wave=Wave()
        pending="scroll $direction"
        if(sensor==null || !manager.registerListener(this,sensor,SensorManager.SENSOR_DELAY_NORMAL)){
            stop()
            host.status("No proximity sensor. Say “scroll $direction” instead.")
            return
        }
        host.status("Cover and uncover the top sensor to scroll $direction within 8 seconds.")
        timer.postDelayed({stop();host.status("Wave expired. No action taken.")},8000)
    }
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int) {}
    override fun onSensorChanged(event:SensorEvent){
        val command=pending ?: return
        if(wave.accept(event.values[0]<minOf(5f,event.sensor.maximumRange),event.timestamp/1000000)){
            stop()
            if(host.hasWindowFocus()) host.submit(command)
        }
    }
}
