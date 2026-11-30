package com.zong.lifequest.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.zong.lifequest.MainActivity
import com.zong.lifequest.R
import com.zong.lifequest.domain.Alarm
import com.zong.lifequest.domain.Payment
import com.zong.lifequest.domain.Quest
import com.zong.lifequest.domain.fmtMin
import com.zong.lifequest.domain.won

object Notifier {
    const val CH_ALARM = "alarm"
    const val CH_PAY = "pay"
    const val CH_AUTO = "pay_auto"
    const val CH_QUEST = "quest"

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_ALARM, "알람", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "알람이 울릴 때"
            setSound(null, null) // 소리는 알람 서비스가 알람 음량으로 낸다
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        })
        nm.createNotificationChannel(NotificationChannel(CH_PAY, "결제·입금 분류", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "처음 보는 가게의 결제, 입금이 왔을 때 무시·보류·기록 버튼"
        })
        nm.createNotificationChannel(NotificationChannel(CH_AUTO, "자동 기록", NotificationManager.IMPORTANCE_LOW).apply {
            description = "기억해 둔 가게라서 자동으로 기록했을 때"
        })
        nm.createNotificationChannel(NotificationChannel(CH_QUEST, "퀘스트 시작 알림", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "퀘스트 시작 10분 전"
        })
    }

    private fun flags() = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun payNotifId(id: Long): Int = (id % 1_000_000).toInt() + 10_000

    private fun openApp(ctx: Context, rc: Int, extras: (Intent) -> Unit): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        extras(i)
        return PendingIntent.getActivity(ctx, rc, i, flags())
    }

    private fun action(ctx: Context, id: Long, act: String, label: String, rc: Int): Notification.Action {
        val i = Intent(ctx, PayActionReceiver::class.java).setAction(act).putExtra(PayActionReceiver.EXTRA_ID, id)
        return Notification.Action.Builder(null, label, PendingIntent.getBroadcast(ctx, rc, i, flags())).build()
    }

    /** 처음 보는 가게: 무시 · 보류 · 기록 */
    fun payNew(ctx: Context, p: Payment) {
        val nid = payNotifId(p.id)
        val rec = openApp(ctx, nid) { it.putExtra(MainActivity.EXTRA_PAY, p.id).putExtra(MainActivity.EXTRA_FROM_NOTICE, true) }
        val n = Notification.Builder(ctx, CH_PAY)
            .setSmallIcon(R.drawable.ic_stat_quest)
            .setContentTitle("${p.merchant} ${won(p.amount)}")
            .setContentText("${p.source} · 어디에 쓴 돈인가요?")
            .setContentIntent(rec)
            .setAutoCancel(true)
            .addAction(action(ctx, p.id, PayActionReceiver.ACT_IGNORE, "무시", nid + 1))
            .addAction(action(ctx, p.id, PayActionReceiver.ACT_HOLD, "보류", nid + 2))
            .addAction(Notification.Action.Builder(null, "기록", rec).build())
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(nid, n)
    }

    /**
     * 전체 화면 모드: 알람처럼 기록 창을 바로 띄운다.
     * '다른 앱 위에 표시'가 켜져 있으면 쓰던 앱 위로 곧장 열고,
     * 아니면 전체 화면 알림(잠금 화면에서는 바로 열림, 사용 중에는 위쪽 팝업)으로 띄운다.
     */
    fun payFull(ctx: Context, p: Payment, income: Boolean) {
        val nid = payNotifId(p.id)
        val i = PayActivity.intent(ctx, p.id, income)
        if (android.provider.Settings.canDrawOverlays(ctx)) {
            if (runCatching { ctx.startActivity(i) }.isSuccess) return
        }
        val full = PendingIntent.getActivity(ctx, nid, i, flags())
        val n = Notification.Builder(ctx, CH_PAY)
            .setSmallIcon(R.drawable.ic_stat_quest)
            .setContentTitle((if (income) "입금 " else "${p.merchant} ") + won(p.amount))
            .setContentText("눌러서 바로 기록")
            .setCategory(Notification.CATEGORY_REMINDER)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .setAutoCancel(true)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(nid, n)
    }

    fun payAuto(ctx: Context, p: Payment) {
        val nid = payNotifId(p.id)
        val open = openApp(ctx, nid) { it.putExtra(MainActivity.EXTRA_PAY, p.id).putExtra(MainActivity.EXTRA_FROM_NOTICE, false) }
        val n = Notification.Builder(ctx, CH_AUTO)
            .setSmallIcon(R.drawable.ic_stat_quest)
            .setContentTitle("${p.merchant} ${won(p.amount)}")
            .setContentText("${p.category}(으)로 자동 기록했어요. 다르면 눌러서 고쳐요")
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(60 * 60_000L)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(nid, n)
    }

    /** 내 계좌끼리 옮긴 돈: 분류할 필요 없이 알려만 준다 (먼저 뜬 '분류할까요' 알림을 덮어쓴다) */
    fun transfer(ctx: Context, p: Payment) {
        val nid = payNotifId(p.id)
        val open = openApp(ctx, nid) { it.putExtra(MainActivity.EXTRA_PAY, p.id).putExtra(MainActivity.EXTRA_FROM_NOTICE, false) }
        val n = Notification.Builder(ctx, CH_AUTO)
            .setSmallIcon(R.drawable.ic_stat_quest)
            .setContentTitle("이체 ${won(p.amount)}")
            .setContentText("${p.account} → ${p.toAccount} · 지출에서 뺐어요")
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(60 * 60_000L)
            .build()
        val nm = ctx.getSystemService(NotificationManager::class.java)
        // 짝이 된 반대쪽 거래 알림은 지운다 (그 거래 id 는 1~600초 사이로 가깝다)
        nm.activeNotifications.filter { it.notification.channelId == CH_PAY || it.notification.channelId == CH_AUTO }
            .filter { it.id != nid && it.notification.`when` in (p.timeMillis - 600_000)..(p.timeMillis + 600_000) && it.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.contains(won(p.amount)) == true }
            .forEach { nm.cancel(it.id) }
        nm.notify(nid, n)
    }

    fun income(ctx: Context, p: Payment, salary: Boolean) {
        val nid = payNotifId(p.id)
        val rec = openApp(ctx, nid) { it.putExtra(MainActivity.EXTRA_INCOME, p.id).putExtra(MainActivity.EXTRA_FROM_NOTICE, true) }
        val n = Notification.Builder(ctx, CH_PAY)
            .setSmallIcon(R.drawable.ic_stat_quest)
            .setContentTitle((if (salary) "월급 " else "입금 ") + won(p.amount))
            .setContentText("${p.source} · ${p.merchant}" + if (salary) " · 기록하면 나눠 담기 시작" else "")
            .setContentIntent(rec)
            .setAutoCancel(true)
            .addAction(action(ctx, p.id, PayActionReceiver.ACT_IGNORE, "무시", nid + 1))
            .addAction(action(ctx, p.id, PayActionReceiver.ACT_HOLD, "보류", nid + 2))
            .addAction(Notification.Action.Builder(null, "기록", rec).build())
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(nid, n)
    }

    fun cancel(ctx: Context, nid: Int) {
        ctx.getSystemService(NotificationManager::class.java).cancel(nid)
    }

    fun questSoon(ctx: Context, q: Quest, wonText: String) {
        val open = openApp(ctx, 7000 + q.id) { it.putExtra(MainActivity.EXTRA_TAB, "home") }
        val n = Notification.Builder(ctx, CH_QUEST)
            .setSmallIcon(R.drawable.ic_stat_quest)
            .setContentTitle("10분 뒤 시작 · ${q.title}")
            .setContentText(listOfNotNull(q.durationMin.takeIf { it > 0 }?.let { fmtMin(it) }, wonText, q.memo.ifBlank { null }).joinToString(" · "))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(7000 + q.id, n)
    }

    fun settle(ctx: Context, amount: Long) {
        val n = Notification.Builder(ctx, CH_QUEST)
            .setSmallIcon(R.drawable.ic_stat_quest)
            .setContentTitle("오늘은 저금통 정산일")
            .setContentText("${won(amount)}을 실제 계좌로 옮기고 '옮겼어요'를 눌러 주세요")
            .setContentIntent(openApp(ctx, 7998) { it.putExtra(MainActivity.EXTRA_TAB, "settle") })
            .setAutoCancel(true)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(7998, n)
    }

    fun missedAlarm(ctx: Context, a: Alarm) {
        val n = Notification.Builder(ctx, CH_QUEST)
            .setSmallIcon(R.drawable.ic_stat_quest)
            .setContentTitle("놓친 알람 · %d:%02d %s".format(a.hour, a.minute, a.name))
            .setContentText("10분 동안 울리다 멈췄어요")
            .setContentIntent(openApp(ctx, 7999) { it.putExtra(MainActivity.EXTRA_TAB, "alarm") })
            .setAutoCancel(true)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(7999, n)
    }
}
