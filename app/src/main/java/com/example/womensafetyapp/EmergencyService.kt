package com.example.womensafetyapp

import android.Manifest
import android.annotation.SuppressLint
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.media.MediaPlayer
import android.net.Uri
import android.os.*
import android.telephony.PhoneStateListener
import android.telephony.SmsManager
import android.telephony.TelephonyManager
import android.util.Log
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*

class EmergencyService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private lateinit var fusedClient: FusedLocationProviderClient
    private var telephonyListener: PhoneStateListener? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
    }

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val trigger = intent?.getStringExtra("triggerSource") ?: "Unknown"
        safeToast("🚨 Emergency Triggered via $trigger!")
        Log.d("EmergencyService", "Emergency triggered from $trigger")

        // 1️⃣ Vibrate briefly
        vibrateContinuously(3000)

        // 2️⃣ Load saved contacts
        val sharedPref = getSharedPreferences("EmergencyContacts", Context.MODE_PRIVATE)
        val contact1 = sharedPref.getString("contact1", "")
        val contact2 = sharedPref.getString("contact2", "")
        val contact3 = sharedPref.getString("contact3", "") // if you add more later

        // 3️⃣ Fetch & send location immediately (to all)
        fetchAndSendLocation(listOf(contact1, contact2, contact3))

        // 4️⃣ Play siren before calling
        playAlarmSoundWithAutoStop(25000)

        // 5️⃣ After siren ends → make call to first available contact
        Handler(Looper.getMainLooper()).postDelayed({
            safeToast("📞 Siren ended — calling emergency contact...")

            val numberToCall = listOf(contact1, contact2, contact3).firstOrNull { !it.isNullOrEmpty() }
            if (!numberToCall.isNullOrEmpty()) {
                makeEmergencyCall(numberToCall)
                monitorCallState()
            } else {
                safeToast("⚠ No emergency contact found!")
            }
        }, 25000)

        return START_NOT_STICKY
    }

    /** 📞 Listen for call end → restart siren **/
    private fun monitorCallState() {
        val telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        telephonyListener = object : PhoneStateListener() {
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                when (state) {
                    TelephonyManager.CALL_STATE_OFFHOOK -> Log.d("EmergencyService", "📞 Call in progress")
                    TelephonyManager.CALL_STATE_IDLE -> {
                        Log.d("EmergencyService", "📴 Call ended — restarting siren")
                        safeToast("🔊 Call ended — siren reactivated!")
                        playAlarmSoundWithAutoStop(30000)
                        telephonyManager.listen(this, PhoneStateListener.LISTEN_NONE)
                        telephonyListener = null
                    }
                }
            }
        }
        telephonyManager.listen(telephonyListener, PhoneStateListener.LISTEN_CALL_STATE)
    }

    /** 🔊 Siren player **/
    private fun playAlarmSoundWithAutoStop(durationMillis: Long) {
        try {
            stopSiren()
            mediaPlayer = MediaPlayer.create(this, R.raw.police_siren)
            mediaPlayer?.isLooping = true
            mediaPlayer?.start()
            Log.d("EmergencyService", "🚨 Siren started")

            Handler(Looper.getMainLooper()).postDelayed({
                stopSiren()
                Log.d("EmergencyService", "⏹ Siren stopped after ${durationMillis / 1000}s")
            }, durationMillis)
        } catch (e: Exception) {
            Log.e("EmergencyService", "Siren error: ${e.message}")
        }
    }

    private fun stopSiren() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (e: Exception) {
            Log.e("EmergencyService", "Stop siren error: ${e.message}")
        }
    }

    /** 📍 Fetch location + send SMS + WhatsApp **/
    @SuppressLint("MissingPermission")
    private fun fetchAndSendLocation(contacts: List<String?>) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            safeToast("❌ Location permission not granted!")
            return
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
            .setMaxUpdates(1)
            .build()

        fusedClient.requestLocationUpdates(request, object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val location: Location = result.lastLocation ?: return
                val message =
                    "🚨 I need help! My live location: https://maps.google.com/?q=${location.latitude},${location.longitude}"

                contacts.forEach { contact ->
                    if (!contact.isNullOrEmpty()) {
                        sendEmergencySMS(contact, message)
                        sendWhatsAppMessage(contact, message)
                    }
                }
                safeToast("📍 Location sent successfully!")
                fusedClient.removeLocationUpdates(this)
            }
        }, Looper.getMainLooper())
    }

    /** 📩 SMS **/
    private fun sendEmergencySMS(phone: String, msg: String) {
        try {
            SmsManager.getDefault().sendTextMessage(phone, null, msg, null, null)
            Log.d("EmergencyService", "✅ SMS sent to $phone")
        } catch (e: Exception) {
            Log.e("EmergencyService", "SMS failed: ${e.message}")
        }
    }

    /** 💬 WhatsApp **/
    private fun sendWhatsAppMessage(phone: String, msg: String) {
        try {
            val formattedPhone = phone.replace("+", "").replace(" ", "")
            val uri = Uri.parse("https://wa.me/$formattedPhone?text=${Uri.encode(msg)}")

            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = uri
                setPackage("com.whatsapp") // explicitly use WhatsApp package
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }

            if (isAppInstalled("com.whatsapp")) {
                startActivity(intent)
                Log.d("EmergencyService", "💬 WhatsApp message intent sent to $formattedPhone")
            } else {
                safeToast("⚠ WhatsApp not installed!")
            }
        } catch (e: Exception) {
            Log.e("EmergencyService", "WhatsApp send error: ${e.message}")
        }
    }

    /** ✅ Helper to check if WhatsApp exists **/
    private fun isAppInstalled(packageName: String): Boolean {
        return try {
            packageManager.getPackageInfo(packageName, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    /** 📞 Call **/
    @SuppressLint("MissingPermission")
    private fun makeEmergencyCall(phone: String) {
        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE)
                != PackageManager.PERMISSION_GRANTED
            ) {
                safeToast("❌ CALL_PHONE permission not granted!")
                return
            }
            val callIntent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$phone")).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(callIntent)
            Log.d("EmergencyService", "📞 Calling $phone")
        } catch (e: Exception) {
            Log.e("EmergencyService", "Call error: ${e.message}")
        }
    }

    /** 🔔 Foreground Notification **/
    private fun startForegroundNotification() {
        val channelId = "emergency_channel"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "Emergency Alerts", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val notif = NotificationCompat.Builder(this, channelId)
            .setContentTitle("🚨 Guardian Active")
            .setContentText("Siren and alerts running")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()
        startForeground(1, notif)
    }

    /** 📳 Vibration **/
    private fun vibrateContinuously(duration: Long) {
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        val pattern = longArrayOf(0, 500, 300)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
        else
            @Suppress("DEPRECATION") vibrator.vibrate(pattern, 0)
        Handler(Looper.getMainLooper()).postDelayed({ vibrator.cancel() }, duration)
    }

    private fun safeToast(msg: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        stopSiren()
        val telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        telephonyListener?.let {
            telephonyManager.listen(it, PhoneStateListener.LISTEN_NONE)
        }
        telephonyListener = null
        super.onDestroy()
    }
}67