package com.example.womensafetyapp

import android.os.Bundle
import android.view.MenuItem
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager

class SettingsActivity : AppCompatActivity() {

    private val REQUIRED_PERMISSIONS = arrayOf(
        android.Manifest.permission.RECORD_AUDIO,
        android.Manifest.permission.ACCESS_FINE_LOCATION
    )
    private val REQUEST_CODE_PERMISSIONS = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        // ✅ Show the ActionBar back button
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Settings"

        // ✅ Match IDs with XML
        val switchVoiceActivation: SwitchCompat = findViewById(R.id.wakeWordSwitch)
        val switchMotionDetection: SwitchCompat = findViewById(R.id.sensorSwitch)
        val sensitivitySlider: SeekBar = findViewById(R.id.sensitivitySlider)

        // 🎙️ Voice Activation toggle
        switchVoiceActivation.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                Toast.makeText(this, "Voice activation enabled", Toast.LENGTH_SHORT).show()
                checkAndRequestPermissions() // ask for mic permission if not granted
            } else {
                Toast.makeText(this, "Voice activation disabled", Toast.LENGTH_SHORT).show()
            }
        }

        // 🌀 Motion Detection toggle
        switchMotionDetection.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                Toast.makeText(this, "Motion detection enabled", Toast.LENGTH_SHORT).show()
                checkAndRequestPermissions() // ask for location permission if not granted
            } else {
                Toast.makeText(this, "Motion detection disabled", Toast.LENGTH_SHORT).show()
            }
        }

        // 🎚️ Sensitivity slider
        sensitivitySlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                Toast.makeText(this@SettingsActivity, "Sensitivity: $progress%", Toast.LENGTH_SHORT).show()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    // ⬅️ Handle ActionBar back button
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                onBackPressedDispatcher.onBackPressed()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    // 🔐 Permission check helper
    private fun checkAndRequestPermissions() {
        val missing = REQUIRED_PERMISSIONS.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), REQUEST_CODE_PERMISSIONS)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CODE_PERMISSIONS) {
            if (grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                Toast.makeText(this, "Permissions granted ✅", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Permissions denied ❌", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
