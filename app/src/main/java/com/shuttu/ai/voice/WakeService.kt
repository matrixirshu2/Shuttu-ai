package com.shuttu.ai.voice

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
import android.Manifest
import android.content.pm.PackageManager
import com.shuttu.ai.MainActivity
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService

/** On-device keyword spotting. Audio is never stored or sent anywhere. */
class WakeService : Service(), RecognitionListener {
    private var model: Model? = null
    private var speech: SpeechService? = null
    private var recognizer: Recognizer? = null
    private var paused = false
    private var destroyed = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") { stopSelf(); return START_NOT_STICKY }
        if (instance != null) return START_NOT_STICKY
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { Toast.makeText(this, "Allow microphone permission first", Toast.LENGTH_LONG).show(); stopSelf(); return START_NOT_STICKY }
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("wake", "Wake word", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(this, 2, Intent(this, WakeService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "wake")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Listening for Hey Shuttu")
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
            .build()
        try {
            if (Build.VERSION.SDK_INT >= 30) startForeground(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            else startForeground(2, n)
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        instance = this
        StorageService.unpack(this, "model-en-in", "model",
            { m: Model -> if (destroyed) m.close() else { model = m; if (!paused) start() } },
            { e -> fail(e.message) })
        return START_NOT_STICKY
    }

    private fun start() {
        val m = model ?: return
        if (speech != null) return
        try {
            // "shuttu" is not an English word, so the closest one is matched.
            val r = Recognizer(m, 16000f, "[\"hey shuttle\", \"[unk]\"]")
            recognizer = r
            speech = SpeechService(r, 16000f).also { it.startListening(this) }
        } catch (e: Exception) {
            fail(e.message)
        }
    }

    private fun halt() {
        speech?.stop()
        speech?.shutdown()
        speech = null
        recognizer?.close()
        recognizer = null
    }

    private fun check(json: String?) {
        if (paused || json?.contains("hey shuttle") != true) return
        paused = true
        Handler(Looper.getMainLooper()).post {
            halt()
            startActivity(Intent(this, MainActivity::class.java).putExtra("wake", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun fail(message: String?) {
        Toast.makeText(this, "Wake word stopped: $message", Toast.LENGTH_LONG).show()
        stopSelf()
    }

    override fun onPartialResult(hypothesis: String?) = check(hypothesis)
    override fun onResult(hypothesis: String?) = check(hypothesis)
    override fun onFinalResult(hypothesis: String?) {}
    override fun onError(exception: Exception?) = fail(exception?.message)
    override fun onTimeout() {}

    override fun onDestroy() {
        destroyed = true
        halt()
        model?.close()
        instance = null
        super.onDestroy()
    }

    companion object {
        var instance: WakeService? = null
        fun pause() { instance?.apply { paused = true; halt() } }
        fun resume() { instance?.apply { paused = false; start() } }
    }
}
