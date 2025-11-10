package com.example.womensafetyapp

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.*
import android.util.Log
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import ai.picovoice.porcupine.PorcupineException
import ai.picovoice.porcupine.PorcupineManager
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream

class EmergencyManager(private val context: Context) {

    private var porcupineManager: PorcupineManager? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    /** 🎙 Start listening for "Help Me" */
    fun startListening(onKeywordDetected: (() -> Unit)? = null, onError: ((String) -> Unit)? = null) {
        try {
            val keywordFile = copyKeywordToAppDir()

            porcupineManager = PorcupineManager.Builder()
                .setAccessKey("1eoesmX9x6ZLj4G8T8rdr0l+cP9/uWSINKIvQfh77a+gH0PkA0Pkyg==")
                .setKeywordPath(keywordFile.absolutePath)
                .setSensitivity(0.7f)
                .build(context) { keywordIndex ->
                    if (keywordIndex >= 0) {
                        mainHandler.post {
                            Toast.makeText(context, "🚨 'Help Me' detected!", Toast.LENGTH_SHORT).show()
                            triggerEmergency("Voice Command")
                            onKeywordDetected?.invoke()
                        }
                    }
                }

            porcupineManager?.start()
            Toast.makeText(context, "🎙 Listening for 'Help Me'...", Toast.LENGTH_SHORT).show()
            Log.d("EmergencyManager", "Porcupine started successfully.")

        } catch (e: PorcupineException) {
            Log.e("EmergencyManager", "Porcupine init failed: ${e.message}")
            onError?.invoke(e.message ?: "PorcupineException")
        } catch (e: Exception) {
            Log.e("EmergencyManager", "General error: ${e.message}")
            onError?.invoke(e.message ?: "Unknown error")
        }
    }

    /** ✅ Copy keyword model to app directory */
    private fun copyKeywordToAppDir(): File {
        val file = File(context.filesDir, "help_me.ppn")
        if (!file.exists()) {
            context.assets.open("Help-Me_en_android_v3_0_0.ppn").use { input ->
                FileOutputStream(file).use { output -> input.copyTo(output) }
            }
        }
        return file
    }

    /** 🚨 Trigger SOS sequence */
    fun triggerEmergency(triggerSource: String) {
        vibrateContinuously(1500)
        Toast.makeText(context, "🚨 Emergency triggered via $triggerSource!", Toast.LENGTH_LONG).show()
        Log.d("EmergencyManager", "Emergency triggered via $triggerSource")

        // 🧹 Stop any running service
        try {
            context.stopService(Intent(context, EmergencyService::class.java))
        } catch (_: Exception) {}

        // 🚀 Start new emergency service
        val intent = Intent(context, EmergencyService::class.java).apply {
            putExtra("triggerSource", triggerSource)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    /** 💥 Continuous vibration for feedback */
    private fun vibrateContinuously(durationMillis: Long) {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        val pattern = longArrayOf(0, 400, 300, 400, 300)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = VibrationEffect.createWaveform(pattern, 0)
            vibrator.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(pattern, 0)
        }
        Handler(Looper.getMainLooper()).postDelayed({ vibrator.cancel() }, durationMillis)
    }

    /** 🧹 Stop Porcupine listening */
    fun stopListening() {
        porcupineManager?.stop()
        porcupineManager?.delete()
        porcupineManager = null
    }
}
