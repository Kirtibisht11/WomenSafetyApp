package com.example.womensafetyapp

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.animation.AnimationUtils
import androidx.appcompat.app.AppCompatActivity
import com.example.womensafetyapp.databinding.ActivitySplashBinding

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // ✨ Load glowing animation for the welcome text
        val glowAnimation = AnimationUtils.loadAnimation(this, R.anim.glow_pulse)
        binding.tvWelcome.startAnimation(glowAnimation)

        // 🚀 Move to MainActivity after 3 seconds
        Handler(Looper.getMainLooper()).postDelayed({
            val intent = Intent(this, MainActivity::class.java)
            startActivity(intent)

            // 👇 Smooth fade transition between splash and main screen
            overridePendingTransition(R.anim.fade_in, R.anim.fade_out)

            // ✅ Close splash so user can't go back
            finish()
        }, 3000)
    }
}
