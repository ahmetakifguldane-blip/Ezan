package com.ezanalarm.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayer = intent.getStringExtra("prayer_name") ?: "Ezan Vakti"
        val district = intent.getStringExtra("district_name") ?: "Sancaktepe (Yenidoğan)"
        val type = intent.getStringExtra("alarm_type") ?: "ezan_dua"

        val serviceIntent = Intent(context, EzanService::class.java).apply {
            putExtra("prayer_name", prayer)
            putExtra("district_name", district)
            putExtra("alarm_type", type)
        }
        ContextCompat.startForegroundService(context, serviceIntent)
        AlarmScheduler.scheduleAll(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AlarmScheduler.scheduleAll(context)
    }
}
