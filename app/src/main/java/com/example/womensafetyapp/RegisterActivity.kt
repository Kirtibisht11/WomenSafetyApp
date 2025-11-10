package com.example.womensafetyapp

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class RegisterActivity : AppCompatActivity() {

    private lateinit var countryCodeSpinner: Spinner
    private lateinit var nameField: EditText
    private lateinit var phoneField: EditText
    private lateinit var emailField: EditText
    private lateinit var contact1Field: EditText
    private lateinit var contact2Field: EditText
    private lateinit var verifyContact1Btn: Button
    private lateinit var shareCheckbox: CheckBox
    private lateinit var registerButton: Button

    private val REQUEST_ALL_PERMISSIONS = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        // 🎚 Initialize views
        countryCodeSpinner = findViewById(R.id.countryCodeSpinner)
        nameField = findViewById(R.id.nameField)
        phoneField = findViewById(R.id.phoneField)
        emailField = findViewById(R.id.emailField)
        contact1Field = findViewById(R.id.contact1Field)
        contact2Field = findViewById(R.id.contact2Field)
        verifyContact1Btn = findViewById(R.id.verifyContact1Btn)
        shareCheckbox = findViewById(R.id.shareCheckbox)
        registerButton = findViewById(R.id.registerButton)

        // 🌍 Populate country code spinner
        val adapter = ArrayAdapter.createFromResource(
            this,
            R.array.country_codes,
            android.R.layout.simple_spinner_dropdown_item
        )
        countryCodeSpinner.adapter = adapter

        // 🇮🇳 Default to India (+91)
        val indiaIndex = (0 until adapter.count).firstOrNull {
            adapter.getItem(it)?.toString()?.contains("+91") == true
        } ?: 0
        countryCodeSpinner.setSelection(indiaIndex)

        // 🔒 Request all necessary permissions
        requestAllPermissions()

        // ✅ Verify Contact 1 via WhatsApp
        verifyContact1Btn.setOnClickListener {
            val contact1 = contact1Field.text.toString().trim()
            if (contact1.isNotEmpty()) {
                val countryCode = countryCodeSpinner.selectedItem.toString().split(" ")[0]
                val fullNumber = "$countryCode${contact1.replace("\\s".toRegex(), "")}"
                showWhatsAppNotification(
                    fullNumber,
                    "👋 This is a test message to verify your emergency contact setup."
                )
            } else {
                Toast.makeText(this, "Enter Contact 1 number first!", Toast.LENGTH_SHORT).show()
            }
        }

        // 📝 Registration logic
        registerButton.setOnClickListener {
            val name = nameField.text.toString().trim()
            val phone = phoneField.text.toString().trim()
            val email = emailField.text.toString().trim()
            val contact1 = contact1Field.text.toString().trim()
            val contact2 = contact2Field.text.toString().trim()
            val shareWithAuthorities = shareCheckbox.isChecked
            val countryCode = countryCodeSpinner.selectedItem.toString().split(" ")[0]

            if (name.isEmpty() || phone.isEmpty() || email.isEmpty()) {
                Toast.makeText(this, "Please fill all required fields!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val fullPhone = "$countryCode${phone.replace("\\s".toRegex(), "")}"
            val fullContact1 =
                if (contact1.isNotEmpty()) "$countryCode${contact1.replace("\\s".toRegex(), "")}" else ""
            val fullContact2 =
                if (contact2.isNotEmpty()) "$countryCode${contact2.replace("\\s".toRegex(), "")}" else ""

            // 💾 Save user profile
            val userPref = getSharedPreferences("UserProfile", MODE_PRIVATE).edit()
            userPref.putString("userName", name)
            userPref.putString("phone", fullPhone)
            userPref.putString("email", email)
            userPref.putString("contact1", fullContact1)
            userPref.putString("contact2", fullContact2)
            userPref.putBoolean("shareWithAuthorities", shareWithAuthorities)
            userPref.putBoolean("isRegistered", true)
            userPref.apply()

            // 💾 Store emergency contacts
            val contactsPref = getSharedPreferences("EmergencyContacts", MODE_PRIVATE).edit()
            contactsPref.putString("contact1", fullContact1)
            contactsPref.putString("contact2", fullContact2)
            contactsPref.apply()

            Toast.makeText(this, "✅ Registration successful!", Toast.LENGTH_SHORT).show()

            val intent = Intent(this, MainActivity::class.java)
            intent.putExtra("username", name)
            startActivity(intent)
            finish()
        }
    }

    // ✅ Ask for permissions
    private fun requestAllPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.SEND_SMS,
            Manifest.permission.CALL_PHONE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(
                this,
                missing.toTypedArray(),
                REQUEST_ALL_PERMISSIONS
            )
        }
    }

    // ✅ Handle permission results
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_ALL_PERMISSIONS) {
            if (grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                Toast.makeText(this, "✅ All permissions granted!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "⚠️ Some permissions were denied.", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ✅ WhatsApp verification notification
    private fun showWhatsAppNotification(phoneNumber: String, message: String) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("https://wa.me/$phoneNumber?text=${Uri.encode(message)}")
            setPackage("com.whatsapp")
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "whatsapp_alerts"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "WhatsApp Alerts",
                NotificationManager.IMPORTANCE_HIGH
            )
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info) // fallback icon
            .setContentTitle("Emergency Contact Verification")
            .setContentText("Tap to send WhatsApp message to contact.")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(101, notification)
        Toast.makeText(this, "📩 Tap notification to open WhatsApp message", Toast.LENGTH_LONG)
            .show()
    }
}
