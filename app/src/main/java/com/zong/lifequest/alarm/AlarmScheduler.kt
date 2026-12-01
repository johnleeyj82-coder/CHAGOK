package com.zong.lifequest.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.zong.lifequest.LifeQuestApp
import com.zong.lifequest.MainActivity
import com.zong.lifequest.domain.Alarm
import com.zong.lifequest.domain.questsOn
import com.zong.lifequest.domain.isFailed
import com.zong.lifequest.notify.ReminderReceiver
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 알람 시계 모드(setAlarmClock)로 예약한다. 절전 모드와 방해 금지 모드에서도 제시간에 울리고,
 * 상태 표시줄에 다음 알람이 보인다.
 */
object AlarmScheduler {
    const val ACTION_FIRE = "com.zong.lifequest.ALARM_FIRE"
    const val EXTRA_ID = "alarm_id"
    const val EXTRA_SNOOZES = "snoozes"
    private const val PREFS = "alarm_sched"
    private const val SNOOZE_BASE = 100_000
    private const val REMINDER_RC = 900_000

    fun nextTrigger(a: Alarm, from: LocalDateTime = LocalDateTime.now()): LocalDateTime? {
        val today = from.toLocalDate()
        for (k in 0..7) {
            val d = today.plusDays(k.toLong())
            val t = d.atTime(a.hour, a.minute)
            if (!t.isAfter(from)) continue
            if (a.days.isEmpty() || d.dayOfWeek.value in a.days) return t
        }
        return null
    }

    private fun millis(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun firePi(ctx: Context, id: Int, snoozes: Int, rc: Int): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_ID, id).putExtra(EXTRA_SNOOZES, snoozes)
        return PendingIntent.getBroadcast(ctx, rc, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun showPi(ctx: Context): PendingIntent =
        PendingIntent.getActivity(
            ctx, 1, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, "alarm"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun canExact(ctx: Context): Boolean {
        val am = ctx.getSystemService(AlarmManager::class.java)
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
    }

    private fun setClock(ctx: Context, at: Long, pi: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        try {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, showPi(ctx)), pi)
        } catch (e: SecurityException) {
            // 정확한 알람 권한이 없으면 가능한 한 가깝게
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** 모든 알람을 다시 예약한다 (앱 시작, 부팅, 알람 수정 때) */
    fun scheduleAll(ctx: Context) {
        val s = LifeQuestApp.store(ctx).value
        val am = ctx.getSystemService(AlarmManager::class.java)
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val old = prefs.getStringSet("ids", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }
        for (id in old) am.cancel(firePi(ctx, id, 0, id))
        val now = LocalDateTime.now()
        val scheduled = HashSet<String>()
        for (a in s.alarms.filter { it.enabled }) {
            val t = nextTrigger(a, now) ?: continue
            setClock(ctx, millis(t), firePi(ctx, a.id, 0, a.id))
            scheduled += a.id.toString()
        }
        prefs.edit().putStringSet("ids", scheduled).apply()
        scheduleReminder(ctx)
        scheduleSettle(ctx)
    }

    /** 매달 정산일 저녁 8시 알림 하나를 예약한다 (울리면 다음 달 것을 다시 예약) */
    fun scheduleSettle(ctx: Context) {
        val s = LifeQuestApp.store(ctx).value
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            ctx, REMINDER_RC + 1, Intent(ctx, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_SETTLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.cancel(pi)
        val now = LocalDateTime.now()
        var at = now.toLocalDate().withDayOfMonth(s.settleDay.coerceIn(1, 28)).atTime(20, 0)
        if (!at.isAfter(now)) at = at.plusMonths(1)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(at), pi)
    }

    fun snooze(ctx: Context, id: Int, minutes: Int, snoozes: Int) {
        val at = System.currentTimeMillis() + minutes * 60_000L
        setClock(ctx, at, firePi(ctx, id, snoozes, SNOOZE_BASE + id))
    }

    fun cancelSnooze(ctx: Context, id: Int) {
        ctx.getSystemService(AlarmManager::class.java).cancel(firePi(ctx, id, 0, SNOOZE_BASE + id))
    }

    /** 다음 퀘스트 시작 10분 전 알림 하나만 예약한다. 울리면 그다음 것을 다시 예약 */
    fun scheduleReminder(ctx: Context) {
        val s = LifeQuestApp.store(ctx).value
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            ctx, REMINDER_RC, Intent(ctx, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.cancel(pi)
        if (!s.settings.questReminder) return
        val now = LocalDateTime.now()
        val nowMin = now.hour * 60 + now.minute
        for (k in 0..1) {
            val day = LocalDate.now().plusDays(k.toLong())
            val q = s.questsOn(day.toEpochDay())
                .filter { it.startMin != null && !it.wake && (k > 0 || it.startMin - 10 > nowMin) && !(k == 0 && (s.doneToday.containsKey(it.id) || s.isFailed(it.id))) }
                .minByOrNull { it.startMin!! } ?: continue
            val at = day.atStartOfDay().plusMinutes((q.startMin!! - 10).toLong().coerceAtLeast(0))
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(at), pi)
            return
        }
    }
}
