package com.ezanalarm.app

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

class SettingsActivity : AppCompatActivity() {
    private val preOptions = listOf(0, 5, 10, 15, 20, 30, 45, 60)
    private val preLabels = listOf(
        "Kapalı", "5 dk önce", "10 dk önce", "15 dk önce",
        "20 dk önce", "30 dk önce", "45 dk önce", "60 dk önce"
    )

    private val volOptions = listOf(0, 50, 70, 85, 100)
    private val volLabels = listOf(
        "Kapalı (Telefonun sesini kullan)",
        "%50 (Otomatik yükselt)",
        "%70 (Otomatik yükselt)",
        "%85 (Otomatik yükselt)",
        "%100 (En yüksek - önerilir)"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }

        val spinnerDistrict = findViewById<Spinner>(R.id.spinnerDistrict)
        spinnerDistrict.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, Districts.LIST.map { it.name }
        )
        spinnerDistrict.setSelection(AlarmScheduler.getDistrictIndex(this))
        spinnerDistrict.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                AlarmScheduler.setDistrictIndex(this@SettingsActivity, pos)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val spinnerPre = findViewById<Spinner>(R.id.spinnerPreAlert)
        spinnerPre.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, preLabels)
        val curPre = preOptions.indexOf(AlarmScheduler.getPreAlertMinutes(this)).let { if (it >= 0) it else 5 }
        spinnerPre.setSelection(curPre)
        spinnerPre.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                AlarmScheduler.setPreAlertMinutes(this@SettingsActivity, preOptions[pos])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val spinnerVol = findViewById<Spinner>(R.id.spinnerVolume)
        spinnerVol.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, volLabels)
        val curVol = volOptions.indexOf(AlarmScheduler.getAutoVolumePct(this)).let { if (it >= 0) it else 4 }
        spinnerVol.setSelection(curVol)
        spinnerVol.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                AlarmScheduler.setAutoVolumePct(this@SettingsActivity, volOptions[pos])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val checksContainer = findViewById<LinearLayout>(R.id.containerPrayers)
        AlarmScheduler.PRAYER_NAMES.forEach { name ->
            val cb = CheckBox(this).apply {
                text = name
                textSize = 18f
                isChecked = AlarmScheduler.isPrayerEnabled(this@SettingsActivity, name)
                setOnCheckedChangeListener { _, checked ->
                    AlarmScheduler.setPrayerEnabled(this@SettingsActivity, name, checked)
                }
            }
            checksContainer.addView(cb)
        }

        findViewById<Button>(R.id.btnTestEzan).setOnClickListener { startTest("ezan", "Test Ezan + Dua") }
        findViewById<Button>(R.id.btnTestDua).setOnClickListener { startTest("dua", "Test Ezan Duası") }
        findViewById<Button>(R.id.btnTestPre).setOnClickListener { startTest("uyari", "Test Uyarı") }

        findViewById<Button>(R.id.btnStop).setOnClickListener {
            startService(Intent(this, EzanService::class.java).apply { action = "STOP" })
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
            } else {
                Toast.makeText(this, "Bu Android sürümünde pil kısıtlaması yok.", Toast.LENGTH_SHORT).show()
            }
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
