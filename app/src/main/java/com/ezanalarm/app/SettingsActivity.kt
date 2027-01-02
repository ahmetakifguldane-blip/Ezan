package com.ezanalarm.app

import android.app.TimePickerDialog
import android.content.Intent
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
    private val preOptions = listOf(0, 5, 10, 15, 20, 30, 45, 60)
    private val preLabels = listOf(
        "Kapalı (Çalmasın)", "5 dk önce", "10 dk önce", "15 dk önce",
        "20 dk önce", "30 dk önce", "45 dk önce", "60 dk önce"
    )
    private val soundModes = listOf("ezan", "essaletu")
    private val soundLabels = listOf("Ezan + Dua (Ezan3)", "Essalâtü Hayrun Minen Nevm")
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

        val spinnerDistrict = findViewById<Spinner>(R.id.spinnerDistrict)
        spinnerDistrict.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, Districts.LIST.map { it.name })
        spinnerDistrict.setSelection(AlarmScheduler.getDistrictIndex(this))
        spinnerDistrict.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                AlarmScheduler.setDistrictIndex(this@SettingsActivity, pos)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val spinnerSound = findViewById<Spinner>(R.id.spinnerMainSound)
        spinnerSound.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, soundLabels)
        spinnerSound.setSelection(soundModes.indexOf(AlarmScheduler.getMainSoundMode(this)).coerceAtLeast(0))
        spinnerSound.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                AlarmScheduler.setMainSoundMode(this@SettingsActivity, soundModes[pos])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val spinnerPre = findViewById<Spinner>(R.id.spinnerPreAlert)
        spinnerPre.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, preLabels)
        spinnerPre.setSelection(preOptions.indexOf(AlarmScheduler.getPreAlertMinutes(this)).let { if (it >= 0) it else 5 })
        spinnerPre.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                AlarmScheduler.setPreAlertMinutes(this@SettingsActivity, preOptions[pos])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val cbNight = findViewById<CheckBox>(R.id.cbNightEnabled)
        val btnNightTime = findViewById<Button>(R.id.btnNightTime)
        cbNight.isChecked = AlarmScheduler.isNightEnabled(this)
        fun updateNightLabel() {
            btnNightTime.text = String.format(
                Locale.getDefault(), "Gece Alarmı Saati: %02d:%02d (Değiştir)",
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

        val spinnerVol = findViewById<Spinner>(R.id.spinnerVolume)
        spinnerVol.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, volLabels)
        spinnerVol.setSelection(volOptions.indexOf(AlarmScheduler.getAutoVolumePct(this)).let { if (it >= 0) it else 4 })
        spinnerVol.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                AlarmScheduler.setAutoVolumePct(this@SettingsActivity, volOptions[pos])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val checksContainer = findViewById<LinearLayout>(R.id.containerPrayers)
        AlarmScheduler.PRAYER_NAMES.forEach { name ->
            checksContainer.addView(CheckBox(this).apply {
                text = name
                textSize = 18f
                isChecked = AlarmScheduler.isPrayerEnabled(this@SettingsActivity, name)
                setOnCheckedChangeListener { _, checked -> AlarmScheduler.setPrayerEnabled(this@SettingsActivity, name, checked) }
            })
        }

        findViewById<Button>(R.id.btnTestEzan).setOnClickListener { startTest("ezan", "Test Ezan + Dua") }
        findViewById<Button>(R.id.btnTestEssaletu).setOnClickListener { startTest("essaletu", "Test Essalâtü") }
        findViewById<Button>(R.id.btnTestDua).setOnClickListener { startTest("dua", "Test Ezan Duası") }
        findViewById<Button>(R.id.btnTestPre).setOnClickListener { startTest("uyari", "Test Uyarı") }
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
