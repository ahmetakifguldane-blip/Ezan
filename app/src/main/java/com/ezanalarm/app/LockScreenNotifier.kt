package com.ezanalarm.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import java.util.Calendar
import java.util.Locale

object LockScreenNotifier {
    private const val CHANNEL_ID = "ezan_lockscreen_channel"
    private const val NOTIF_ID = 777

    fun update(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Kilit Ekranı Vakit Kartı",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(ch)
        }

        val (nextName, nextCal, district) = AlarmScheduler.getNextPrayer(ctx)
        val today = PrayerTimes.calculate(Calendar.getInstance(), district.lat, district.lon).list()
        val nextTimeStr = String.format(
            Locale.getDefault(), "%02d:%02d",
            nextCal.get(Calendar.HOUR_OF_DAY), nextCal.get(Calendar.MINUTE)
        )

        val rv = RemoteViews(ctx.packageName, R.layout.notif_lockscreen)
        rv.setTextViewText(R.id.nvTitle, "$nextName  $nextTimeStr  •  ${district.name}")

        val remainingMs = (nextCal.timeInMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            rv.setViewVisibility(R.id.nvChrono, View.VISIBLE)
            rv.setViewVisibility(R.id.nvRemainFallback, View.GONE)
            rv.setChronometerCountDown(R.id.nvChrono, true)
            rv.setChronometer(R.id.nvChrono, SystemClock.elapsedRealtime() + remainingMs, "%s", true)
        } else {
            rv.setViewVisibility(R.id.nvChrono, View.GONE)
            rv.setViewVisibility(R.id.nvRemainFallback, View.VISIBLE)
            val totalMin = remainingMs / 60000L
            rv.setTextViewText(R.id.nvRemainFallback, "${totalMin / 60} sa ${totalMin % 60} dk")
        }

        val ids = listOf(
            R.id.nvT0, R.id.nvT1, R.id.nvT2,
            R.id.nvT3, R.id.nvT4, R.id.nvT5
        )
        val shortLabels = listOf("İmsak", "Güneş", "Öğle", "İkindi", "Akşam", "Yatsı")
        today.forEachIndexed { idx, (name, hm) ->
            val timeStr = String.format(Locale.getDefault(), "%02d:%02d", hm.first, hm.second)
            rv.setTextViewText(ids[idx], "${shortLabels[idx]}\n$timeStr")
            if (name == nextName) {
                rv.setTextColor(ids[idx], Color.parseColor("#FFFFFF"))
                rv.setInt(ids[idx], "setBackgroundColor", Color.parseColor("#2D6A4F"))
            } else {
                rv.setTextColor(ids[idx], Color.parseColor("#1B4332"))
                rv.setInt(ids[idx], "setBackgroundColor", Color.TRANSPARENT)
            }
        }

        val openPi = PendingIntent.getActivity(
            ctx, 3001, Intent(ctx, MainActivity::class.java), AlarmScheduler.piFlags()
        )

        val notif = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setCustomContentView(rv)
            .setCustomBigContentView(rv)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPi)
            .build()

        nm.notify(NOTIF_ID, notif)
    }
}
