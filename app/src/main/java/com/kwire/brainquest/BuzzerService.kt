package com.kwire.brainquest

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat

/**
 * Checks today's quests. If they are not all done, rings a bell (alarm sound, loops)
 * until a parent types the parent code, all quests get done, or 30 minutes pass.
 */
class BuzzerService : Service() {

    companion object {
        const val ACTION_CHECK = "check"
        const val ACTION_RECHECK = "recheck"
        const val ACTION_STOP = "stop"
        const val CHANNEL = "quest_bell"
        const val NOTE_ID = 820
        private const val MAX_RING_MS = 30 * 60 * 1000L
        @Volatile var ringing = false
        @Volatile var lastDone = 0
        @Volatile var lastTotal = 0

        fun ensureChannel(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL) == null) {
                val ch = NotificationChannel(CHANNEL, "8 PM quest bell", NotificationManager.IMPORTANCE_HIGH)
                ch.description = "Rings at 8 PM if today's quests are not finished"
                ch.setSound(null, null)   // the service plays the bell itself
                nm.createNotificationChannel(ch)
            }
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var startedAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel(this)
        when (intent?.action) {
            ACTION_STOP -> { stopAll(); return START_NOT_STICKY }
            ACTION_RECHECK -> { if (ringing) checkNow() else stopIfIdle(); return START_NOT_STICKY }
        }
        goForeground(note("Checking today's quests…", "", false))
        checkNow()
        return START_NOT_STICKY
    }

    private fun stopIfIdle() { if (!ringing) { stopForegroundCompat(); stopSelf() } }

    private fun checkNow() {
        val code = Store.code(this)
        if (code == null) { stopAll(); return }
        Thread {
            val p = Api.todayProgress(code)
            main.post {
                if (p != null && p.second > 0 && p.first >= p.second) {
                    stopAll()                       // all quests done: no bell
                } else {
                    if (p != null) { lastDone = p.first; lastTotal = p.second }
                    if (!ringing) startRinging() else updateRingNote()
                }
            }
        }.start()
    }

    private fun ringText(): String =
        if (lastTotal > 0) "$lastDone of $lastTotal quests done. Finish them, or a parent must stop the bell."
        else "Today's quests are not finished. A parent must stop the bell."

    private fun startRinging() {
        ringing = true
        startedAt = System.currentTimeMillis()
        updateRingNote()
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@BuzzerService, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) { /* no sound available: the screen and vibration still work */ }
        try {
            val v = getSystemService(Vibrator::class.java)
            v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 500), 0))
        } catch (e: Exception) { }
        try {
            startActivity(Intent(this, BuzzerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { }
        main.postDelayed(tick, 60_000)
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!ringing) return
            if (System.currentTimeMillis() - startedAt > MAX_RING_MS) { stopAll(); return }
            checkNow()
            main.postDelayed(this, 60_000)
        }
    }

    private fun updateRingNote() {
        val n = note("⏰ Quest time! The bell is ringing", ringText(), true)
        getSystemService(NotificationManager::class.java)?.notify(NOTE_ID, n)
        goForeground(n)
    }

    private fun note(title: String, text: String, alarm: Boolean): Notification {
        val open = PendingIntent.getActivity(
            this, 3001, Intent(this, BuzzerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(if (alarm) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_STATUS)
        if (alarm) b.setFullScreenIntent(open, true)
        return b.build()
    }

    private fun goForeground(n: Notification) {
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTE_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(NOTE_ID, n)
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun stopAll() {
        ringing = false
        main.removeCallbacks(tick)
        try { player?.stop() } catch (e: Exception) { }
        try { player?.release() } catch (e: Exception) { }
        player = null
        try { getSystemService(Vibrator::class.java)?.cancel() } catch (e: Exception) { }
        getSystemService(NotificationManager::class.java)?.cancel(NOTE_ID)
        sendBroadcast(Intent(BuzzerActivity.ACTION_CLOSE).setPackage(packageName))
        stopForegroundCompat()
        stopSelf()
    }

    override fun onDestroy() {
        ringing = false
        main.removeCallbacks(tick)
        try { player?.release() } catch (e: Exception) { }
        try { getSystemService(Vibrator::class.java)?.cancel() } catch (e: Exception) { }
        super.onDestroy()
    }
}
