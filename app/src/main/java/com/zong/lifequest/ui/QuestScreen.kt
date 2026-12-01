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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zong.lifequest.domain.AppState
import com.zong.lifequest.domain.uncheckSide
import com.zong.lifequest.domain.failSide
import com.zong.lifequest.domain.unfailSide
import com.zong.lifequest.domain.sideFailedThisPeriod
import com.zong.lifequest.domain.wgPaid
import com.zong.lifequest.domain.wgReward
import com.zong.lifequest.domain.wgDone
import com.zong.lifequest.domain.weeklyGoals
import com.zong.lifequest.domain.weekTarget
import com.zong.lifequest.domain.Cat
import com.zong.lifequest.domain.SideAuto
import com.zong.lifequest.domain.SideKind
import com.zong.lifequest.domain.activeCats
import com.zong.lifequest.domain.checkSide
import com.zong.lifequest.domain.questMeta
import com.zong.lifequest.domain.reward
import com.zong.lifequest.domain.sideDoneThisPeriod
import com.zong.lifequest.domain.toggleSide
import com.zong.lifequest.domain.weekDone
import com.zong.lifequest.domain.weekReward
import com.zong.lifequest.domain.weekStart
import com.zong.lifequest.domain.won
import com.zong.lifequest.domain.wk
import com.zong.lifequest.domain.weekAnchor
import com.zong.lifequest.domain.weekRule
import com.zong.lifequest.domain.weekRangeText
import com.zong.lifequest.ui.theme.C
import com.zong.lifequest.ui.theme.body
import com.zong.lifequest.ui.theme.col
import com.zong.lifequest.ui.theme.hud

@Composable
fun SegTabs(labels: List<String>, sel: Int, onSel: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(C.pn)
            .padding(4.dp),
    ) {
        labels.forEachIndexed { i, l ->
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (i == sel) C.pn2 else C.pn)
                    .press(scaleTo = 0.98f) { onSel(i) }
                    .padding(10.dp),
                contentAlignment = Alignment.Center,
            ) { Text(l, style = body(14.sp, FontWeight.Bold, if (i == sel) C.ink else C.soft)) }
        }
    }
}

@Composable
fun QuestScreen(ui: UiState, s: AppState) {
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 100.dp),
        ) {
            SegTabs(listOf("메인 퀘스트", "서브 퀘스트"), ui.questSeg) { ui.questSeg = it }
            Spacer(Modifier.height(12.dp))
            if (ui.questSeg == 0) MainQuests(ui, s) else SideQuests(ui, s)
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(18.dp)) {
            if (ui.questSeg == 0) PressButton("퀘스트 추가", icon = Ic.plus) { ui.open(Sheet.QuestEdit(0)) }
            else PressButton("서브퀘스트 추가", icon = Ic.plus) { ui.open(Sheet.SideEdit(0)) }
        }
    }
}

@Composable
private fun MainQuests(ui: UiState, s: AppState) {
    val cats = s.activeCats()
    if (cats.isNotEmpty()) {
        SecHeader("주간 퀘스트", trailing = s.weekRangeText())
        Text(s.weekRule() + " · 주가 바뀌면 횟수가 새로 시작돼요", style = body(12.5.sp, color = C.soft), modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        Panel(pad = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
            cats.forEachIndexed { i, k ->
                if (i > 0) Divider()
                WeeklyRow(ui, s, k)
            }
        }
    }
    for (k in Cat.entries) {
        val list = s.quests.filter { it.cat == k }
        Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
            Text(k.abbr, style = hud(15.sp, FontWeight.Bold, k.col, 0.06.sp))
            Spacer(Modifier.width(8.dp))
            Text(k.label, style = body(13.sp, color = C.soft))
        }
        Panel(pad = PaddingValues(horizontal = 16.dp, vertical = 2.dp)) {
            if (list.isEmpty()) CenterText("아직 없어요")
            list.forEachIndexed { i, q ->
                if (i > 0) Divider()
                val r = s.reward(q)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .alpha(if (q.active) 1f else 0.4f)
                        .press(scaleTo = 0.99f) { ui.open(Sheet.QuestEdit(q.id)) }
                        .padding(vertical = 12.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(q.title + if (q.wake) "  ⏰" else "", style = body(15.sp, FontWeight.Medium, C.ink))
                        Text(questMeta(q) + if (q.active) "" else " · 쉬는 중", style = body(12.5.sp, color = C.soft), modifier = Modifier.padding(top = 2.dp))
                    }
                    Text(
                        "+${won(r.won)}" + if (r.boost) " ▲" else "",
                        style = hud(13.sp, FontWeight.SemiBold, if (r.boost) k.col else C.gold),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyRow(ui: UiState, s: AppState, k: Cat) {
    val goals = s.weeklyGoals().filter { it.cat == k }
    goals.forEachIndexed { i, g ->
        val d = s.wgDone(g)
        val p = (d.toFloat() / g.target).coerceIn(0f, 1f)
        val paid = s.wgPaid(g)
        Row(
            Modifier
                .fillMaxWidth()
                .press(scaleTo = 0.99f) { ui.open(Sheet.Weekly(k)) }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (i == 0) k.abbr else "", style = hud(13.sp, FontWeight.Bold, k.col, 0.06.sp), modifier = Modifier.width(38.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(g.title, style = body(14.sp, FontWeight.Medium, C.ink), maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(6.dp))
                    Text("$d/${g.target}", style = hud(12.sp, FontWeight.SemiBold, C.soft))
                }
                Spacer(Modifier.height(6.dp))
                HudBar(p, k.col, height = 7.dp)
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (p >= 1f || paid) Text("완료", style = body(13.sp, FontWeight.Bold, C.aq))
                else Text("${(p * 100).toInt()}%", style = hud(13.sp, FontWeight.SemiBold, C.ink))
                Text("+${won(s.wgReward(g))}", style = hud(12.sp, FontWeight.SemiBold, C.gold))
            }
        }
    }
}

@Composable
private fun SideQuests(ui: UiState, s: AppState) {
    val p = LocalPlatform.current
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(C.pn)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text("결제 분류, 생활비 절약, 월급 나눠 담기, 무지출 데이는 앱이 알아서 확인해요. 직접 만든 서브퀘스트는 기간마다 한 번 체크해요.", style = body(13.sp, color = C.soft))
    }
    Spacer(Modifier.height(12.dp))
    Panel(pad = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
        s.side.forEachIndexed { i, x ->
            if (i > 0) Divider()
            val doneP = s.sideDoneThisPeriod(x)
            Row(Modifier.fillMaxWidth().padding(vertical = 13.dp, horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier
                        .weight(1f)
                        .alpha(if (x.active) 1f else 0.45f)
                        .press(scaleTo = 0.99f) { ui.open(Sheet.SideEdit(x.id)) },
                ) {
                    Text(x.title, style = body(15.sp, FontWeight.Medium, C.ink))
                    val rw = when (x.kind) {
                        SideKind.XP -> "+${x.value} EXP"
                        SideKind.WON -> "+${won(x.value.toLong())}"
                        SideKind.PCT -> "남은 생활비의 ${x.value}%"
                    }
                    Text(
                        "${x.period.label} · $rw" + if (x.auto != null) " · 자동" else "",
                        style = body(12.5.sp, color = if (x.kind == SideKind.XP) C.cy else C.gold),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                val failP = s.sideFailedThisPeriod(x)
                if (x.auto == null && x.active && failP) {
                    GhostButton("실패", color = C.pn2, textColor = C.red) {
                        ui.store.update { it.unfailSide(x.id) }
                        p.haptic(Haptic.TICK)
                        ui.toast("실패 처리를 취소했어요")
                    }
                    Spacer(Modifier.width(10.dp))
                } else if (x.auto == null && x.active) {
                    if (!doneP) {
                        GhostButton("실패", color = C.pn2, textColor = C.soft) {
                            ui.store.update { it.failSide(x.id) }
                            p.haptic(Haptic.TICK)
                            ui.toast("이번엔 실패로 기록했어요. 벌점은 없어요")
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    GhostButton(if (doneP) "완료 ✓" else "체크", color = if (doneP) C.pn2 else C.amb, textColor = if (doneP) C.aq else C.onAmb) {
                        if (doneP) {
                            ui.store.update { it.uncheckSide(x.id) }
                            p.haptic(Haptic.TICK)
                            ui.toast("체크를 취소했어요")
                        } else {
                            val ups = ui.store.updateWith { it.checkSide(x.id) }
                            p.haptic(Haptic.SUCCESS); p.sfx(Sfx.COMPLETE)
                            ui.toast("${x.title} 완료")
                            if (ups > 0) ui.fx.levelUp = ui.store.value.lv
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                }
                Toggle(x.active) { p.haptic(Haptic.TICK); ui.store.update { it.toggleSide(x.id) } }
            }
        }
    }
    val auto = s.side.firstOrNull { it.auto == SideAuto.PAY }
    if (auto != null) Text(
        "오늘 결제 알림 ${s.quickOk}/${s.quickN} 처리 · 하루가 끝나면 판정해요 (보류는 처리 안 한 것으로 세요)",
        style = body(12.sp, color = C.faint), modifier = Modifier.padding(top = 10.dp, start = 4.dp),
    )
}
