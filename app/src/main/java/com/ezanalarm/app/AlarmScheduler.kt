package com.ezanalarm.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object AlarmScheduler {
    private const val PREFS = "ezan_prefs"
    private const val KEY_DISTRICT = "district_index"
    private const val KEY_PRE_MINUTES = "pre_alert_minutes"

    const val REQ_EZAN = 1001
    const val REQ_PRE = 1003

    fun getDistrictIndex(ctx: Context): Int =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_DISTRICT, 0)

    fun setDistrictIndex(ctx: Context, idx: Int) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_DISTRICT, idx).apply()
        scheduleAll(ctx)
    }

    fun getPreAlertMinutes(ctx: Context): Int =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_PRE_MINUTES, 30)

    fun setPreAlertMinutes(ctx: Context, minutes: Int) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_PRE_MINUTES, minutes).apply()
        scheduleAll(ctx)
    }

    fun isPrayerEnabled(ctx: Context, name: String): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("enabled_$name", name != "Güneş")

    fun getNextPrayer(ctx: Context): Triple<String, Calendar, District> {
        val district = Districts.LIST[getDistrictIndex(ctx).coerceIn(0, Districts.LIST.lastIndex)]
        val now = Calendar.getInstance()

        for (dayOffset in 0..1) {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
            val times = PrayerTimes.calculate(cal, district.lat, district.lon).list()
            for ((name, hm) in times) {
                if (!isPrayerEnabled(ctx, name)) continue
                val target = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, hm.first)
                    set(Calendar.MINUTE, hm.second)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (target.after(now)) return Triple(name, target, district)
            }
        }
        val fallback = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        return Triple("İmsak", fallback, district)
    }

    private fun getNextPreAlert(ctx: Context, leadMinutes: Int): Triple<String, Calendar, District>? {
        if (leadMinutes <= 0) return null
        val district = Districts.LIST[getDistrictIndex(ctx).coerceIn(0, Districts.LIST.lastIndex)]
        val now = Calendar.getInstance()

        for (dayOffset in 0..1) {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
            val times = PrayerTimes.calculate(cal, district.lat, district.lon).list()
            for ((name, hm) in times) {
                if (!isPrayerEnabled(ctx, name)) continue
                val target = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, hm.first)
                    set(Calendar.MINUTE, hm.second)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    add(Calendar.MINUTE, -leadMinutes)
                }
                if (target.after(now)) return Triple(name, target, district)
            }
        }
        return null
    }

    fun scheduleAll(ctx: Context) {
        val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val showPi = PendingIntent.getActivity(
            ctx, 1002, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 1) Ana Ezan Alarmı (ezan_sesi + ardından ezan_duasi)
        val (ezanName, ezanTarget, district) = getNextPrayer(ctx)
        val ezanIntent = Intent(ctx, AlarmReceiver::class.java).apply {
            putExtra("prayer_name", ezanName)
            putExtra("district_name", district.name)
            putExtra("alarm_type", "ezan")
        }
        val ezanPi = PendingIntent.getBroadcast(
            ctx, REQ_EZAN, ezanIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(ezanTarget.timeInMillis, showPi), ezanPi)

        // 2) Vakit Öncesi Uyarı Alarmı (uyari_sesi - varsayılan 30 dk önce)
        val leadMinutes = getPreAlertMinutes(ctx)
        val cancelIntent = Intent(ctx, AlarmReceiver::class.java)
        val existingPrePi = PendingIntent.getBroadcast(
            ctx, REQ_PRE, cancelIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existingPrePi != null) alarmManager.cancel(existingPrePi)

        val pre = getNextPreAlert(ctx, leadMinutes)
        if (pre != null) {
            val (preName, preTarget, preDistrict) = pre
            val preIntent = Intent(ctx, AlarmReceiver::class.java).apply {
                putExtra("prayer_name", "$preName (${leadMinutes} dk kaldı)")
                putExtra("district_name", preDistrict.name)
                putExtra("alarm_type", "uyari")
            }
            val prePi = PendingIntent.getBroadcast(
                ctx, REQ_PRE, preIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(preTarget.timeInMillis, showPi), prePi)
        }
    }
}
