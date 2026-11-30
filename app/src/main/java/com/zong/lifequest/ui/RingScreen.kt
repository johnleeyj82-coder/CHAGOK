package com.zong.lifequest.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zong.lifequest.domain.Alarm
import com.zong.lifequest.domain.Weather
import com.zong.lifequest.ui.theme.C
import com.zong.lifequest.ui.theme.body
import com.zong.lifequest.ui.theme.hud
import java.time.LocalTime

/** 알람이 울리는 화면: 떠오르는 태양, 날씨와 우산 알림, 큰 해제 버튼 */
@Composable
fun RingScreen(alarm: Alarm, weather: Weather?, onDismiss: () -> Unit, onSnooze: (() -> Unit)?) {
    val inf = rememberInfiniteTransition(label = "sun")
    val k by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "k")
    val now = LocalTime.now()
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF3A2408), C.bg), radius = 1400f, center = androidx.compose.ui.geometry.Offset(540f, 0f)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 40.dp)) {
            Text("${alarm.name} · ${soundLabel(alarm)}", style = body(13.sp, color = C.soft), textAlign = TextAlign.Center)
            Text("%d:%02d".format(now.hour, now.minute), style = hud(84.sp, FontWeight.Bold, C.ink))
            if (weather != null) {
                Text(
                    "${weather.lo}° / ${weather.hi}° · 비 ${weather.rain}%" + if (weather.rain >= 50) " · 우산 챙기기" else "",
                    style = body(15.sp, color = if (weather.rain >= 50) C.cy else C.soft), textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (alarm.wakeQuest) Text("끄면 기상 퀘스트 완료", style = body(13.sp, color = C.amb), modifier = Modifier.padding(top = 6.dp))
        }
        Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(120.dp).graphicsLayer { scaleX = 1f + 0.12f * k; scaleY = 1f + 0.12f * k; alpha = 1f - 0.2f * k }) {
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD28A), C.amb, Color.Transparent), radius = size.minDimension / 2 * 1.38f))
            }
        }
        Column(Modifier.fillMaxWidth()) {
            PressButton("해제", Modifier.fillMaxWidth(), big = true, onClick = onDismiss)
            if (onSnooze != null) {
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(C.pn2)
                        .press(onClick = onSnooze)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("${alarm.snoozeMin}분 뒤 다시", style = body(16.sp, FontWeight.Bold, C.ink)) }
            }
        }
    }
}
