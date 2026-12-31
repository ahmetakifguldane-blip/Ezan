package com.ezanalarm.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat

class EzanService : Service() {
    private var mediaPlayer: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") {
            stopSelf()
            return START_NOT_STICKY
        }

        val prayer = intent?.getStringExtra("prayer_name") ?: "Ezan Vakti"
        val district = intent?.getStringExtra("district_name") ?: "Sancaktepe (Yenidoğan)"
        val type = intent?.getStringExtra("alarm_type") ?: "ezan"

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "EzanAlarm::WakeLock").apply {
            acquire(8 * 60 * 1000L)
        }

        createChannel()
        val stopIntent = Intent(this, EzanService::class.java).apply { action = "STOP" }
        val stopPi = PendingIntent.getService(
            this, 2001, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (type == "uyari") "Uyarı: $prayer" else "$prayer Vakti"
        val notification = NotificationCompat.Builder(this, "ezan_channel")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(district)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .addAction(android.R.drawable.ic_media_pause, "DURDUR", stopPi)
            .setOngoing(true)
            .build()

        startForeground(1, notification)

        if (type == "uyari") {
            playRaw(R.raw.uyari_sesi, onFinished = { stopSelf() })
        } else {
            // Önce ezan okunur, biter bitmez otomatik dua okunur
            playRaw(R.raw.ezan_sesi, onFinished = {
                playRaw(R.raw.ezan_duasi, onFinished = { stopSelf() })
            })
        }
        return START_NOT_STICKY
    }

    private fun playRaw(resId: Int, onFinished: () -> Unit) {
        try {
            mediaPlayer?.release()
            val mp = MediaPlayer()
            val audioAttr = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            mp.setAudioAttributes(audioAttr)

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
                mp.setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
                )
                mp.setDataSource(this, uri)
                mp.setOnCompletionListener { stopSelf() }
                mp.prepare()
                mp.start()
                mediaPlayer = mp
            } catch (_: Exception) {
                stopSelf()
            }
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                "ezan_channel",
                "Ezan Alarm Bildirimleri",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(null, null)
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(ch)
        }
    }

    override fun onDestroy() {
        mediaPlayer?.release()
        mediaPlayer = null
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }
}
