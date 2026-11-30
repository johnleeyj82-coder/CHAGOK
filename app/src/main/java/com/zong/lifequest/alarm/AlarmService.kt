package com.zong.lifequest.alarm

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.zong.lifequest.LifeQuestApp
import com.zong.lifequest.MainActivity
import com.zong.lifequest.R
import com.zong.lifequest.domain.Alarm
import com.zong.lifequest.domain.SoundKind
import com.zong.lifequest.domain.completeWake
import com.zong.lifequest.domain.won
import com.zong.lifequest.notify.Notifier

/**
 * 알람이 울리는 동안 살아 있는 서비스. 알람 음량(USAGE_ALARM)으로 소리를 내고,
 * 잠금 화면 위에 울리는 화면(AlarmActivity)을 띄운다.
 */
class AlarmService : Service() {
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wake: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private var rampStep = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> start(intent.getIntExtra(AlarmScheduler.EXTRA_ID, -1), intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZES, 0))
            ACTION_DISMISS -> dismiss()
            ACTION_SNOOZE -> snooze()
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun start(id: Int, snoozes: Int) {
        // startForegroundService 로 시작했으니 무슨 일이 있어도 먼저 startForeground 를 부른다
        val alarm = LifeQuestApp.store(this).value.alarms.firstOrNull { it.id == id } ?: Alarm(id, 0, 0, name = "알람")
        stopSound()
        current = Ringing(alarm, snoozes)
        val notif = buildNotification(alarm)
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(NOTIF_ID, notif)
        if (LifeQuestApp.store(this).value.alarms.none { it.id == id }) { finish(); return }

        wake = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "lifequest:alarm").apply { acquire(11 * 60_000L) }
        playSound(alarm)
        if (alarm.vibrate) vibrate()
        // 화면이 켜져 있으면 전체 화면 알림 대신 바로 띄워 본다
        runCatching { startActivity(ringIntent(this).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        // 10분 동안 아무것도 안 누르면 멈춘다
        handler.postDelayed({ timeout() }, 10 * 60_000L)
    }

    private fun buildNotification(a: Alarm): Notification {
        val full = PendingIntent.getActivity(this, 10, ringIntent(this), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val off = PendingIntent.getService(this, 11, Intent(this, AlarmService::class.java).setAction(ACTION_DISMISS), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val snz = PendingIntent.getService(this, 12, Intent(this, AlarmService::class.java).setAction(ACTION_SNOOZE), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = Notification.Builder(this, Notifier.CH_ALARM)
            .setSmallIcon(R.drawable.ic_stat_quest)
            .setContentTitle("%d:%02d %s".format(a.hour, a.minute, a.name))
            .setContentText("눌러서 알람 화면 열기")
            .setCategory(Notification.CATEGORY_ALARM)
            .setOngoing(true)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .addAction(Notification.Action.Builder(null, "해제", off).build())
        if (a.snoozeMin > 0) b.addAction(Notification.Action.Builder(null, "${a.snoozeMin}분 뒤 다시", snz).build())
        return b.build()
    }

    private fun playSound(a: Alarm) {
        val target = a.volume.coerceIn(10, 100) / 100f
        val uri: Uri = a.soundUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        fun open(u: Uri): MediaPlayer? = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(this@AlarmService, u)
                isLooping = true
                prepare()
            }
        }.getOrNull()
        // Spotify 는 아직 연결 전이라 기본 소리로 울린다. 파일을 못 열어도 기본 소리로
        val p = (if (a.sound == SoundKind.SPOTIFY) null else open(uri))
            ?: open(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
            ?: return
        player = p
        if (a.ramp) {
            rampStep = 0
            p.setVolume(target * 0.1f, target * 0.1f)
            val tick = object : Runnable {
                override fun run() {
                    rampStep++
                    val v = target * (0.1f + 0.9f * (rampStep / 30f).coerceAtMost(1f))
                    runCatching { player?.setVolume(v, v) }
                    if (rampStep < 30) handler.postDelayed(this, 1000)
                }
            }
            handler.postDelayed(tick, 1000)
        } else p.setVolume(target, target)
        p.start()
    }

    private fun vibrate() {
        val v = if (Build.VERSION.SDK_INT >= 31) (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        else @Suppress("DEPRECATION") (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
        vibrator = v
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
        @Suppress("DEPRECATION")
        v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 500, 600, 1200), 0), attrs)
    }

    private fun stopSound() {
        handler.removeCallbacksAndMessages(null)
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun finish() {
        stopSound()
        runCatching { if (wake?.isHeld == true) wake?.release() }
        current = null
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true)
        stopSelf()
    }

    private fun dismiss() {
        val r = current
        if (r != null) {
            AlarmScheduler.cancelSnooze(this, r.alarm.id)
            if (r.alarm.wakeQuest) {
                val store = LifeQuestApp.store(this)
                val g = store.updateWith { it.completeWake(r.snoozes, java.time.LocalTime.now().let { t -> t.hour * 60 + t.minute }) }
                if (g.xp > 0) {
                    store.update { it.copy(inbox = it.inbox + "기상 퀘스트 완료 · +${g.xp} EXP · +${won(g.won)}" + if (r.snoozes > 0) " (다시 울림 ${r.snoozes}번)" else "") }
                }
                store.flush()
            }
        }
        finish()
        sendBroadcast(Intent(ACTION_CLOSED).setPackage(packageName))
    }

    private fun snooze() {
        val r = current
        if (r != null && r.alarm.snoozeMin > 0) AlarmScheduler.snooze(this, r.alarm.id, r.alarm.snoozeMin, r.snoozes + 1)
        finish()
        sendBroadcast(Intent(ACTION_CLOSED).setPackage(packageName))
    }

    private fun timeout() {
        val r = current
        finish()
        if (r != null) Notifier.missedAlarm(this, r.alarm)
        sendBroadcast(Intent(ACTION_CLOSED).setPackage(packageName))
    }

    override fun onDestroy() {
        stopSound()
        runCatching { if (wake?.isHeld == true) wake?.release() }
        super.onDestroy()
    }

    data class Ringing(val alarm: Alarm, val snoozes: Int)

    companion object {
        const val ACTION_START = "com.zong.lifequest.alarm.START"
        const val ACTION_DISMISS = "com.zong.lifequest.alarm.DISMISS"
        const val ACTION_SNOOZE = "com.zong.lifequest.alarm.SNOOZE"
        const val ACTION_CLOSED = "com.zong.lifequest.alarm.CLOSED"
        const val NOTIF_ID = 4242

        @Volatile var current: Ringing? = null

        fun ringIntent(ctx: Context): Intent = Intent(ctx, AlarmActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION)

        fun send(ctx: Context, action: String) {
            ctx.startService(Intent(ctx, AlarmService::class.java).setAction(action))
        }

        @Suppress("unused")
        private fun openApp(ctx: Context) = Intent(ctx, MainActivity::class.java)
    }
}
