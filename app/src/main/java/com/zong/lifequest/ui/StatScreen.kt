package com.zong.lifequest.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zong.lifequest.domain.AppState
import com.zong.lifequest.domain.Bal
import com.zong.lifequest.domain.Cat
import com.zong.lifequest.domain.activeCats
import com.zong.lifequest.domain.earnedPts
import com.zong.lifequest.domain.shares
import com.zong.lifequest.domain.statOf
import com.zong.lifequest.ui.theme.C
import com.zong.lifequest.ui.theme.body
import com.zong.lifequest.ui.theme.col
import com.zong.lifequest.ui.theme.hud
import kotlin.math.roundToInt

@Composable
fun StatScreen(ui: UiState, s: AppState) {
    val p = LocalPlatform.current
    val sh = s.shares()
    val cats = s.activeCats()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
    ) {
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${s.pts}", style = hud(44.sp, FontWeight.Bold, C.amb))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("남은 포인트", style = body(14.sp, FontWeight.Bold, C.ink))
                    Text("이번 목표에서 ${s.earnedPts()}/${Bal.PTS_MAX}점 받음 · 레벨업마다 1점", style = body(12.sp, color = C.soft))
                }
            }
            Text("보상 비율", style = body(13.sp, color = C.soft), modifier = Modifier.padding(top = 14.dp))
            Row(
                Modifier
                    .padding(top = 12.dp, bottom = 10.dp)
                    .fillMaxWidth()
                    .height(16.dp)
                    .clip(RoundedCornerShape(99.dp)),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                for (c in cats) {
                    val w = (sh[c] ?: 0.0).toFloat()
                    if (w > 0f) Box(Modifier.weight(w).height(16.dp).background(c.col))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (c in cats) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(c.col))
                        Spacer(Modifier.width(5.dp))
                        Text(c.abbr, style = body(12.sp, color = C.soft))
                        Spacer(Modifier.width(3.dp))
                        Text("${((sh[c] ?: 0.0) * 100).roundToInt()}%", style = hud(12.sp, FontWeight.SemiBold, C.ink))
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Panel(pad = PaddingValues(8.dp)) {
            for (c in Cat.entries) StatRow(ui, s, c, p)
        }

        val k = ui.selStat
        val v = s.statOf(k)
        SecHeader("${k.abbr} 보너스")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Bal.TIER_TEXT.forEachIndexed { j, t ->
                val on = v >= (j + 1) * 5
                TreeNode(k, (j + 1) * 5, t, on)
            }
        }

        val act = Cat.entries.flatMap { c -> Bal.TIER_TEXT.mapIndexedNotNull { j, t -> if (s.statOf(c) >= (j + 1) * 5) c to t else null } }
        SecHeader("지금 받는 보너스", trailing = "${act.size}개")
        Panel {
            if (act.isEmpty()) CenterText("아직 없어요. 5점마다 하나씩 열려요")
            for ((c, t) in act) {
                Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(c.abbr, style = hud(12.sp, FontWeight.SemiBold, c.col, 0.06.sp), modifier = Modifier.width(40.dp))
                    Text(t, style = body(14.sp, color = C.ink))
                }
            }
        }
        Text(
            "스탯은 그 분류 퀘스트의 보상 몫을 키워요 (1점당 +12%, WIL은 +16%, 포커스 스탯은 1.5배). 재분배는 없고, 새 목표를 시작하면 레벨과 스탯이 처음으로 돌아가요.",
            style = body(12.sp, color = C.faint),
            modifier = Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp),
        )
    }
}

@Composable
private fun StatRow(ui: UiState, s: AppState, c: Cat, p: Platform) {
    val n = s.statOf(c)
    val sel = ui.selStat == c
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (sel) C.pn2 else Color.Transparent)
            .press(scaleTo = 0.99f) { ui.selStat = c }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(54.dp)) {
            Text(c.abbr, style = hud(17.sp, FontWeight.Bold, c.col, 0.06.sp))
            Text(c.label, style = body(11.5.sp, color = C.soft), modifier = Modifier.padding(top = 3.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 5.dp), verticalAlignment = Alignment.Bottom) {
                Text(if (s.focus == c) "포커스" else "", style = body(12.sp, color = C.soft), modifier = Modifier.weight(1f))
                Text("$n", style = hud(16.sp, FontWeight.Bold, C.ink))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (t in 0 until 4) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (j in 0 until 5) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (t * 5 + j < n) c.col else C.bg),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        val can = s.pts > 0 && n < Bal.PTS_MAX
        Box(Modifier.fxAnchor(ui.fx, "plus${c.name}")) {
            PressButton("+", enabled = can, compact = true, modifier = Modifier.width(44.dp)) {
                ui.addStatPoint(c, p, ui.fx.anchor("plus${c.name}"))
            }
        }
    }
}

@Composable
private fun TreeNode(c: Cat, lv: Int, text: String, on: Boolean) {
    val pop = remember { Animatable(1f) }
    LaunchedEffect(on) {
        if (on) { pop.snapTo(0.85f); pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 400f)) }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
            .clip(RoundedCornerShape(14.dp))
            .background(C.pn2)
            .border(1.5.dp, if (on) c.col.copy(alpha = 0.7f) else Color.Transparent, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$lv", style = hud(15.sp, FontWeight.Bold, if (on) c.col else C.faint), modifier = Modifier.width(44.dp))
        Text(text, style = body(14.sp, color = if (on) C.ink else C.soft), modifier = Modifier.weight(1f))
        Text(if (on) "ON" else "LOCK", style = hud(11.sp, FontWeight.SemiBold, if (on) c.col else C.faint, 0.08.sp))
    }
}
