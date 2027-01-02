package com.ezanalarm.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import kotlin.math.roundToInt

class EzanService : Service() {
    private var mediaPlayer: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var previousAlarmVol: Int? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") {
            stopSelf()
            return START_NOT_STICKY
        }

        val prayer = intent?.getStringExtra("prayer_name") ?: "Ezan Vakti"
        val district = intent?.getStringExtra("district_name") ?: "Sancaktepe (Yenidoğan)"
        val type = intent?.getStringExtra("alarm_type") ?: "ezan_dua"

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "EzanAlarm::WakeLock").apply {
            acquire(8 * 60 * 1000L)
        }

        applyAutoVolume()
        createChannel()

        val stopPi = PendingIntent.getService(
            this, 2001, Intent(this, EzanService::class.java).apply { action = "STOP" }, AlarmScheduler.piFlags()
        )
        val title = when (type) {
            "uyari" -> "Uyarı: $prayer"
            "dua" -> "$prayer • Ezan Duası"
            "essaletu" -> "$prayer • Essalâtü"
            "essaletu_dua" -> "$prayer • Essalâtü + Dua"
            "ezan" -> "$prayer • Ezan"
            else -> "$prayer • Ezan + Dua"
        }
        val notification = NotificationCompat.Builder(this, "ezan_channel")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(district)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_pause, "DURDUR", stopPi)
            .setOngoing(true)
            .build()

        startForeground(1, notification)

        when (type) {
            "uyari" -> playRaw(R.raw.uyari_sesi) { stopSelf() }
            "dua" -> playRaw(R.raw.ezan_duasi) { stopSelf() }
            "ezan" -> playRaw(R.raw.ezan_sesi) { stopSelf() }
            "essaletu" -> playRaw(R.raw.essaletu) { stopSelf() }
            "essaletu_dua" -> playRaw(R.raw.essaletu) {
                playRaw(R.raw.ezan_duasi) { stopSelf() }
            }
            else -> playRaw(R.raw.ezan_sesi) {
                playRaw(R.raw.ezan_duasi) { stopSelf() }
            }
        }
        return START_NOT_STICKY
    }

    private fun applyAutoVolume() {
        val pct = AlarmScheduler.getAutoVolumePct(this)
        if (pct <= 0) return
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            if (previousAlarmVol == null) {
                previousAlarmVol = am.getStreamVolume(AudioManager.STREAM_ALARM)
            }
            val targetVol = (maxVol * (pct / 100.0)).roundToInt().coerceIn(1, maxVol)
            am.setStreamVolume(AudioManager.STREAM_ALARM, targetVol, 0)
        } catch (_: Exception) {}
    }

    private fun restoreVolume() {
        val prev = previousAlarmVol ?: return
        try {
            (getSystemService(Context.AUDIO_SERVICE) as AudioManager)
                .setStreamVolume(AudioManager.STREAM_ALARM, prev, 0)
        } catch (_: Exception) {}
        previousAlarmVol = null
    }

    private fun playRaw(resId: Int, onFinished: () -> Unit) {
        try {
            mediaPlayer?.release()
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            val afd = resources.openRawResourceFd(resId)
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            mp.isLooping = false
            mp.setOnCompletionListener { onFinished() }
            mp.prepare()
            mp.start()
            mediaPlayer = mp
        } catch (_: Exception) {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                val mp = MediaPlayer()
                mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                mp.setDataSource(this, uri)
                mp.setOnCompletionListener { stopSelf() }
                mp.prepare()
                mp.start()
                mediaPlayer = mp
            } catch (_: Exception) { stopSelf() }
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel("ezan_channel", "Ezan Alarm Bildirimleri", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
    }

    override fun onDestroy() {
        mediaPlayer?.release()
        mediaPlayer = null
        restoreVolume()
        wakeLock?.let { if (it.isHeld) it.release() }
        LockScreenNotifier.update(this)
        super.onDestroy()
    }
}
