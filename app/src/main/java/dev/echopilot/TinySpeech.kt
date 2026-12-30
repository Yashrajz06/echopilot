package dev.echopilot

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.concurrent.Executors

object TinySpeech {
    val languages = linkedMapOf("system" to "Android offline", "en" to "English", "hi-Deva" to "हिन्दी",
        "mr-Deva" to "मराठी","ur" to "اردو","ru" to "Русский","uk" to "Українська")
    private external fun decode(asr:String,vad:String,language:String,pcm:FloatArray): ByteArray?
    private fun unpack(ctx:Context, asset:String): String {
        val out=File(ctx.noBackupFilesDir,"v2-$asset")
        if(!out.exists()) {
            val temp=File(ctx.noBackupFilesDir,"v2-$asset.tmp")
            // AAPT normally unwraps .gz assets and removes the suffix. Also support raw source assets in tests.
            val stream = try { ctx.assets.open(asset) } catch (_: java.io.FileNotFoundException) {
                GZIPInputStream(ctx.assets.open("$asset.gz"))
            }
            stream.use { input -> temp.outputStream().use { input.copyTo(it) } }
            check(temp.renameTo(out))
        }
        return out.absolutePath
    }
    @Synchronized fun transcribe(ctx: Context,code:String,samples:FloatArray):String {
        require(code in languages && code!="system")
        System.loadLibrary("pilot_asr")
        val model = if(code in listOf("en","ru","uk")) "en-ru-uk.tzf" else "hi-mr-ur.tzf"
        val payload=checkNotNull(decode(unpack(ctx,model),unpack(ctx,"silero_vad.onnx"),code,samples))
        return buildString {
            payload.toString(Charsets.UTF_8).lineSequence().filter { it.isNotBlank() }.forEach { json ->
                val words=JSONArray(json)
                for(i in 0 until words.length()) {
                    val word=words.getJSONObject(i)
                    if(isNotEmpty() && !word.optBoolean("join")) append(" ")
                    append(word.getString("text"))
                }
            }
        }.trim()
    }
}

/** Audio is held only for this short, user-started capture and cleared on completion. */
class Capture {
    companion object { private val thread=Executors.newSingleThreadExecutor() }
    @Volatile private var cancelled=false
    @Volatile var finish=false
    fun cancel() { cancelled=true }
    @SuppressLint("MissingPermission") // VoiceActivity verifies RECORD_AUDIO immediately before calling.
    fun start(ctx:Context,code:String,progress:()->Unit,result:(String?)->Unit) {
        val main=Handler(Looper.getMainLooper())
        thread.execute {
            if(cancelled) return@execute
            val pcm=FloatArray(16000*9)
            val value=runCatching {
                val min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
                require(min>0)
                val recorder=AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,maxOf(8192,min*2))
                var pos=0
                val buffer=ShortArray(640)
                try {
                    check(recorder.state==AudioRecord.STATE_INITIALIZED)
                    recorder.startRecording()
                    check(recorder.recordingState==AudioRecord.RECORDSTATE_RECORDING)
                    val until=android.os.SystemClock.elapsedRealtime()+9200
                    while(!cancelled && !finish && pos<pcm.size && android.os.SystemClock.elapsedRealtime()<until) {
                        val n=recorder.read(buffer,0,minOf(buffer.size,pcm.size-pos))
                        check(n>0)
                        for(i in 0 until n) pcm[pos++]=buffer[i]/32768f
                    }
                } finally { recorder.release(); buffer.fill(0) }
                if(cancelled || pos<2400) "" else {
                    main.post { if(!cancelled) progress() }
                    val clip=pcm.copyOf(pos)
                    try { TinySpeech.transcribe(ctx,code,clip) } finally { clip.fill(0f) }
                }
            }.getOrNull()
            pcm.fill(0f)
            main.post { if(!cancelled) result(value) }
        }
    }
}
