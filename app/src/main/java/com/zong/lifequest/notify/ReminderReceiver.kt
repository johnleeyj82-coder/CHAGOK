package com.zong.lifequest.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zong.lifequest.LifeQuestApp
import com.zong.lifequest.alarm.AlarmScheduler
import com.zong.lifequest.domain.questsOn
import com.zong.lifequest.domain.isFailed
import com.zong.lifequest.domain.toSettle
import com.zong.lifequest.domain.reward
import com.zong.lifequest.domain.won
import java.time.LocalTime

/** 퀘스트 시작 10분 전 알림 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val store = LifeQuestApp.store(ctx)
        store.tick()
        if (intent.action == ACTION_SETTLE) {
            val n = store.value.toSettle()
            if (n > 0) Notifier.settle(ctx, n)
            AlarmScheduler.scheduleSettle(ctx)
            return
        }
        val s = store.value
        val now = LocalTime.now().let { it.hour * 60 + it.minute }
        s.questsOn(s.today)
            .filter { q -> q.startMin != null && !q.wake && !s.doneToday.containsKey(q.id) && !s.isFailed(q.id) && q.startMin - now in 0..15 }
            .forEach { q -> Notifier.questSoon(ctx, q, "+" + won(s.reward(q).won)) }
        AlarmScheduler.scheduleReminder(ctx)
    }

    companion object {
        const val ACTION_SETTLE = "com.zong.lifequest.SETTLE"
    }
}
