package com.ezanalarm.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private lateinit var tvNext: TextView
    private lateinit var tvCountdown: TextView
    private lateinit var tvTimes: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val preOptions = listOf(0, 5, 10, 15, 20, 30, 45, 60)
    private val preLabels = listOf(
        "Kapalı", "5 dk önce", "10 dk önce", "15 dk önce",
        "20 dk önce", "30 dk önce", "45 dk önce", "60 dk önce"
    )

    private val ticker = object : Runnable {
        override fun run() {
            updateCountdown()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvNext = findViewById(R.id.tvNext)
        tvCountdown = findViewById(R.id.tvCountdown)
        tvTimes = findViewById(R.id.tvTimes)

        val spinnerDistrict = findViewById<Spinner>(R.id.spinnerDistrict)
        spinnerDistrict.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, Districts.LIST.map { it.name }
        )
        spinnerDistrict.setSelection(AlarmScheduler.getDistrictIndex(this))
        spinnerDistrict.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                AlarmScheduler.setDistrictIndex(this@MainActivity, pos)
                updateUI()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val spinnerPre = findViewById<Spinner>(R.id.spinnerPreAlert)
        spinnerPre.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, preLabels)
        val currentMin = AlarmScheduler.getPreAlertMinutes(this)
        val idx = preOptions.indexOf(currentMin).let { if (it >= 0) it else 5 }
        spinnerPre.setSelection(idx)
        spinnerPre.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                AlarmScheduler.setPreAlertMinutes(this@MainActivity, preOptions[pos])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        findViewById<Button>(R.id.btnTestEzan).setOnClickListener {
            val i = Intent(this, EzanService::class.java).apply {
                putExtra("prayer_name", "Test Ezan + Dua")
                putExtra("district_name", Districts.LIST[AlarmScheduler.getDistrictIndex(this@MainActivity)].name)
                putExtra("alarm_type", "ezan")
            }
            ContextCompat.startForegroundService(this, i)
        }

        findViewById<Button>(R.id.btnTestPre).setOnClickListener {
            val i = Intent(this, EzanService::class.java).apply {
                putExtra("prayer_name", "Test Uyarı")
                putExtra("district_name", Districts.LIST[AlarmScheduler.getDistrictIndex(this@MainActivity)].name)
                putExtra("alarm_type", "uyari")
            }
            ContextCompat.startForegroundService(this, i)
        }

        findViewById<Button>(R.id.btnStop).setOnClickListener {
            val i = Intent(this, EzanService::class.java).apply { action = "STOP" }
            startService(i)
        }

        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val pm = getSystemService(POWER_SERVICE) as PowerManager
                if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                    val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(i)
                } else {
                    Toast.makeText(this, "Pil kısıtlaması zaten kapalı!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        AlarmScheduler.scheduleAll(this)
        updateUI()
    }

    override fun onResume() {
        super.onResume()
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

        val today = PrayerTimes.calculate(Calendar.getInstance(), district.lat, district.lon).list()
        tvTimes.text = today.joinToString("\n") { (n, hm) ->
            String.format(Locale.getDefault(), "%-8s  %02d:%02d", n, hm.first, hm.second)
        }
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
