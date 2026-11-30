package com.zong.lifequest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zong.lifequest.domain.AppState
import com.zong.lifequest.domain.SpendReport
import com.zong.lifequest.domain.spendReport
import com.zong.lifequest.domain.won
import com.zong.lifequest.ui.theme.C
import com.zong.lifequest.ui.theme.body
import com.zong.lifequest.ui.theme.hud
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

private val DOW = listOf("월", "화", "수", "목", "금", "토", "일")

private fun rangeLabel(r: SpendReport): String {
    val a = LocalDate.ofEpochDay(r.start)
    val b = LocalDate.ofEpochDay(r.end)
    return if (r.month) "${a.year}년 ${a.monthValue}월" else "${a.monthValue}/${a.dayOfMonth} ~ ${b.monthValue}/${b.dayOfMonth}"
}

/** 지난 기간 대비 칩: 덜 썼으면 초록, 더 썼으면 빨강 */
@Composable
private fun DeltaChip(r: SpendReport) {
    if (r.prevTotal <= 0 || r.total <= 0) return
    val ch = (r.total - r.prevTotal).toDouble() / r.prevTotal
    val pct = (abs(ch) * 100).roundToInt()
    val up = ch > 0
    val col = if (pct < 5) C.soft else if (up) C.red else C.aq
    Box(Modifier.clip(RoundedCornerShape(99.dp)).background(col.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 3.dp)) {
        Text(if (pct < 5) "비슷해요" else (if (up) "▲ " else "▼ ") + "$pct%", style = hud(12.sp, FontWeight.Bold, col))
    }
}

/** 날짜별 막대. 주간은 요일 글자를, 월간은 1·10·20·말일만 */
@Composable
private fun DayBars(r: SpendReport, height: Int = 64) {
    val max = (r.daily.maxOrNull() ?: 0L).coerceAtLeast(1)
    val todayIdx = r.days - 1
    Row(Modifier.fillMaxWidth().height(height.dp), horizontalArrangement = Arrangement.spacedBy(if (r.month) 2.dp else 8.dp), verticalAlignment = Alignment.Bottom) {
        r.daily.forEachIndexed { i, v ->
            val future = i > todayIdx
            val wkend = LocalDate.ofEpochDay(r.start + i).dayOfWeek.value >= 6
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                val f = (v.toFloat() / max).coerceIn(0f, 1f)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(if (v > 0) f.coerceAtLeast(0.04f) else 0.03f)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(
                            when {
                                future -> C.pn2
                                v == 0L -> C.aq.copy(alpha = 0.5f)
                                wkend -> C.amb
                                else -> C.amb.copy(alpha = 0.6f)
                            },
                        ),
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(if (r.month) 2.dp else 8.dp)) {
        r.daily.indices.forEach { i ->
            val d = i + 1
            val label = if (!r.month) DOW[(java.time.LocalDate.ofEpochDay(r.start).dayOfWeek.value - 1 + i) % 7] else if (d == 1 || d == 10 || d == 20 || i == r.daily.lastIndex) "$d" else ""
            Text(label, style = body(10.5.sp, color = C.faint), modifier = Modifier.weight(1f), maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun Insights(r: SpendReport) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (t in r.insights) {
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 7.dp).size(6.dp).clip(CircleShape).background(C.amb))
                Spacer(Modifier.width(8.dp))
                Text(t, style = body(13.5.sp, color = C.ink))
            }
        }
    }
}

/** 가계부 탭의 소비 분석 카드 */
@Composable
fun SpendCard(ui: UiState, s: AppState) {
    var seg by remember { mutableIntStateOf(0) }
    val r = s.spendReport(month = seg == 1)
    SegTabs(listOf("이번 주", "이번 달"), seg) { seg = it }
    Spacer(Modifier.height(8.dp))
    Panel(modifier = Modifier.press(scaleTo = 0.99f) { ui.open(Sheet.Spend(seg == 1, 0)) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${rangeLabel(r)} 지출", style = body(12.5.sp, color = C.soft))
                Text(won(r.total), style = hud(26.sp, FontWeight.Bold, C.ink))
            }
            DeltaChip(r)
        }
        Spacer(Modifier.height(12.dp))
        DayBars(r, if (seg == 1) 48 else 56)
        Spacer(Modifier.height(12.dp))
        Insights(r)
        Text("눌러서 자세히 · 지난 기간도 볼 수 있어요", style = body(11.5.sp, color = C.faint), modifier = Modifier.padding(top = 10.dp))
    }
}

/** 소비 분석 자세히 (이전·다음 기간으로 넘겨 보기) */
@Composable
fun ColumnScope.SpendSheet(ui: UiState, s: AppState, month: Boolean, offset: Int) {
    val r = s.spendReport(month, offset)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(if (month) "월간 소비 분석" else "주간 소비 분석", style = body(19.sp, FontWeight.Bold, C.ink))
            Text(rangeLabel(r), style = body(13.sp, color = C.soft))
        }
        GhostButton("◀", Modifier.width(48.dp)) { ui.sheet = Sheet.Spend(month, offset - 1) }
        Spacer(Modifier.width(6.dp))
        GhostButton("▶", Modifier.width(48.dp), textColor = if (offset < 0) C.ink else C.faint) { if (offset < 0) ui.sheet = Sheet.Spend(month, offset + 1) }
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Tile("쓴 돈", won(r.total), C.ink, Modifier.weight(1f))
        Tile("하루 평균", won(r.total / r.days), C.amb, Modifier.weight(1f))
        Tile("결제", "${r.count}번", C.cy, Modifier.weight(1f))
    }
    Spacer(Modifier.height(14.dp))
    Panel(color = C.pn2) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("한눈에", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.weight(1f))
            DeltaChip(r)
        }
        Spacer(Modifier.height(8.dp))
        Insights(r)
    }
    Spacer(Modifier.height(14.dp))
    Text("날짜별", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(bottom = 8.dp))
    DayBars(r, 72)
    Text("진한 막대는 주말, 초록은 무지출 날 (${r.noSpendDays}일)", style = body(11.5.sp, color = C.faint), modifier = Modifier.padding(top = 4.dp))

    if (r.cats.isNotEmpty()) {
        Text("어디에 썼나", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
        val colors = s.cats.associate { it.name to Color(it.color) }
        for (c in r.cats.take(5)) {
            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(c.name, style = body(13.5.sp, color = C.ink), modifier = Modifier.width(72.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(99.dp)).background(C.bg)) {
                    Box(Modifier.fillMaxWidth(c.share.toFloat().coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(99.dp)).background(colors[c.name] ?: C.soft))
                }
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(86.dp)) {
                    Text(won(c.amount), style = hud(13.sp, FontWeight.SemiBold, C.ink), maxLines = 1)
                    val d = c.amount - c.prev
                    if (c.prev > 0 && abs(d) >= 1000) Text((if (d > 0) "▲ " else "▼ ") + won(abs(d)), style = body(11.sp, color = if (d > 0) C.red else C.aq), maxLines = 1)
                }
            }
        }
    }

    if (r.merchants.isNotEmpty()) {
        Text("자주 간 곳", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
        for (m in r.merchants.take(3)) {
            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(m.name, style = body(13.5.sp, color = C.ink), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${m.count}번 · ${won(m.amount)}", style = hud(13.sp, FontWeight.SemiBold, C.soft))
            }
        }
    }
    r.biggest?.let { b ->
        Text("가장 큰 결제", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(b.merchant, style = body(13.5.sp, color = C.ink), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(won(b.amount), style = hud(13.sp, FontWeight.SemiBold, C.ink))
        }
    }
    if (r.smallCount > 0) {
        Text(
            "1만원 안 되는 결제 ${r.smallCount}번 · 합계 ${won(r.smallSum)}",
            style = body(12.5.sp, color = C.soft), modifier = Modifier.padding(top = 14.dp),
        )
    }
    r.projectedLeft?.let { p ->
        Spacer(Modifier.height(14.dp))
        Preview {
            Text(
                if (p >= 0) "지금 속도라면 이번 달 생활비가 ${won(p)} 남아요" else "지금 속도라면 이번 달 생활비를 ${won(-p)} 넘겨요",
                style = body(13.5.sp, FontWeight.Bold, if (p >= 0) C.gold else C.red),
            )
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Tile(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(C.pn2).padding(12.dp)) {
        Text(label, style = body(12.sp, color = C.soft))
        Text(value, style = hud(16.sp, FontWeight.Bold, color), maxLines = 1)
    }
}
