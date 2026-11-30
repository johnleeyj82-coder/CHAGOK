package com.zong.lifequest.ui

import androidx.compose.ui.geometry.Offset
import com.zong.lifequest.domain.complete
import com.zong.lifequest.domain.isDone
import com.zong.lifequest.domain.plusStat
import com.zong.lifequest.domain.statOf
import com.zong.lifequest.domain.uncomplete
import com.zong.lifequest.domain.won
import com.zong.lifequest.domain.Cat
import com.zong.lifequest.domain.Gain
import com.zong.lifequest.ui.theme.C
import com.zong.lifequest.ui.theme.col
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 퀘스트 완료: 체크 도장 → 불꽃 → 동전이 저금통(없으면 화면 위)으로 날아감 → 금액 카운트업.
 * 소리보다 화면 연출이 중심이고, 진동은 짧게 한 번.
 */
fun UiState.clearQuest(id: Int, p: Platform, anchorKey: String = "q$id") {
    val s0 = store.value
    val q = s0.quests.firstOrNull { it.id == id } ?: return
    if (s0.isDone(id)) {
        store.update { it.uncomplete(id) }
        p.haptic(Haptic.TICK)
        toast("완료를 취소했어요")
        return
    }
    val now = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
    val g = store.updateWith { it.complete(id, nowMin = now) }
    if (g.xp == 0) return
    playGain(g, q.cat, anchorKey, p)
}

fun UiState.playGain(g: Gain, cat: Cat?, anchorKey: String, p: Platform) {
    p.haptic(Haptic.PRESS)
    p.sfx(Sfx.COMPLETE)
    val view = fx.anchors["view"]
    val from = fx.anchor(anchorKey) ?: view?.center ?: Offset(500f, 900f)
    fx.sparks(from, listOf(cat?.col ?: C.amb, C.gold))
    fx.pop(from + Offset(0f, -40f), "+${g.xp} EXP", C.cy)
    if (g.crit) { fx.pop(from + Offset(0f, -90f), "CRITICAL ×2", C.red); fx.sparks(from, listOf(C.red, C.gold), 16, 70f) }
    if (g.onTime) fx.pop(from + Offset(0f, if (g.crit) -140f else -90f), "제시간 보너스", C.gold)

    // 저금통 카드가 화면에 보이면 거기로, 아니면 화면 위쪽으로 (억지로 스크롤하지 않는다)
    val pig = fx.anchors["pig"]
    val pigVisible = pig != null && view != null && tab == Tab.HOME && pig.top >= view.top - 10 && pig.bottom <= view.bottom + 10
    val target = if (pigVisible) pig!!.center else Offset((view?.center?.x ?: 500f), (view?.top ?: 200f) + 10f)
    if (g.won > 0) fx.coins(from, target, (2 + (g.won / 400).toInt()).coerceIn(2, 6))

    scope.launch {
        delay(780)
        if (g.won > 0) {
            p.sfx(Sfx.COIN)
            fx.pop(target + Offset(0f, if (pigVisible) -40f else 30f), "+${won(g.won)}" + if (pigVisible) "" else " 저금", C.gold)
            fx.sparks(target, listOf(C.gold, C.amb), 8, 30f)
        }
        if (g.weeklyCat != null) {
            delay(500)
            p.haptic(Haptic.SUCCESS); p.sfx(Sfx.VICTORY)
            fx.banner = "WEEKLY CLEAR" to "${g.weeklyCat.abbr} 주간 퀘스트 완료 · +${won(g.weeklyWon)}"
            delay(2700)
        }
        if (g.streak != null) {
            delay(400)
            p.haptic(Haptic.SUCCESS); p.sfx(Sfx.PERFECT)
            fx.banner = "ALL CLEAR" to "연속 달성 ${g.streak}일" + if (g.streakBonus > 0) " · +${won(g.streakBonus)}" else ""
            delay(2700)
        }
        if (g.levelUps > 0) {
            delay(200)
            p.haptic(Haptic.LEVEL); p.sfx(Sfx.LEVEL)
            fx.levelUp = g.newLevel
            delay(120)
            fx.anchor("levelbox")?.let { fx.sparks(it, listOf(C.amb, C.cy, C.gold), 24, 90f) }
        }
    }
}

fun UiState.addStatPoint(c: Cat, p: Platform, anchor: Offset?) {
    val before = store.value.statOf(c)
    val s = store.update { it.plusStat(c) }
    val after = s.statOf(c)
    if (after == before) return
    selStat = c
    p.haptic(Haptic.TICK); p.sfx(Sfx.STAT)
    anchor?.let { fx.pop(it + Offset(0f, -50f), "+1", c.col); fx.sparks(it, listOf(c.col), 8, 30f) }
    if (after / 5 > before / 5) {
        p.haptic(Haptic.SUCCESS); p.sfx(Sfx.TREE)
        toast("${c.abbr} $after · 스킬을 하나 고를 수 있어요")
    }
}
