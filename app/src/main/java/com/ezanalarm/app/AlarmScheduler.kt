package com.ezanalarm.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object AlarmScheduler {
    private const val PREFS = "ezan_prefs"
    private const val KEY_DISTRICT = "district_index"
    private const val KEY_PRE_MINUTES = "pre_alert_minutes"
    private const val KEY_VOLUME_PCT = "auto_volume_pct"
    private const val KEY_MAIN_SOUND = "main_sound_mode" // "ezan" | "essaletu"
    private const val KEY_NIGHT_ENABLED = "night_enabled"
    private const val KEY_NIGHT_HOUR = "night_hour"
    private const val KEY_NIGHT_MIN = "night_min"

    const val REQ_EZAN = 1001
    const val REQ_PRE = 1003
    const val REQ_NIGHT = 1005

    val PRAYER_NAMES = listOf("İmsak", "Güneş", "Öğle", "İkindi", "Akşam", "Yatsı")

    fun piFlags(base: Int = PendingIntent.FLAG_UPDATE_CURRENT): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) base or PendingIntent.FLAG_IMMUTABLE else base

    fun getDistrictIndex(ctx: Context): Int =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_DISTRICT, 0)

    fun setDistrictIndex(ctx: Context, idx: Int) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_DISTRICT, idx).apply()
        scheduleAll(ctx)
    }

    fun getPreAlertMinutes(ctx: Context): Int =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_PRE_MINUTES, 30)

    fun setPreAlertMinutes(ctx: Context, minutes: Int) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_PRE_MINUTES, minutes).apply()
        scheduleAll(ctx)
    }

    fun getAutoVolumePct(ctx: Context): Int =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_VOLUME_PCT, 100)

    fun setAutoVolumePct(ctx: Context, pct: Int) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_VOLUME_PCT, pct).apply()
    }

    fun getMainSoundMode(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_MAIN_SOUND, "ezan") ?: "ezan"

    fun setMainSoundMode(ctx: Context, mode: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_MAIN_SOUND, mode).apply()
        scheduleAll(ctx)
    }

    fun isNightEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_NIGHT_ENABLED, true)

    fun setNightEnabled(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_NIGHT_ENABLED, enabled).apply()
        scheduleAll(ctx)
    }

    fun getNightHour(ctx: Context): Int =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_NIGHT_HOUR, 3)

    fun getNightMin(ctx: Context): Int =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_NIGHT_MIN, 30)

    fun setNightTime(ctx: Context, hour: Int, minute: Int) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_NIGHT_HOUR, hour).putInt(KEY_NIGHT_MIN, minute).apply()
        scheduleAll(ctx)
    }

    fun isPrayerEnabled(ctx: Context, name: String): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("enabled_$name", name != "Güneş")

    fun setPrayerEnabled(ctx: Context, name: String, enabled: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("enabled_$name", enabled).apply()
        scheduleAll(ctx)
    }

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
        return Triple("İmsak", Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }, district)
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

    private fun setExactAlarm(am: AlarmManager, triggerMs: Long, showPi: PendingIntent, pi: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerMs, showPi), pi)
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            }
        } catch (_: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        }
    }

    fun scheduleAll(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val showPi = PendingIntent.getActivity(ctx, 1002, Intent(ctx, MainActivity::class.java), piFlags())

        val (ezanName, ezanTarget, district) = getNextPrayer(ctx)
        val mainMode = getMainSoundMode(ctx)
        val ezanIntent = Intent(ctx, AlarmReceiver::class.java).apply {
            putExtra("prayer_name", ezanName)
            putExtra("district_name", district.name)
            putExtra("alarm_type", mainMode)
        }
        setExactAlarm(am, ezanTarget.timeInMillis, showPi,
            PendingIntent.getBroadcast(ctx, REQ_EZAN, ezanIntent, piFlags()))

        val existingPrePi = PendingIntent.getBroadcast(
            ctx, REQ_PRE, Intent(ctx, AlarmReceiver::class.java), piFlags(PendingIntent.FLAG_NO_CREATE)
        )
        if (existingPrePi != null) am.cancel(existingPrePi)

        val leadMinutes = getPreAlertMinutes(ctx)
        val pre = getNextPreAlert(ctx, leadMinutes)
        if (pre != null) {
            val (preName, preTarget, preDistrict) = pre
            val preIntent = Intent(ctx, AlarmReceiver::class.java).apply {
                putExtra("prayer_name", "$preName ($leadMinutes dk kaldı)")
                putExtra("district_name", preDistrict.name)
                putExtra("alarm_type", "uyari")
            }
            setExactAlarm(am, preTarget.timeInMillis, showPi,
                PendingIntent.getBroadcast(ctx, REQ_PRE, preIntent, piFlags()))
        }

        val existingNightPi = PendingIntent.getBroadcast(
            ctx, REQ_NIGHT, Intent(ctx, AlarmReceiver::class.java), piFlags(PendingIntent.FLAG_NO_CREATE)
        )
        if (existingNightPi != null) am.cancel(existingNightPi)

        if (isNightEnabled(ctx)) {
            val nightCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, getNightHour(ctx))
                set(Calendar.MINUTE, getNightMin(ctx))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (!after(Calendar.getInstance())) add(Calendar.DAY_OF_YEAR, 1)
            }
            val nightIntent = Intent(ctx, AlarmReceiver::class.java).apply {
                putExtra("prayer_name", "Gece Namazı (Teheccüd)")
                putExtra("district_name", district.name)
                putExtra("alarm_type", "dua")
            }
            setExactAlarm(am, nightCal.timeInMillis, showPi,
                PendingIntent.getBroadcast(ctx, REQ_NIGHT, nightIntent, piFlags()))
        }

        LockScreenNotifier.update(ctx)
    }
}
