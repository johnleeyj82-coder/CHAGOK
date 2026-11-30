package com.zong.lifequest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zong.lifequest.domain.Alarm
import com.zong.lifequest.domain.AppState
import com.zong.lifequest.domain.SoundKind
import com.zong.lifequest.domain.dayLabel
import com.zong.lifequest.domain.toggleAlarm
import com.zong.lifequest.ui.theme.C
import com.zong.lifequest.ui.theme.body
import com.zong.lifequest.ui.theme.hud

fun soundLabel(a: Alarm): String = when (a.sound) {
    SoundKind.SPOTIFY -> "Spotify · ${a.soundName}"
    SoundKind.FILE -> "내 음악 · ${a.soundName}"
    SoundKind.DEFAULT -> "기본 · ${a.soundName}"
}

@Composable
fun AlarmScreen(ui: UiState, s: AppState) {
    val p = LocalPlatform.current
    @Suppress("UNUSED_VARIABLE") val tick = ui.resumeTick
    val h = p.health()
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 100.dp),
        ) {
            val next = nextAlarmLabel(s)
            if (next != "알람 없음") {
                Panel {
                    Text("다음 알람", style = body(13.sp, color = C.soft))
                    Text(next, style = hud(40.sp, FontWeight.Bold, C.ink))
                }
                Spacer(Modifier.height(12.dp))
            }
            Panel(pad = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                if (s.alarms.isEmpty()) CenterText("알람이 없어요. 아래 버튼으로 추가해요")
                s.alarms.forEachIndexed { i, a ->
                    if (i > 0) Divider()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .press(scaleTo = 0.99f) { ui.open(Sheet.AlarmEdit(a.id)) }
                            .padding(vertical = 14.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("%d:%02d".format(a.hour, a.minute), style = hud(38.sp, FontWeight.SemiBold, C.ink), modifier = Modifier.alpha(if (a.enabled) 1f else 0.4f))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(a.name, style = body(14.sp, FontWeight.Medium, C.ink))
                                if (a.wakeQuest) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "WIL", style = hud(10.5.sp, FontWeight.SemiBold, C.amb, 0.06.sp),
                                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(C.amb.copy(alpha = 0.14f)).padding(horizontal = 6.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            Text("${dayLabel(a.days)} · 음량 ${a.volume}%", style = body(13.sp, color = C.soft))
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                                Icon(when (a.sound) { SoundKind.SPOTIFY -> Ic.spot; SoundKind.FILE -> Ic.music; else -> Ic.bell }, null, tint = C.soft, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(soundLabel(a), style = body(12.5.sp, color = C.soft), maxLines = 1)
                            }
                        }
                        Toggle(a.enabled) {
                            p.haptic(Haptic.TICK)
                            ui.store.update { it.toggleAlarm(a.id) }
                            p.rescheduleAlarms()
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Panel {
                Text("알람이 꼭 울리도록", style = body(14.sp, FontWeight.Bold, C.ink), modifier = Modifier.padding(bottom = 10.dp))
                HealthRow("알림 보내기 허용", h.notifPermission) { p.requestNotifPermission() }
                HealthRow("정확한 시각에 울리기", h.exactAlarm) { p.openExactAlarmSettings() }
                HealthRow("잠금 화면에 전체 화면으로 띄우기", h.fullScreen) { p.openFullScreenSettings() }
                HealthRow("배터리 최적화에서 제외", h.batteryExempt) { p.requestBatteryExempt() }
                HealthRow(if (h.alarmVolumeZero) "알람 음량이 0이에요" else "알람 음량 켜짐", !h.alarmVolumeZero) { p.openVolumeSettings() }
                Text("갤럭시는 절전 기능이 앱을 재우기 쉬워서, 배터리 최적화 제외를 꼭 켜 두세요.", style = body(12.sp, color = C.faint), modifier = Modifier.padding(top = 8.dp))
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(18.dp)) {
            PressButton("알람 추가", icon = Ic.plus) { ui.open(Sheet.AlarmEdit(0)) }
        }
    }
}

@Composable
fun HealthRow(text: String, ok: Boolean, fix: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(if (ok) C.aq else C.red), contentAlignment = Alignment.Center) {
            Icon(if (ok) Ic.check else Ic.close, null, tint = if (ok) C.bg else Color.White, modifier = Modifier.size(12.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = body(13.5.sp, color = C.ink), modifier = Modifier.weight(1f))
        if (!ok) Text("고치기", style = body(13.sp, FontWeight.Bold, C.amb), modifier = Modifier.press(onClick = fix))
    }
}
