package dev.echopilot

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.*
import android.speech.tts.TextToSpeech

/** One short request in a foreground activity. No network recognizer fallback. */
abstract class VoiceActivity : Activity(), RecognitionListener {
    private var recognizer: SpeechRecognizer? = null
    private var speaker: TextToSpeech? = null
    private var ready = false
    private var listening = false
    private var capture: Capture? = null
    private val options by lazy { getSharedPreferences("speech",MODE_PRIVATE) }
    private fun code() = options.getString("lang","system") ?: "system"
    private var picker:android.widget.Button?=null
    override fun onResume(){
        super.onResume()
        picker?.text=TinySpeech.languages[code()]
    }
    fun languageButton() = button(TinySpeech.languages[code()] ?: "Language",white,ink){}.apply {
        picker=this
        contentDescription = "Choose recognition language"
        setOnClickListener {
            cancel()
            val choices=TinySpeech.languages.entries.toList()
            android.app.AlertDialog.Builder(this@VoiceActivity).setTitle("Offline speech input")
                .setItems(choices.map { if(it.key=="system") it.value else "TinyASR  ·  ${it.value}" }.toTypedArray()) { _,which ->
                    val choice = choices[which]
                    options.edit().putString("lang",choice.key).apply()
                    text=choice.value
                    status(if(choice.key=="system") "Android offline recognition." else "TinyASR • ${choice.value}. Tap the mic again when finished.")
                }.show()
        }
    }
    abstract fun status(message: String)
    abstract fun submit(raw: String)
    private fun supported() = runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(this) }.getOrDefault(false)

    private val wave = WaveControl(this)
    fun gesture(raw:String):Boolean {
        val command=raw.trim().trimEnd('.', '?','!').lowercase()
        if(command!="wave down" && command!="wave up") return false
        cancel()
        wave.await(command.substringAfter("wave "))
        return true
    }
    override fun onPause() { wave.stop(); super.onPause() }

    fun listen() {
        wave.stop()
        speaker?.stop()
        capture?.let { it.finish=true; status("Transcribing locally…"); return }
        if (listening) { cancel(); status("Stopped listening."); return }
        if (code()=="system" && !supported()) { status("On-device speech unavailable. Choose TinyASR or type below."); return }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),91)
            return
        }
        if(code()!="system") {
            val session=Capture()
            capture=session
            listening=true
            status("Listening for up to 9 seconds. Tap again to finish.")
            session.start(applicationContext,code(),{status("Transcribing locally…")}) { recognized ->
                capture=null
                listening=false
                when {
                    recognized==null -> status("Recording or model failed. Try Android offline or type.")
                    recognized.isBlank() -> status("No speech detected. Try again.")
                    else -> submit(recognized)
                }
            }
            return
        }
        runCatching {
            val engine = recognizer ?: SpeechRecognizer.createOnDeviceSpeechRecognizer(this).also {
                recognizer = it
                it.setRecognitionListener(this)
            }
            listening = true
            status("Listening… Tap the mic to stop.")
            engine.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,false)
            })
        }.onFailure { cancel(); status("Microphone unavailable. Try typing.") }
    }
    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code,permissions,results)
        if (code == 91) {
            if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) listen()
            else status("Microphone permission declined. Typing still works.")
        }
    }
    fun speak(message: String) {
        if (speaker == null) {
            speaker = TextToSpeech(this) { result ->
                val engine = speaker ?: return@TextToSpeech
                val voice = engine.voices?.firstOrNull { !it.isNetworkConnectionRequired &&
                    it.locale.language == "en" && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
                ready = result == TextToSpeech.SUCCESS && voice != null && engine.setVoice(voice) == TextToSpeech.SUCCESS
                if (ready && !listening && hasWindowFocus()) speak(message)
                else if (!ready) status("No local English voice. Responses will appear here.")
            }
        } else if (ready) speaker?.speak(message,TextToSpeech.QUEUE_FLUSH,null,"response")
    }
    fun silence() { speaker?.stop(); speaker?.shutdown(); speaker = null; ready = false }
    fun cancel() {
        wave.stop()
        capture?.cancel(); capture=null
        listening = false
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
    }
    override fun onStop() { cancel(); speaker?.stop(); super.onStop() }
    override fun onDestroy() { silence(); super.onDestroy() }
    override fun onResults(results: Bundle?) {
        if (!listening) return
        listening = false
        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (text.isNullOrBlank()) status("No words detected. Try again.") else submit(text)
    }
    override fun onError(error: Int) {
        if (!listening) return
        listening = false
        status(when(error) {
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                "Install an offline speech language in Android Settings, or type below."
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn’t catch that. Try again."
            else -> "Speech unavailable ($error). Type a command below."
        })
    }
    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
}
