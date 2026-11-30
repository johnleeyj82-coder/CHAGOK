package com.zong.lifequest.notify

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zong.lifequest.LifeQuestApp
import com.zong.lifequest.domain.Alarm
import com.zong.lifequest.ui.GhostButton
import com.zong.lifequest.ui.Haptic
import com.zong.lifequest.ui.Health
import com.zong.lifequest.ui.LocalPlatform
import com.zong.lifequest.ui.Platform
import com.zong.lifequest.ui.Sfx
import com.zong.lifequest.ui.Sheet
import com.zong.lifequest.ui.SheetContent
import com.zong.lifequest.ui.UiState
import com.zong.lifequest.ui.theme.C
import com.zong.lifequest.ui.theme.LifeQuestTheme
import com.zong.lifequest.ui.theme.hud

/**
 * 결제·입금이 오면 알람처럼 전체 화면으로 떠서 바로 기록하는 창.
 * 기록·보류·무시를 하면 닫히고, 쓰던 앱으로 돌아간다 (따로 된 작업 창이라 차곡 본 화면은 안 열린다).
 */
class PayActivity : ComponentActivity() {
    private lateinit var ui: UiState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        @Suppress("DEPRECATION")
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        val store = LifeQuestApp.store(this)
        ui = UiState(store)
        if (!openFrom(intent)) { finish(); return }

        setContent {
            LifeQuestTheme {
                CompositionLocalProvider(LocalPlatform provides lite) {
                    ui.scope = rememberCoroutineScope()
                    val s by store.state.collectAsState()
                    // 시트가 닫히면(기록·보류·무시) 이 창도 닫는다
                    LaunchedEffect(Unit) {
                        snapshotFlow { ui.sheet }.collect { if (it == null) finish() }
                    }
                    LaunchedEffect(Unit) {
                        snapshotFlow { ui.toast }.collect { t -> if (t != null) Toast.makeText(this@PayActivity, t, Toast.LENGTH_SHORT).show() }
                    }
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(C.bg)
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("차곡 · 바로 기록", style = hud(13.sp, FontWeight.Bold, C.amb, 0.1.sp), modifier = Modifier.weight(1f))
                            Box(Modifier.padding(start = 8.dp)) { GhostButton("나중에") { finish() } }
                        }
                        ui.sheet?.let { SheetContent(ui, s, it) }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
    }

    private fun openFrom(i: Intent): Boolean {
        val pay = i.getLongExtra(EXTRA_PAY, -1)
        val inc = i.getLongExtra(EXTRA_INCOME, -1)
        val id = if (pay >= 0) pay else inc
        if (id < 0) return false
        ui.open(if (pay >= 0) Sheet.Pay(pay, true) else Sheet.Income(inc, true))
        getSystemService(NotificationManager::class.java).cancel(Notifier.payNotifId(id))
        return true
    }

    /** 이 창에서 쓰는 기능만 (진동, 알림 문구) */
    private val lite = object : Platform {
        override fun haptic(kind: Haptic) {
            val v = getSystemService(Vibrator::class.java) ?: return
            runCatching { v.vibrate(VibrationEffect.createOneShot(if (kind == Haptic.TICK) 15 else 40, VibrationEffect.DEFAULT_AMPLITUDE)) }
        }
        override fun sfx(s: Sfx) {}
        override fun health() = Health()
        override fun requestNotifPermission() {}
        override fun openNotifListenerSettings() {}
        override fun openExactAlarmSettings() {}
        override fun openFullScreenSettings() {}
        override fun requestBatteryExempt() {}
        override fun openVolumeSettings() {}
        override fun requestLocation() {}
        override fun rescheduleAlarms() {}
        override fun previewAlarm(a: Alarm) {}
        override fun pickAudioFile(cb: (String, String) -> Unit) {}
        override fun pickSystemTone(current: String?, cb: (String, String) -> Unit) {}
        override fun pickTime(initialMin: Int, cb: (Int) -> Unit) {}
        override fun pickDate(initialDay: Long, cb: (Long) -> Unit) {}
        override fun refreshWeather(force: Boolean) {}
        override fun exportBackup() {}
        override fun importBackup() {}
        override fun toast(msg: String) { Toast.makeText(this@PayActivity, msg, Toast.LENGTH_SHORT).show() }
        override fun openUpdate(url: String) {}
    }

    companion object {
        const val EXTRA_PAY = "pay"
        const val EXTRA_INCOME = "income"

        fun intent(ctx: Context, payId: Long, income: Boolean): Intent =
            Intent(ctx, PayActivity::class.java)
                .putExtra(if (income) EXTRA_INCOME else EXTRA_PAY, payId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}
