package com.zong.lifequest.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zong.lifequest.domain.AppState
import com.zong.lifequest.domain.toSettle
import com.zong.lifequest.domain.Quest
import com.zong.lifequest.domain.SideAuto
import com.zong.lifequest.domain.Weather
import com.zong.lifequest.domain.dayOf
import com.zong.lifequest.domain.flame
import com.zong.lifequest.domain.fmtMin
import com.zong.lifequest.domain.fmtTime
import com.zong.lifequest.domain.isDone
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.zong.lifequest.domain.dayName
import com.zong.lifequest.domain.DayMark
import com.zong.lifequest.domain.dayLog
import com.zong.lifequest.domain.canEditPast
import com.zong.lifequest.domain.setPastMark
import com.zong.lifequest.domain.PAST_EDIT_DAYS
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import com.zong.lifequest.domain.isFailed
import com.zong.lifequest.domain.periodDays
import com.zong.lifequest.domain.planSaved
import com.zong.lifequest.domain.questsOn
import com.zong.lifequest.domain.reward
import com.zong.lifequest.domain.toggleMemo
import com.zong.lifequest.domain.won
import com.zong.lifequest.domain.wk
import com.zong.lifequest.domain.weekAnchor
import com.zong.lifequest.domain.weekRule
import com.zong.lifequest.domain.weekRangeText
import com.zong.lifequest.domain.xpNeed
import com.zong.lifequest.ui.theme.C
import com.zong.lifequest.ui.theme.body
import com.zong.lifequest.ui.theme.col
import com.zong.lifequest.ui.theme.hud
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.ceil

fun nowMin(): Int = LocalTime.now().let { it.hour * 60 + it.minute }

@Composable
fun rememberNowMin(): Int {
    val v by produceState(nowMin()) {
        while (true) { delay(30_000); value = nowMin() }
    }
    return v
}

@Composable
fun HomeScreen(ui: UiState, s: AppState) {
    val p = LocalPlatform.current
    val now = rememberNowMin()
    val list = s.questsOn(s.today)
    val done = list.count { s.isDone(it.id) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
    ) {
        ui.update?.let { u ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(C.cy.copy(alpha = 0.14f))
                    .press(scaleTo = 0.99f) { p.openUpdate(u.url) }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("새 버전 ${u.name}이 나왔어요", style = body(14.sp, FontWeight.Bold, C.ink))
                    Text("눌러서 업데이트 (Obtainium)", style = body(12.sp, color = C.soft))
                }
                Text("UPDATE", style = hud(12.sp, FontWeight.Bold, C.cy, 0.1.sp))
            }
        }
        StatusCard(ui, s, done, list.size)
        Spacer(Modifier.height(12.dp))
        NextQuest(ui, s, list, now)

        SecHeader("오늘의 퀘스트", "관리") { ui.tab = Tab.QUEST }
        Panel(pad = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 4.dp)) {
            if (list.isEmpty()) CenterText("오늘은 잡힌 퀘스트가 없어요")
            list.forEachIndexed { i, q ->
                if (i > 0) Divider()
                QuestRow(ui, s, q, now)
            }
        }

        // 한 주의 마지막 날 저녁과 다음 주 첫날에는 주간 리포트 카드 (주는 시작일 기준)
        val ws0 = s.wk()
        val firstDay = s.today == ws0 && s.today > s.weekAnchor
        if ((s.today == ws0 + 6 && now >= 18 * 60) || firstDay) {
            val ws = ws0 - if (firstDay) 7 else 0
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(C.pn)
                    .press { ui.open(Sheet.Report(ws)) }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("REPORT", style = hud(11.sp, FontWeight.SemiBold, C.amb, 0.12.sp))
                Spacer(Modifier.width(10.dp))
                Text(if (firstDay) "지난주 리포트가 준비됐어요" else "이번 주 리포트", style = body(14.sp, FontWeight.Bold, C.ink), modifier = Modifier.weight(1f))
                Text("보기 ›", style = body(13.sp, color = C.soft))
            }
        }

        // 매달 1~3일에는 지난달 리포트, 정산일에는 정산 카드
        val dom = java.time.LocalDate.ofEpochDay(s.today).dayOfMonth
        if (dom <= 3 && s.since in 1 until (s.today - dom + 1)) {
            Spacer(Modifier.height(12.dp))
            HomeCard("MONTH", "지난달 리포트가 준비됐어요") { ui.open(Sheet.MonthReport(java.time.LocalDate.ofEpochDay(s.today).withDayOfMonth(1).minusMonths(1).toEpochDay())) }
        }
        if (dom == s.settleDay && s.toSettle() > 0) {
            Spacer(Modifier.height(12.dp))
            HomeCard("SETTLE", "오늘은 정산일 · ${won(s.toSettle())} 옮기기") { ui.open(Sheet.Settle) }
        }

        SecHeader("목표", if (s.goal == null) "정하기" else "변경") { ui.open(Sheet.Goal) }
        GoalCard(ui, s)

        val pay = s.side.firstOrNull { it.auto == SideAuto.PAY && it.active }
        if (pay != null && s.quickN > 0) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(C.pn)
                    .press { ui.tab = Tab.BOOK }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("SUB", style = hud(11.sp, FontWeight.SemiBold, C.cy, 0.12.sp))
                Spacer(Modifier.width(10.dp))
                Text(pay.title, style = body(13.5.sp, color = C.soft), modifier = Modifier.weight(1f))
                Text("${s.quickOk}/${s.quickN}", style = hud(14.sp, FontWeight.Bold, C.cy))
            }
        }
    }
}

@Composable
private fun StatusCard(ui: UiState, s: AppState, done: Int, total: Int) {
    val need = s.xpNeed()
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LevelRing(s.lv, s.xp.toFloat() / need, Modifier.size(84.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontFamily = com.zong.lifequest.ui.theme.HudFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = C.cy)) { append("${need - s.xp}") }
                        append(" EXP 남음")
                    },
                    style = body(13.sp, color = C.soft),
                )
                Spacer(Modifier.height(8.dp))
                FlameChip(s)
                Spacer(Modifier.height(6.dp))
                Text(
                    buildAnnotatedString {
                        append("오늘 ")
                        withStyle(SpanStyle(color = C.ink, fontWeight = FontWeight.Bold)) { append("$done/$total") }
                        append(" 완료")
                    },
                    style = body(13.sp, color = C.soft),
                )
            }
        }
        if (s.pts > 0) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF2B2418))
                    .press { ui.tab = Tab.STAT }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("스탯 포인트", style = body(14.sp, FontWeight.Bold, C.ink), modifier = Modifier.weight(1f))
                Text("+${s.pts} ›", style = hud(15.sp, FontWeight.Bold, C.amb))
            }
        }
    }
}

@Composable
fun LevelRing(lv: Int, frac: Float, modifier: Modifier = Modifier) {
    val f by animateFloatAsState(frac.coerceIn(0f, 1f), spring(dampingRatio = 0.6f, stiffness = 80f), label = "ring")
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(lv, frac) {
        pulse.snapTo(1.08f); pulse.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 300f))
    }
    Box(modifier.graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 7.dp.toPx()
            val r = size.minDimension / 2 - sw / 2
            drawCircle(C.pn2, r + sw / 2)
            drawCircle(C.bg, r, style = Stroke(sw))
            for (i in 0 until 20) {
                rotate(i * 18f) {
                    drawLine(C.ln, Offset(center.x, center.y - r - sw / 2 + 1f), Offset(center.x, center.y - r - sw / 2 + 4.dp.toPx()), 1.5f)
                }
            }
            if (f > 0f) {
                // 은은한 빛
                drawArc(C.cy.copy(alpha = 0.25f), -90f, 360f * f, false, topLeft = Offset(center.x - r, center.y - r), size = Size(2 * r, 2 * r), style = Stroke(sw + 6f, cap = StrokeCap.Round))
                drawArc(C.cy, -90f, 360f * f, false, topLeft = Offset(center.x - r, center.y - r), size = Size(2 * r, 2 * r), style = Stroke(sw, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("LV", style = hud(10.sp, FontWeight.SemiBold, C.soft, 0.16.sp))
            Text("$lv", style = hud(30.sp, FontWeight.Bold, C.amb))
        }
    }
}

private val FLAME_OUT = addPathNodes("M12 1c1 5 7 8 7 15a7 7 0 0 1-14 0c0-4 2-6 3-8 .5 2 1.5 3 3 3-1-4 0-7 1-10z")
private val FLAME_IN = addPathNodes("M12 12c.6 3 4 4 4 8a4 4 0 0 1-8 0c0-2 1-3 2-4 .3 1 1 1.6 1.6 1.6-.4-2 0-3.8.4-5.6z")

@Composable
fun FlameChip(s: AppState) {
    val fl = s.flame()
    val inner = Color(fl.inner)
    val outer = Color(fl.outer)
    val vec = remember(fl) {
        ImageVector.Builder("flame", 18.dp, 21.dp, 24f, 28f)
            .addPath(FLAME_OUT, fill = SolidColor(outer))
            .addPath(FLAME_IN, fill = SolidColor(inner))
            .build()
    }
    val inf = rememberInfiniteTransition(label = "flick")
    val k by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse), label = "k")
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.horizontalGradient(listOf(outer.copy(alpha = 0.22f).compositeOver(C.pn2), C.pn2)))
            .padding(start = 8.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            rememberVectorPainter(vec), fl.name,
            modifier = Modifier
                .size(18.dp, 21.dp)
                .graphicsLayer {
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    scaleY = 0.95f + 0.13f * k
                    rotationZ = -2f + 4f * k
                },
        )
        Spacer(Modifier.width(5.dp))
        Text("${s.streak}", style = hud(18.sp, FontWeight.Bold, inner))
        Spacer(Modifier.width(3.dp))
        Text("일 연속", style = body(13.sp, FontWeight.Bold, C.ink))
        Spacer(Modifier.width(4.dp))
        Text(fl.name, style = body(11.5.sp, color = C.soft))
    }
}

private fun Color.compositeOver(bg: Color): Color {
    val a = alpha
    return Color(red * a + bg.red * (1 - a), green * a + bg.green * (1 - a), blue * a + bg.blue * (1 - a), 1f)
}

@Composable
private fun NextQuest(ui: UiState, s: AppState, list: List<Quest>, now: Int) {
    val p = LocalPlatform.current
    val q = list.firstOrNull { !s.isDone(it.id) && !s.isFailed(it.id) }
    val bg = Brush.linearGradient(listOf(Color(0xFF2A1C0C), C.pn), start = Offset.Zero, end = Offset(900f, 900f))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .padding(16.dp),
    ) {
        if (q == null) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (list.isEmpty()) "REST DAY" else "ALL CLEAR", style = hud(22.sp, FontWeight.Bold, C.amb))
                Text(if (list.isEmpty()) "오늘은 쉬어 가는 날이에요" else "오늘 퀘스트를 모두 깼어요", style = body(13.sp, color = C.soft), modifier = Modifier.padding(top = 4.dp))
            }
            return@Column
        }
        val r = s.reward(q)
        val whenText = when {
            q.startMin == null -> "오늘 안에 하기"
            q.startMin - now > 0 -> "${fmtMin(q.startMin - now)} 뒤 시작"
            now - q.startMin > 30 -> "${fmtMin(now - q.startMin)} 지남"
            else -> "지금 할 시간"
        }
        Text("NEXT QUEST · ${q.cat.abbr}", style = hud(12.sp, FontWeight.SemiBold, C.amb, 0.14.sp))
        Text(q.title, style = body(22.sp, FontWeight.Bold, C.ink), modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
        Text(
            listOfNotNull(q.startMin?.let { fmtTime(it) }, q.durationMin.takeIf { it > 0 }?.let { fmtMin(it) }, whenText).joinToString(" · "),
            style = body(14.sp, color = C.soft),
        )
        if (q.memo.isNotBlank()) Text(q.memo, style = body(12.5.sp, color = C.faint), modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("+${won(r.won)}" + if (r.boost) " ▲" else "", style = hud(16.sp, FontWeight.Bold, if (r.boost) q.cat.col else C.gold))
                Text("+${r.xp} EXP", style = hud(13.sp, FontWeight.SemiBold, C.cy))
            }
            PressButton("완료하기", modifier = Modifier.fxAnchor(ui.fx, "next")) { ui.clearQuest(q.id, p, "next") }
        }
    }
}

@Composable
private fun QuestRow(ui: UiState, s: AppState, q: Quest, now: Int) {
    val p = LocalPlatform.current
    val d = s.isDone(q.id)
    val f = !d && s.isFailed(q.id)
    val r = s.reward(q)
    val late = !d && !f && q.startMin != null && q.startMin + (q.durationMin.takeIf { it > 0 } ?: 10) < now
    val stamp by animateFloatAsState(if (d) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "stamp")
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(30.dp)
                .fxAnchor(ui.fx, "q${q.id}")
                .press(scaleTo = 0.85f) { ui.clearQuest(q.id, p) },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(C.amb.copy(alpha = stamp))
                    .border(2.dp, if (d) C.amb else if (f) C.red else C.faint, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (f) Text("✕", style = body(13.sp, FontWeight.Bold, C.red))
                if (stamp > 0.01f) Icon(Ic.check, "완료", tint = C.onAmb, modifier = Modifier.size(15.dp).graphicsLayer { scaleX = stamp; scaleY = stamp })
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).press(scaleTo = 0.99f) { ui.open(Sheet.QuestDetail(q.id)) }) {
            Text(
                q.title,
                style = body(15.sp, FontWeight.Medium, if (d || f) C.faint else C.ink).copy(textDecoration = if (d || f) TextDecoration.LineThrough else null),
            )
            Text(
                buildAnnotatedString {
                    append(q.startMin?.let { fmtTime(it) } ?: "언제든")
                    if (q.durationMin > 0) append(" · ${fmtMin(q.durationMin)}")
                    append(" · ")
                    withStyle(SpanStyle(color = if (r.boost) q.cat.col else C.gold, fontWeight = if (r.boost) FontWeight.Bold else FontWeight.Normal)) {
                        append("+${won(r.won)}" + if (r.boost) " ▲" else "")
                    }
                    if (late) withStyle(SpanStyle(color = C.red)) { append(" · 지남") }
                    if (f) withStyle(SpanStyle(color = C.red)) { append(" · 실패") }
                },
                style = body(12.5.sp, color = C.soft),
                modifier = Modifier.padding(top = 2.dp),
            )
            if (q.memo.isNotBlank()) {
                val ok = q.id in s.memoToday
                Row(
                    Modifier
                        .padding(top = 4.dp)
                        .press(scaleTo = 0.98f) { p.haptic(Haptic.TICK); ui.store.update { it.toggleMemo(q.id) } },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(13.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (ok) q.cat.col.copy(alpha = 0.45f) else Color.Transparent)
                            .border(1.5.dp, if (ok) Color.Transparent else C.faint, RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.Center,
                    ) { if (ok) Icon(Ic.check, null, tint = C.bg, modifier = Modifier.size(9.dp)) }
                    Spacer(Modifier.width(6.dp))
                    Text(q.memo, style = body(12.sp, color = if (ok) q.cat.col.copy(alpha = 0.7f) else C.faint))
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        CatTag(q)
    }
}

@Composable
fun CatTag(q: Quest) {
    Text(
        q.cat.abbr,
        style = hud(11.sp, FontWeight.SemiBold, q.cat.col, 0.08.sp),
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(q.cat.col.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 5.dp),
    )
}

@Composable
private fun GoalCard(ui: UiState, s: AppState) {
    val g = s.goal
    if (g == null) {
        Panel { CenterText("갖고 싶은 것과 가격, 기간을 정하면 퀘스트 보상이 계산돼요") ; PressButton("목표 정하기", Modifier.fillMaxWidth()) { ui.open(Sheet.Goal) } }
        return
    }
    val pct = (g.saved.toFloat() / g.price.coerceAtLeast(1)).coerceIn(0f, 1f)
    // 동전이 도착한 뒤에 금액이 오른다
    val shown by animateFloatAsState(g.saved.toFloat(), tween(650, delayMillis = 650), label = "saved")
    val bump = remember { Animatable(1f) }
    LaunchedEffect(g.saved) {
        delay(700)
        bump.snapTo(1.12f); bump.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 400f))
    }
    val dday = (g.untilDay - s.today).coerceAtLeast(0)
    val plan = s.planSaved()
    val diff = g.saved - plan
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Piggy(pct, Modifier.size(72.dp, 64.dp).fxAnchor(ui.fx, "pig").graphicsLayer { scaleX = bump.value; scaleY = 2f - bump.value })
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("${g.name} · D-$dday", style = body(13.sp, color = C.soft))
                Text(won(shown.toLong()), style = hud(24.sp, FontWeight.Bold, C.ink))
                Text("${won(g.price)} 중 ${(pct * 100).toInt()}% · ${won((g.price - g.saved).coerceAtLeast(0))} 남음", style = body(13.sp, color = C.soft))
                Spacer(Modifier.height(8.dp))
                HudBar(pct, C.gold)
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(C.pn2)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                buildAnnotatedString {
                    append("계획보다 ")
                    withStyle(SpanStyle(fontFamily = com.zong.lifequest.ui.theme.HudFamily, fontWeight = FontWeight.Bold, color = if (diff >= 0) C.aq else C.red)) {
                        append(if (diff >= 0) "+${won(diff)}" else "-${won(-diff)}")
                    }
                    append(if (diff >= 0) " 앞서요" else " 늦어요")
                },
                style = body(13.sp, color = C.ink),
            )
        }
        if (g.saved >= g.price) {
            Spacer(Modifier.height(10.dp))
            PressButton("목표 달성! 사러 가기", Modifier.fillMaxWidth(), color = C.gold, shadow = C.goldD) { ui.open(Sheet.NewGoal) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("기록", style = body(12.5.sp, color = C.soft), modifier = Modifier.weight(1f))
            for (l in 0..4) {
                Box(Modifier.padding(start = 3.dp).size(10.dp).clip(RoundedCornerShape(3.dp)).background(grassColor(l)))
            }
        }
        var sel by remember { mutableStateOf<Long?>(null) }
        Grass(s, sel) { d -> sel = if (sel == d) null else d }
        val picked = sel
        if (picked == null) Text("칸을 누르면 그날 깬 퀘스트를 볼 수 있어요", style = body(12.sp, color = C.faint), modifier = Modifier.padding(top = 8.dp))
        else DayLogBox(ui, s, picked)
    }
}

@Composable
private fun DayLogBox(ui: UiState, s: AppState, day: Long) {
    val p = LocalPlatform.current
    val log = s.dayLog(day)
    val d = java.time.LocalDate.ofEpochDay(day)
    val editable = log.known && s.canEditPast(day) && log.items.any { it.id != null && it.mark != DayMark.MOVED }
    var editing by remember(day) { mutableStateOf(false) }
    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(C.pn2)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${d.monthValue}/${d.dayOfMonth}(${dayName(dayOf(day))})" + if (day == s.today) " 오늘" else "", style = body(13.5.sp, FontWeight.Bold, C.ink), modifier = Modifier.weight(1f))
            if (log.known && log.total > 0) Text("${log.done}/${log.total} 완료", style = hud(12.5.sp, FontWeight.Bold, C.amb))
            if (log.earned > 0) Text(" · +${won(log.earned)}", style = hud(12.5.sp, FontWeight.SemiBold, C.gold))
            if (editable) {
                Text(
                    if (editing) "다 고침" else "고치기",
                    style = body(12.5.sp, FontWeight.Bold, if (editing) C.onAmb else C.cy),
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (editing) C.amb else C.pn)
                        .press { p.haptic(Haptic.TICK); editing = !editing }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }
        }
        when {
            !log.known -> Text("앱을 쓰기 전이라 기록이 없어요", style = body(12.5.sp, color = C.soft), modifier = Modifier.padding(top = 6.dp))
            log.items.isEmpty() -> Text("퀘스트가 없는 날이었어요", style = body(12.5.sp, color = C.soft), modifier = Modifier.padding(top = 6.dp))
        }
        if (editing) {
            Text(
                "깜빡한 기록을 바로잡아요. 완료로 바꾸면 기본 보상과 EXP를 받고, 완료를 취소하면 그 보상을 되돌려요. 연속 달성도 다시 세요.",
                style = body(12.sp, color = C.soft), modifier = Modifier.padding(top = 6.dp),
            )
        }
        for (it in log.items) {
            val (mark, col, label) = when (it.mark) {
                DayMark.DONE -> Triple("✓", C.amb, "")
                DayMark.FAILED -> Triple("✕", C.red, "실패")
                DayMark.MOVED -> Triple("→", C.cy, "다음 날로 미룸")
                DayMark.MISSED -> Triple("·", C.faint, "못 함")
                DayMark.OPEN -> Triple("○", C.soft, "아직")
            }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(mark, style = body(13.sp, FontWeight.Bold, col), modifier = Modifier.width(18.dp))
                it.cat?.let { c -> Text(c.abbr, style = hud(11.sp, FontWeight.Bold, c.col), modifier = Modifier.width(34.dp)) }
                Text(it.title, style = body(13.5.sp, color = if (it.mark == DayMark.DONE) C.ink else C.soft), modifier = Modifier.weight(1f))
                if (label.isNotEmpty() && !(editing && it.id != null && it.mark != DayMark.MOVED)) Text(label, style = body(12.sp, color = col))
            }
            val id = it.id
            if (editing && id != null && it.mark != DayMark.MOVED) {
                Row(Modifier.padding(start = 18.dp, top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((m, text, c) in listOf(Triple(DayMark.DONE, "완료", C.amb), Triple(DayMark.FAILED, "실패", C.red), Triple(DayMark.MISSED, "못 함", C.soft))) {
                        val on = it.mark == m
                        Text(
                            text,
                            style = body(12.5.sp, FontWeight.Bold, if (on) C.onAmb else c),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (on) c else C.pn)
                                .press {
                                    if (on) return@press
                                    val before = ui.store.value
                                    val after = ui.store.update { st -> st.setPastMark(day, id, m) }
                                    val diff = (after.goal?.saved ?: 0) - (before.goal?.saved ?: 0)
                                    p.haptic(if (m == DayMark.DONE) Haptic.PRESS else Haptic.TICK)
                                    ui.toast(
                                        when {
                                            diff > 0 -> "완료로 고쳤어요 · +${won(diff)}"
                                            diff < 0 -> "기록을 고쳤어요 · ${won(diff)} 되돌림"
                                            else -> "기록을 고쳤어요"
                                        } + if (after.streak != before.streak) " · 연속 ${after.streak}일" else "",
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
        if (log.known && log.items.isNotEmpty() && day < s.today && !s.canEditPast(day)) {
            Text("기록은 어제부터 ${PAST_EDIT_DAYS}일 전까지만 고칠 수 있어요", style = body(11.5.sp, color = C.faint), modifier = Modifier.padding(top = 8.dp))
        }
    }
}

fun grassColor(level: Int): Color = when (level) {
    0 -> C.pn2
    1 -> C.amb.copy(alpha = 0.25f).compositeOver(C.pn2)
    2 -> C.amb.copy(alpha = 0.5f).compositeOver(C.pn2)
    3 -> C.amb.copy(alpha = 0.75f).compositeOver(C.pn2)
    else -> C.amb
}

/** 잔디: 하루 완료율만큼 진해진다. 목표 기간 전체를 보여 준다 */
@Composable
private fun Grass(s: AppState, sel: Long?, onPick: (Long) -> Unit) {
    val g = s.goal ?: return
    val total = s.periodDays()
    val days = minOf(total, 26 * 7)
    val start = if (total > days) g.untilDay - days + 1 else g.startDay
    val off = dayOf(start) - 1 // 월요일 = 0
    val cols = ceil((off + days) / 7.0).toInt()
    val list = s.questsOn(s.today)
    val todayRatio = if (list.isEmpty()) -1.0 else list.count { s.isDone(it.id) }.toDouble() / list.size
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 4.dp
        val cell = ((maxWidth - gap * (cols - 1)) / cols).coerceAtMost(26.dp)
        Canvas(
            Modifier.fillMaxWidth().height(cell * 7 + gap * 6).pointerInput(start, days, off) {
                detectTapGestures { pos ->
                    val step = cell.toPx() + gap.toPx()
                    val idx = (pos.x / step).toInt() * 7 + (pos.y / step).toInt().coerceIn(0, 6)
                    val day = start + (idx - off)
                    if (idx - off in 0 until days && day <= s.today) onPick(day)
                }
            },
        ) {
            val c = cell.toPx()
            val gp = gap.toPx()
            for (i in 0 until days) {
                val idx = off + i
                val x = (idx / 7) * (c + gp)
                val y = (idx % 7) * (c + gp)
                val day = start + i
                val tl = Offset(x, y)
                val rad = CornerRadius(4.dp.toPx())
                when {
                    day > s.today -> drawRoundRect(C.ln, tl, Size(c, c), rad, style = Stroke(1.dp.toPx()))
                    else -> {
                        val v = if (day == s.today) todayRatio else s.hist[day] ?: 0.0
                        val lv = when { v >= 1.0 -> 4; v >= 0.75 -> 3; v >= 0.5 -> 2; v > 0 -> 1; else -> 0 }
                        drawRoundRect(grassColor(lv), tl, Size(c, c), rad)
                        if (day == s.today) drawRoundRect(C.ink, tl - Offset(2f, 2f), Size(c + 4f, c + 4f), rad, style = Stroke(2.dp.toPx()))
                        if (day == sel) drawRoundRect(C.cy, tl - Offset(2f, 2f), Size(c + 4f, c + 4f), rad, style = Stroke(2.5.dp.toPx()))
                    }
                }
            }
        }
    }
}

/** 금색이 차오르는 저금통 */
@Composable
fun Piggy(frac: Float, modifier: Modifier = Modifier) {
    val f by animateFloatAsState(frac, tween(700, delayMillis = 650), label = "pig")
    Canvas(modifier) {
        val k = size.width / 96f
        fun o(x: Float, y: Float) = Offset(x * k, y * k)
        val body = Rect(o(10f, 18f), o(82f, 74f))
        val bodyPath = Path().apply { addOval(body) }
        drawOval(C.pn2, body.topLeft, body.size)
        clipPath(bodyPath) {
            val top = (74f - 56f * f) * k
            drawRect(C.gold, Offset(0f, top), Size(size.width, size.height - top))
        }
        val st = Stroke(3f * k)
        drawOval(C.stone, body.topLeft, body.size, style = st)
        // 코
        drawOval(C.pn2, o(77f, 36f), Size(14f * k, 16f * k))
        drawOval(C.stone, o(77f, 36f), Size(14f * k, 16f * k), style = st)
        // 눈, 동전 구멍
        drawCircle(C.stone, 3f * k, o(66f, 34f))
        drawRoundRect(C.stone, o(34f, 15f), Size(20f * k, 5f * k), CornerRadius(2.5f * k))
        // 귀
        val ear = Path().apply { moveTo(58f * k, 17f * k); lineTo(65f * k, 8f * k); lineTo(69f * k, 19f * k); close() }
        drawPath(ear, C.pn2)
        drawPath(ear, C.stone, style = st)
        // 다리
        drawRoundRect(C.stone, o(22f, 70f), Size(8f * k, 10f * k), CornerRadius(3f * k))
        drawRoundRect(C.stone, o(56f, 70f), Size(8f * k, 10f * k), CornerRadius(3f * k))
    }
}

@Composable
fun WeatherChip(s: AppState, hasLocation: Boolean, onClick: () -> Unit) {
    val w = s.weather
    Row(Modifier.press(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        WeatherIcon(w, Modifier.size(34.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            val place = w?.place.orEmpty()
            if (place.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Ic.pin, null, tint = C.soft, modifier = Modifier.size(11.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(place, style = body(11.5.sp, FontWeight.SemiBold, C.soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (w == null) {
                Text("--° / --°", style = hud(20.sp, FontWeight.Bold, C.ink))
                Text("${todayLabel()} · " + if (hasLocation) "날씨 불러오는 중" else "눌러서 날씨 켜기", style = body(12.5.sp, color = C.soft))
            } else {
                Text(
                    buildAnnotatedString {
                        append("${w.lo}° ")
                        withStyle(SpanStyle(color = C.soft, fontWeight = FontWeight.SemiBold)) { append("/") }
                        append(" ${w.hi}°")
                    },
                    style = hud(20.sp, FontWeight.Bold, C.ink),
                )
                Text(
                    buildAnnotatedString {
                        append("${todayLabel()} · ")
                        withStyle(SpanStyle(color = C.cy)) { append(if (w.rain >= 30) "${w.rainWhen} 비 ${w.rain}%".trim() else "비 ${w.rain}%") }
                    },
                    style = body(12.5.sp, color = C.soft),
                )
            }
        }
    }
}

@Composable
fun WeatherIcon(w: Weather?, modifier: Modifier = Modifier) {
    val rainy = (w?.rain ?: 0) >= 40
    Canvas(modifier) {
        val k = size.width / 34f
        drawCircle(C.gold, 6f * k, Offset(13f * k, 12f * k))
        if (w == null || w.rain >= 20) {
            val cloud = Path().apply {
                moveTo(10f * k, 26f * k); lineTo(25f * k, 26f * k)
                cubicTo(31.6f * k, 26f * k, 31.6f * k, 16f * k, 25f * k, 16f * k)
                cubicTo(23.5f * k, 10f * k, 13.5f * k, 10f * k, 11.7f * k, 17.8f * k)
                cubicTo(6f * k, 18f * k, 5f * k, 26f * k, 10f * k, 26f * k)
                close()
            }
            drawPath(cloud, C.soft)
        }
        if (rainy) {
            for (x in listOf(13f, 18f, 23f)) drawLine(C.cy, Offset(x * k, 29f * k), Offset((x - 1) * k, 31f * k), 2f * k, cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun HomeCard(tag: String, text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(C.pn)
            .press(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(tag, style = hud(11.sp, FontWeight.SemiBold, C.gold, 0.12.sp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = body(14.sp, FontWeight.Bold, C.ink), modifier = Modifier.weight(1f))
        Text("보기 ›", style = body(13.sp, color = C.soft))
    }
}
