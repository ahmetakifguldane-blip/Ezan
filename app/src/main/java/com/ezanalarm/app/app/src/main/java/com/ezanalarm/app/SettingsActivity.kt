package com.ezanalarm.app

import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.Locale

class SettingsActivity : AppCompatActivity() {
    private val preOptions = listOf(5, 10, 15, 20, 25, 30, 45, 60)
    private val preLabels = preOptions.map { "$it dk önce" }

    private val volOptions = listOf(0, 50, 70, 85, 100)
    private val volLabels = listOf(
        "Kapalı (Telefonun sesini kullan)",
        "%50 (Otomatik yükselt)", "%70 (Otomatik yükselt)",
        "%85 (Otomatik yükselt)", "%100 (En yüksek - önerilir)"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }

        // İlçe
        val spinnerDistrict = findViewById<Spinner>(R.id.spinnerDistrict)
        spinnerDistrict.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, Districts.LIST.map { it.name })
        spinnerDistrict.setSelection(AlarmScheduler.getDistrictIndex(this))
        spinnerDistrict.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                AlarmScheduler.setDistrictIndex(this@SettingsActivity, pos)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Her vakit için ayrı ses seçimi
        val container = findViewById<LinearLayout>(R.id.containerPrayers)
        AlarmScheduler.PRAYER_NAMES.forEach { name ->
            val label = TextView(this).apply {
                text = name
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setPadding(0, 14, 0, 2)
            }
            val sp = Spinner(this).apply {
                adapter = ArrayAdapter(
                    this@SettingsActivity,
                    android.R.layout.simple_spinner_dropdown_item,
                    AlarmScheduler.SOUND_LABELS
                )
                val curIdx = AlarmScheduler.SOUND_CODES.indexOf(AlarmScheduler.getPrayerSound(this@SettingsActivity, name))
                setSelection(if (curIdx >= 0) curIdx else 1)
                onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                        AlarmScheduler.setPrayerSound(this@SettingsActivity, name, AlarmScheduler.SOUND_CODES[pos])
                    }
                    override fun onNothingSelected(parent: AdapterView<*>?) {}
                }
            }
            container.addView(label)
            container.addView(sp)
        }

        // Vakitten önce uyarı (Aç/Kapa + dk)
        val cbPre = findViewById<CheckBox>(R.id.cbPreAlertEnabled)
        val spinnerPre = findViewById<Spinner>(R.id.spinnerPreAlert)
        cbPre.isChecked = AlarmScheduler.isPreAlertEnabled(this)
        spinnerPre.isEnabled = cbPre.isChecked
        cbPre.setOnCheckedChangeListener { _, checked ->
            AlarmScheduler.setPreAlertEnabled(this, checked)
            spinnerPre.isEnabled = checked
        }
        spinnerPre.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, preLabels)
        val curPre = preOptions.indexOf(AlarmScheduler.getPreAlertMinutes(this)).let { if (it >= 0) it else 5 }
        spinnerPre.setSelection(curPre)
        spinnerPre.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                AlarmScheduler.setPreAlertMinutes(this@SettingsActivity, preOptions[pos])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Gece Namazı (Aç/Kapa + Saat + Ses)
        val cbNight = findViewById<CheckBox>(R.id.cbNightEnabled)
        val btnNightTime = findViewById<Button>(R.id.btnNightTime)
        val spinnerNightSound = findViewById<Spinner>(R.id.spinnerNightSound)
        cbNight.isChecked = AlarmScheduler.isNightEnabled(this)
        fun updateNightLabel() {
            btnNightTime.text = String.format(
                Locale.getDefault(), "Saat: %02d:%02d (Değiştir)",
                AlarmScheduler.getNightHour(this), AlarmScheduler.getNightMin(this)
            )
        }
        updateNightLabel()
        cbNight.setOnCheckedChangeListener { _, checked -> AlarmScheduler.setNightEnabled(this, checked) }
        btnNightTime.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                AlarmScheduler.setNightTime(this, h, m)
                updateNightLabel()
            }, AlarmScheduler.getNightHour(this), AlarmScheduler.getNightMin(this), true).show()
        }
        spinnerNightSound.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, AlarmScheduler.NIGHT_SOUND_LABELS)
        val curNightIdx = AlarmScheduler.NIGHT_SOUND_CODES.indexOf(AlarmScheduler.getNightSound(this))
        spinnerNightSound.setSelection(if (curNightIdx >= 0) curNightIdx else 0)
        spinnerNightSound.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                AlarmScheduler.setNightSound(this@SettingsActivity, AlarmScheduler.NIGHT_SOUND_CODES[pos])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Otomatik Alarm Sesi
        val spinnerVol = findViewById<Spinner>(R.id.spinnerVolume)
        spinnerVol.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, volLabels)
        spinnerVol.setSelection(volOptions.indexOf(AlarmScheduler.getAutoVolumePct(this)).let { if (it >= 0) it else 4 })
        spinnerVol.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                AlarmScheduler.setAutoVolumePct(this@SettingsActivity, volOptions[pos])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Test Butonları
        findViewById<Button>(R.id.btnTestEzanDua).setOnClickListener { startTest("ezan_dua", "Test Ezan + Dua") }
        findViewById<Button>(R.id.btnTestEzan).setOnClickListener { startTest("ezan", "Test Ezan") }
        findViewById<Button>(R.id.btnTestEssaletuDua).setOnClickListener { startTest("essaletu_dua", "Test Essalâtü + Dua") }
        findViewById<Button>(R.id.btnTestEssaletu).setOnClickListener { startTest("essaletu", "Test Essalâtü") }
        findViewById<Button>(R.id.btnTestDua).setOnClickListener { startTest("dua", "Test Ezan Duası") }
        findViewById<Button>(R.id.btnTestPre).setOnClickListener { startTest("uyari", "Test Önceki Uyarı") }
        findViewById<Button>(R.id.btnStop).setOnClickListener {
            startService(Intent(this, EzanService::class.java).apply { action = "STOP" })
        }
        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val pm = getSystemService(POWER_SERVICE) as PowerManager
                if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:$packageName")
                    })
                } else Toast.makeText(this, "Pil kısıtlaması zaten kapalı!", Toast.LENGTH_SHORT).show()
            } else Toast.makeText(this, "Bu Android sürümünde pil kısıtlaması yok.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startTest(type: String, label: String) {
        val i = Intent(this, EzanService::class.java).apply {
            putExtra("prayer_name", label)
            putExtra("district_name", Districts.LIST[AlarmScheduler.getDistrictIndex(this@SettingsActivity)].name)
            putExtra("alarm_type", type)
        }
        ContextCompat.startForegroundService(this, i)
    }
}
