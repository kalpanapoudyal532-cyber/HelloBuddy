package com.example.hellobuddy

import android.app.*
import android.content.Intent
import android.os.Bundle
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.util.Locale

class ListenService : Service(), RecognitionListener {

    private lateinit var recognizer: SpeechRecognizer
    private lateinit var tts: TextToSpeech
    private var awake = false
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel("buddy", "Hello Buddy", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val note = NotificationCompat.Builder(this, "buddy")
            .setContentTitle("Hello Buddy is listening")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        startForeground(1, note)

        tts = TextToSpeech(this) { tts.language = Locale("ne", "NP") }
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer.setRecognitionListener(this)
        listen()
    }

    private fun listen() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        recognizer.startListening(i)
    }

    override fun onResults(results: Bundle?) {
        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.lowercase() ?: ""
        if (!awake) {
            if (text.contains(Constants.WAKE_WORD)) {
                awake = true
                tts.speak("Ho", TextToSpeech.QUEUE_FLUSH, null, "wake")
            }
            listen()
        } else {
            awake = false
            scope.launch {
                val history = mutableListOf<String>()
                var steps = 0
                while (steps < 15) {
                    delay(1200)
                    val screen = BuddyAccessibilityService.instance?.readScreen() ?: "(accessibility is off)"
                    val reply = ClaudeBrain.nextStep(text, history, screen)
                    if (reply.say.isNotBlank()) tts.speak(reply.say, TextToSpeech.QUEUE_FLUSH, null, "s$steps")
                    if (reply.action == "done") break
                    history.add(PhoneController.step(this@ListenService, reply))
                    steps++
                }
                delay(1500)
                listen()
            }
        }
    }

    override fun onError(error: Int) { listen() }
    override fun onReadyForSpeech(p0: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(p0: Float) {}
    override fun onBufferReceived(p0: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(p0: Bundle?) {}
    override fun onEvent(p0: Int, p1: Bundle?) {}
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() { recognizer.destroy(); scope.cancel(); super.onDestroy() }
}
