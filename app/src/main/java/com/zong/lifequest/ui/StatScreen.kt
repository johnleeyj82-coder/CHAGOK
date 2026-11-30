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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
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
import com.zong.lifequest.domain.Perk
import com.zong.lifequest.domain.Perks
import com.zong.lifequest.domain.choosePerk
import com.zong.lifequest.domain.myPerks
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
        SecHeader("${k.abbr} 스킬", trailing = "5점마다 둘 중 하나")
        var pending by remember { mutableStateOf<String?>(null) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (t in 1..4) {
                val chosen = s.perks[Perks.slot(k, t)]
                val open = v >= t * 5
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${t * 5}", style = hud(15.sp, FontWeight.Bold, if (open) k.col else C.faint), modifier = Modifier.width(30.dp))
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (o in Perks.options(k, t)) {
                            val st = when {
                                chosen == o.id -> PerkState.ON
                                chosen != null -> PerkState.OFF
                                !open -> PerkState.LOCK
                                pending == o.id -> PerkState.ASK
                                else -> PerkState.PICK
                            }
                            PerkCard(o, k, st, Modifier.weight(1f)) {
                                if (st == PerkState.PICK) { pending = o.id; p.haptic(Haptic.TICK) }
                                else if (st == PerkState.ASK) {
                                    ui.store.update { it.choosePerk(o.id) }
                                    pending = null
                                    p.haptic(Haptic.SUCCESS); p.sfx(Sfx.TREE)
                                    ui.toast("${o.name} 스킬을 배웠어요")
                                }
                            }
                        }
                    }
                }
            }
        }

        val mine = s.myPerks().sortedBy { it.cat.ordinal * 10 + it.tier }
        SecHeader("지금 가진 스킬", trailing = "${mine.size}개")
        Panel {
            if (mine.isEmpty()) CenterText("아직 없어요. 한 분류에 5점을 찍으면 첫 스킬을 고를 수 있어요")
            for (x in mine) {
                Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(x.cat.abbr, style = hud(12.sp, FontWeight.SemiBold, x.cat.col, 0.06.sp), modifier = Modifier.width(40.dp))
                    Column {
                        Text(x.name, style = body(14.sp, FontWeight.Bold, C.ink))
                        Text(x.desc, style = body(12.sp, color = C.soft))
                    }
                }
            }
        }
        Text(
            "스탯 1점마다 그 분류 퀘스트의 보상 비율이 커져요 (+12%, WIL은 +16%). 5·10·15·20점에서 스킬 칸이 열리고, 두 개 중 하나를 골라요. 한 번 고르면 바꿀 수 없고, 새 목표를 시작하면 스탯과 스킬이 처음으로 돌아가요.",
            style = body(12.sp, color = C.faint),
            modifier = Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp),
        )
    }
}

private enum class PerkState { LOCK, PICK, ASK, ON, OFF }

@Composable
private fun PerkCard(o: Perk, c: Cat, st: PerkState, modifier: Modifier, onClick: () -> Unit) {
    val pop = remember { Animatable(1f) }
    LaunchedEffect(st) {
        if (st == PerkState.ON || st == PerkState.ASK) { pop.snapTo(0.9f); pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 400f)) }
    }
    val border = when (st) {
        PerkState.ON -> c.col
        PerkState.ASK -> C.amb
        PerkState.PICK -> c.col.copy(alpha = 0.35f)
        else -> Color.Transparent
    }
    Column(
        modifier
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = if (st == PerkState.OFF) 0.4f else 1f }
            .clip(RoundedCornerShape(14.dp))
            .background(if (st == PerkState.ON) c.col.copy(alpha = 0.16f) else C.pn2)
            .border(1.5.dp, border, RoundedCornerShape(14.dp))
            .press(enabled = st == PerkState.PICK || st == PerkState.ASK, scaleTo = 0.97f, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Text(o.name, style = body(13.sp, FontWeight.Bold, if (st == PerkState.LOCK) C.soft else C.ink), maxLines = 1)
        Text(o.desc, style = body(11.sp, color = C.soft), maxLines = 2, modifier = Modifier.padding(top = 2.dp))
        val tag = when (st) {
            PerkState.LOCK -> "LOCK"
            PerkState.PICK -> "고르기"
            PerkState.ASK -> "한 번 더 누르면 확정"
            PerkState.ON -> "ON"
            PerkState.OFF -> ""
        }
        if (tag.isNotEmpty()) Text(tag, style = hud(10.5.sp, FontWeight.SemiBold, if (st == PerkState.ASK) C.amb else if (st == PerkState.LOCK) C.faint else c.col, 0.06.sp), modifier = Modifier.padding(top = 4.dp))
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
                val slots = (1..4).count { t -> n >= t * 5 && Perks.slot(c, t) !in s.perks }
                Text(if (slots > 0) "스킬 고르기 $slots" else "", style = body(12.sp, FontWeight.Bold, C.amb), modifier = Modifier.weight(1f))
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
