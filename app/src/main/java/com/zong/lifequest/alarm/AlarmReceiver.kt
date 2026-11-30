package com.zong.lifequest.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.zong.lifequest.LifeQuestApp
import com.zong.lifequest.domain.alarmFired

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != AlarmScheduler.ACTION_FIRE) return
        val id = intent.getIntExtra(AlarmScheduler.EXTRA_ID, -1)
        val snoozes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZES, 0)
        val store = LifeQuestApp.store(ctx)
        val alarm = store.value.alarms.firstOrNull { it.id == id } ?: return
        if (!alarm.enabled && snoozes == 0) return
        if (snoozes == 0) { store.update { it.alarmFired(id) }; store.flush() }
        val svc = Intent(ctx, AlarmService::class.java)
            .setAction(AlarmService.ACTION_START)
            .putExtra(AlarmScheduler.EXTRA_ID, id)
            .putExtra(AlarmScheduler.EXTRA_SNOOZES, snoozes)
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(svc) else ctx.startService(svc)
        // 반복 알람은 다음 번을 바로 예약
        AlarmScheduler.scheduleAll(ctx)
    }
}
