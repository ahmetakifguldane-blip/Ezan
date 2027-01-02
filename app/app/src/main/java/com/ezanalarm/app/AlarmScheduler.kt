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
    private const val KEY_PRE_ENABLED = "pre_alert_enabled"
    private const val KEY_PRE_MINUTES = "pre_alert_minutes"
    private const val KEY_VOLUME_PCT = "auto_volume_pct"
    private const val KEY_NIGHT_ENABLED = "night_enabled"
    private const val KEY_NIGHT_HOUR = "night_hour"
    private const val KEY_NIGHT_MIN = "night_min"
    private const val KEY_NIGHT_SOUND = "night_sound_mode"

    const val REQ_EZAN = 1001
    const val REQ_PRE = 1003
    const val REQ_NIGHT = 1005

    val PRAYER_NAMES = listOf("İmsak", "Güneş", "Öğle", "İkindi", "Akşam", "Yatsı")

    // Her vakit ve gece namazı için ortak ses seçenekleri
    val SOUND_CODES = listOf("off", "ezan_dua", "ezan", "essaletu_dua", "essaletu", "dua")
    val SOUND_LABELS = listOf(
        "Kapalı (Çalmasın)",
        "Ezan + Ezan Duası",
        "Ezan",
        "Essalâtü + Ezan Duası",
        "Essalâtü",
        "Sadece Ezan Duası"
    )

    // Gece namazı ses seçenekleri (Kapalı zaten üstteki kutucuktan kontrol ediliyor)
    val NIGHT_SOUND_CODES = listOf("dua", "ezan_dua", "ezan", "essaletu_dua", "essaletu")
    val NIGHT_SOUND_LABELS = listOf(
        "Sadece Ezan Duası",
        "Ezan + Ezan Duası",
        "Ezan",
        "Essalâtü + Ezan Duası",
        "Essalâtü"
    )

    fun piFlags(base: Int = PendingIntent.FLAG_UPDATE_CURRENT): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) base or PendingIntent.FLAG_IMMUTABLE else base

    fun getDistrictIndex(ctx: Context): Int =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_DISTRICT, 0)

    fun setDistrictIndex(ctx: Context, idx: Int) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_DISTRICT, idx).apply()
        scheduleAll(ctx)
    }

    fun isPreAlertEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_PRE_ENABLED, true)

    fun setPreAlertEnabled(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_PRE_ENABLED, enabled).apply()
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

    fun getPrayerSound(ctx: Context, name: String): String {
        val def = if (name == "Güneş") "off" else "ezan_dua"
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("sound_$name", def) ?: def
    }

    fun setPrayerSound(ctx: Context, name: String, code: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("sound_$name", code).apply()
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

    fun getNightSound(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_NIGHT_SOUND, "dua") ?: "dua"

    fun setNightSound(ctx: Context, code: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_NIGHT_SOUND, code).apply()
        scheduleAll(ctx)
    }

    fun getNextPrayer(ctx: Context): Triple<String, Calendar, District> {
        val district = Districts.LIST[getDistrictIndex(ctx).coerceIn(0, Districts.LIST.lastIndex)]
        val now = Calendar.getInstance()
        for (dayOffset in 0..1) {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
            val times = PrayerTimes.calculate(cal, district.lat, district.lon).list()
            for ((name, hm) in times) {
                if (getPrayerSound(ctx, name) == "off") continue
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
        if (!isPreAlertEnabled(ctx) || leadMinutes <= 0) return null
        val district = Districts.LIST[getDistrictIndex(ctx).coerceIn(0, Districts.LIST.lastIndex)]
        val now = Calendar.getInstance()
        for (dayOffset in 0..1) {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
            val times = PrayerTimes.calculate(cal, district.lat, district.lon).list()
            for ((name, hm) in times) {
                if (getPrayerSound(ctx, name) == "off") continue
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

        // 1) Sıradaki Vakit Alarmı (her vaktin kendi seçili sesiyle)
        val (nextName, nextTarget, district) = getNextPrayer(ctx)
        val nextSound = getPrayerSound(ctx, nextName)
        if (nextSound != "off") {
            val ezanIntent = Intent(ctx, AlarmReceiver::class.java).apply {
                putExtra("prayer_name", nextName)
                putExtra("district_name", district.name)
                putExtra("alarm_type", nextSound)
            }
            setExactAlarm(am, nextTarget.timeInMillis, showPi,
                PendingIntent.getBroadcast(ctx, REQ_EZAN, ezanIntent, piFlags()))
        }

        // 2) Vakit Öncesi Uyarı Alarmı (aç/kapa + ayarlanan dakika)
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

        // 3) Gece Namazı (Teheccüd) Alarmı (istediğin saat + istediğin ses)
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
                putExtra("alarm_type", getNightSound(ctx))
            }
            setExactAlarm(am, nightCal.timeInMillis, showPi,
                PendingIntent.getBroadcast(ctx, REQ_NIGHT, nightIntent, piFlags()))
        }

        LockScreenNotifier.update(ctx)
    }
}
