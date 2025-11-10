package com.example.womensafetyapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var emergencyManager: EmergencyManager

    // 🧾 All essential permissions
    private val REQUIRED_PERMISSIONS = mutableListOf(
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.SEND_SMS,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.FOREGROUND_SERVICE
    ).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
        // POST_NOTIFICATIONS is runtime on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
            // these are not "dangerous" runtime permissions, but keeping them here is harmless
            add(Manifest.permission.FOREGROUND_SERVICE_MICROPHONE)
            add(Manifest.permission.FOREGROUND_SERVICE_LOCATION)
        }
    }.toTypedArray()

    private val REQUEST_CODE_PERMISSIONS = 101

    // 🎯 Separate launcher for POST_NOTIFICATIONS (Android 13+)
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (!isGranted) {
                Toast.makeText(this, "⚠️ Notification permission denied.", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 🔐 If not registered, redirect
        val sharedPref = getSharedPreferences("UserProfile", MODE_PRIVATE)
        if (!sharedPref.getBoolean("isRegistered", false)) {
            startActivity(Intent(this, RegisterActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_main)

        // 💬 Personalized greeting setup
        val greetingTextView: TextView? = findViewById(R.id.greetingTextView)

        // Retrieve stored name from SharedPreferences (use same "UserProfile")
        val userName = sharedPref.getString("name", "") // your RegisterActivity saves name as "name"

        // Set personalized greeting if available
        greetingTextView?.let { tv ->
            if (!userName.isNullOrEmpty()) {
                tv.text = "👋 Hello, $userName!"
            } else {
                tv.text = "👋 Hello!"
            }
        }

        val sosButton: CardView = findViewById(R.id.sosButton)
        val emergencyContactsButton: CardView = findViewById(R.id.emergencyContactsButton)
        val settingsButton: CardView = findViewById(R.id.settingsButton)

        emergencyManager = EmergencyManager(this)

        // 🔔 Notification permission for Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        // ✅ Check all permissions
        if (allPermissionsGranted()) {
            startEmergencyListening()
        } else {
            requestMissingPermissions()
        }

        // 🚨 SOS button click
        sosButton.setOnClickListener {
            if (allPermissionsGranted()) {
                Toast.makeText(this, "🚨 SOS Activated! Sending alert...", Toast.LENGTH_SHORT).show()
                startEmergencyAction("Button")
            } else {
                Toast.makeText(this, "⚠️ Permissions missing!", Toast.LENGTH_SHORT).show()
                requestMissingPermissions()
            }
        }

        emergencyContactsButton.setOnClickListener {
            startActivity(Intent(this, EmergencyContactsActivity::class.java))
        }

        settingsButton.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    // 🎙 Start listening for voice trigger
    private fun startEmergencyListening() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestMissingPermissions()
            return
        }

        try {
            emergencyManager.startListening(
                onKeywordDetected = {
                    runOnUiThread {
                        Toast.makeText(this, "🆘 'Help me' detected!", Toast.LENGTH_LONG).show()
                        startEmergencyAction("Voice")
                    }
                },
                onError = { error ->
                    runOnUiThread {
                        Toast.makeText(this, "🎤 Error: $error", Toast.LENGTH_LONG).show()
                        Log.e("MainActivity", "Voice error: $error")
                    }
                }
            )
            Toast.makeText(this, "🎙 Listening — Say 'Help Me'", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Log.e("MainActivity", "Voice init error", e)
            Toast.makeText(this, "⚠️ Voice init failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    // 🚨 Start emergency process
    private fun startEmergencyAction(triggerType: String) {
        if (!allPermissionsGranted()) {
            requestMissingPermissions()
            return
        }

        // For Android 14+, double-check special permissions
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val denied = REQUIRED_PERMISSIONS.filter {
                ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }
            if (denied.isNotEmpty()) {
                Toast.makeText(
                    this,
                    "⚠️ Some permissions are denied. Enable them in Settings.",
                    Toast.LENGTH_LONG
                ).show()
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                intent.data = Uri.fromParts("package", packageName, null)
                startActivity(intent)
                return
            }
        }

        try {
            emergencyManager.triggerEmergency(triggerType)
        } catch (e: Exception) {
            Toast.makeText(this, "❌ Emergency error: ${e.message}", Toast.LENGTH_LONG).show()
            Log.e("MainActivity", "Emergency trigger failed", e)
        }
    }

    // ✅ Check all permissions
    private fun allPermissionsGranted(): Boolean {
        return REQUIRED_PERMISSIONS.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    // 📋 Ask for all missing permissions
    private fun requestMissingPermissions() {
        Log.d("MainActivity", "Requesting missing permissions...")
        ActivityCompat.requestPermissions(this, REQUIRED_PERMISSIONS, REQUEST_CODE_PERMISSIONS)
    }

    // 🎯 Handle user response to permission prompts
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CODE_PERMISSIONS) {
            if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                Toast.makeText(this, "✅ All permissions granted", Toast.LENGTH_SHORT).show()
                startEmergencyListening()
            } else {
                Toast.makeText(
                    this,
                    "⚠️ Some permissions denied! Please enable them from Settings.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::emergencyManager.isInitialized) {
            emergencyManager.stopListening()
        }
    }
}
