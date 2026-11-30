package com.zong.lifequest.notify

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.zong.lifequest.LifeQuestApp
import com.zong.lifequest.domain.PayOutcome
import com.zong.lifequest.domain.PayParser
import com.zong.lifequest.domain.looksLikeSalary
import com.zong.lifequest.domain.receive

/**
 * 카드사·은행·페이 앱의 알림을 읽어 결제와 입금을 가계부에 넣는다.
 * 모든 처리는 폰 안에서만 하고 어디로도 보내지 않는다.
 */
class PayListenerService : NotificationListenerService() {
    private val seen = LinkedHashSet<String>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        val ex = n.extras ?: return
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString()
        val all = listOfNotNull(title, text).joinToString(" ")
        if (all.isBlank()) return
        if (!allowed(pkg, title.orEmpty(), all)) return

        // 같은 알림이 고쳐져서 다시 오는 경우를 거른다
        val key = pkg + "|" + all.hashCode()
        synchronized(seen) {
            if (!seen.add(key)) return
            while (seen.size > 200) seen.remove(seen.first())
        }

        val label = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault("")
        val parsed = PayParser.parse(title, text, label) ?: return
        val store = LifeQuestApp.store(this)
        val now = System.currentTimeMillis()
        val outcome = store.updateWith { it.receive(parsed, now, now) }
        store.flush()
        val mode = store.value.settings.payAlert
        if (mode == com.zong.lifequest.domain.PayAlert.OFF) return
        if (outcome == PayOutcome.TRANSFER) {
            val t = store.value.pays.filter { it.kind == com.zong.lifequest.domain.PayKind.TRANSFER }.maxByOrNull { it.timeMillis } ?: return
            Notifier.transfer(this, t)
            return
        }
        val pay = store.value.pays.firstOrNull { it.id == now } ?: return
        when (outcome) {
            PayOutcome.NEW -> if (mode == com.zong.lifequest.domain.PayAlert.FULL) Notifier.payFull(this, pay, false) else Notifier.payNew(this, pay)
            // 자동 기록이어도 계좌를 아직 모르면 고르게 한다
            PayOutcome.AUTO -> if (mode == com.zong.lifequest.domain.PayAlert.FULL && !pay.acctSure && store.value.accounts.isNotEmpty()) Notifier.payFull(this, pay, false) else Notifier.payAuto(this, pay)
            PayOutcome.INCOME -> if (mode == com.zong.lifequest.domain.PayAlert.FULL) Notifier.payFull(this, pay, true) else Notifier.income(this, pay, store.value.looksLikeSalary(pay))
            else -> {}
        }
    }

    /**
     * 메신저와 문자는 친구가 보낸 '입금해 줘' 같은 말에 속지 않게 카드사·은행 표시가 있을 때만 읽는다.
     */
    private fun allowed(pkg: String, title: String, all: String): Boolean {
        val messenger = pkg in MESSENGERS
        if (!messenger) return true
        val finance = Regex("""카드|은행|뱅크|페이|증권|Web발신|승인""").containsMatchIn(if (pkg == KAKAO) title else all)
        return finance
    }

    companion object {
        private const val KAKAO = "com.kakao.talk"
        private val MESSENGERS = setOf(
            KAKAO, "com.samsung.android.messaging", "com.google.android.apps.messaging",
            "com.facebook.orca", "jp.naver.line.android", "org.telegram.messenger", "com.discord",
            "com.instagram.android",
        )
    }
}
