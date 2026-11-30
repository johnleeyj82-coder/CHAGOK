package com.zong.lifequest.alarm

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.zong.lifequest.LifeQuestApp
import com.zong.lifequest.MainActivity
import com.zong.lifequest.domain.Alarm
import com.zong.lifequest.ui.RingScreen
import com.zong.lifequest.ui.theme.LifeQuestTheme

/** 잠금 화면 위에 뜨는 알람 화면. 미션 없이 해제 버튼 하나 */
class AlarmActivity : ComponentActivity() {
    private val closed = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { finish() }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        @Suppress("DEPRECATION")
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)

        val preview = intent.getBooleanExtra(EXTRA_PREVIEW, false)
        val store = LifeQuestApp.store(this)
        val alarm: Alarm = if (preview) previewAlarm ?: store.value.alarms.firstOrNull() ?: Alarm(0, 7, 0)
        else AlarmService.current?.alarm ?: run { finish(); return }

        val f = IntentFilter(AlarmService.ACTION_CLOSED)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(closed, f, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(closed, f)

        setContent {
            LifeQuestTheme {
                RingScreen(
                    alarm = alarm,
                    weather = store.value.weather,
                    onDismiss = {
                        if (!preview) {
                            AlarmService.send(this, AlarmService.ACTION_DISMISS)
                            // 알람을 끄면 바로 오늘의 퀘스트로
                            startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, "home").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                        }
                        finish()
                    },
                    onSnooze = if (alarm.snoozeMin > 0) ({
                        if (!preview) AlarmService.send(this, AlarmService.ACTION_SNOOZE)
                        finish()
                    }) else null,
                )
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(closed) }
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    @SuppressLint("MissingSuperCall")
    override fun onBackPressed() {
        // 뒤로 가기로는 끄지 않는다
    }

    companion object {
        const val EXTRA_PREVIEW = "preview"
        @Volatile var previewAlarm: Alarm? = null
    }
}
