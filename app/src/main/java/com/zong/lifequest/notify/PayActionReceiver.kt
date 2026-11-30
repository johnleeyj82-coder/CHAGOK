package com.zong.lifequest.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zong.lifequest.LifeQuestApp
import com.zong.lifequest.domain.hold
import com.zong.lifequest.domain.ignore

/** 알림의 무시 · 보류 버튼 (기록은 앱을 열어 분류를 고른다) */
class PayActionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1)
        if (id < 0) return
        val store = LifeQuestApp.store(ctx)
        when (intent.action) {
            ACT_IGNORE -> store.update { it.ignore(id, fromNotice = true) }
            ACT_HOLD -> store.update { it.hold(id) }
        }
        store.flush()
        Notifier.cancel(ctx, Notifier.payNotifId(id))
    }

    companion object {
        const val EXTRA_ID = "pay_id"
        const val ACT_IGNORE = "com.zong.lifequest.pay.IGNORE"
        const val ACT_HOLD = "com.zong.lifequest.pay.HOLD"
    }
}
