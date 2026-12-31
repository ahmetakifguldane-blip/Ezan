package com.ezanalarm.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private lateinit var tvNext: TextView
    private lateinit var tvCountdown: TextView
    private lateinit var tvDistrict: TextView
    private lateinit var tvTimes: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            updateCountdown()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Eski Android 5.0 - 8.0 cihazlarda kilit ekranını uyandırmak için
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        setContentView(R.layout.activity_main)

        tvNext = findViewById(R.id.tvNext)
        tvCountdown = findViewById(R.id.tvCountdown)
        tvDistrict = findViewById(R.id.tvDistrict)
        tvTimes = findViewById(R.id.tvTimes)

        findViewById<Button>(R.id.btnStopMain).setOnClickListener {
            startService(Intent(this, EzanService::class.java).apply { action = "STOP" })
        }

        findViewById<Button>(R.id.btnOpenSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        AlarmScheduler.scheduleAll(this)
    }

    override fun onResume() {
        super.onResume()
        updateUI()
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    private fun updateUI() {
        val (nextName, nextCal, district) = AlarmScheduler.getNextPrayer(this)
        val hh = String.format(Locale.getDefault(), "%02d", nextCal.get(Calendar.HOUR_OF_DAY))
        val mm = String.format(Locale.getDefault(), "%02d", nextCal.get(Calendar.MINUTE))
        tvNext.text = "Sıradaki Vakit: $nextName ($hh:$mm)"
        tvDistrict.text = district.name

        val today = PrayerTimes.calculate(Calendar.getInstance(), district.lat, district.lon).list()
        tvTimes.text = today.joinToString("\n") { (n, hm) ->
            val mark = if (n == nextName) "▶ " else "   "
            String.format(Locale.getDefault(), "%s%-8s  %02d:%02d", mark, n, hm.first, hm.second)
        }
        LockScreenNotifier.update(this)
        updateCountdown()
    }

    private fun updateCountdown() {
        val (_, nextCal, _) = AlarmScheduler.getNextPrayer(this)
        val diffSec = ((nextCal.timeInMillis - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        val h = diffSec / 3600
        val m = (diffSec % 3600) / 60
        val s = diffSec % 60
        tvCountdown.text = String.format(Locale.getDefault(), "%02d:%02d:%02d", h, m, s)
    }
}
