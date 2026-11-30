package com.zong.lifequest.domain

import kotlin.math.max

/**
 * 스킬(퍽). 한 분류에 5·10·15·20점을 찍을 때마다 칸이 하나 열리고, 두 개 중 하나를 고른다.
 * 고른 스킬은 바꿀 수 없고(재분배 없음), 새 목표를 시작하면 처음으로 돌아간다.
 * 같은 칸의 두 스킬은 기대 가치가 비슷하게 맞춰져 있다 (대략 그 분류 보상 +10% 안팎).
 */
enum class Eff {
    /** 그 분류 보상 비율 +v */
    CAT_BOOST,
    /** 모든 퀘스트 보상 +v */
    ALL_BOOST,
    /** 그 분류 주간 퀘스트 보상 +v */
    WEEK_BOOST,
    /** 그 분류 퀘스트가 v 확률로 보상 2배 */
    CRIT,
    /** 시작 시각 앞뒤 30분 안에 끝내면 +v */
    ON_TIME,
    /** 주 1회, 하루 놓쳐도 연속 달성 유지 */
    STREAK_SHIELD,
    /** 연속 보너스가 7·14일 대신 5·10일부터 */
    STREAK_FAST,
    /** 모든 EXP +v */
    XP_BOOST,
    /** 서브 퀘스트 보상 +v */
    SIDE_BOOST,
    /** 생활비 절약 보너스 +v */
    SAVE_BOOST,
    /** 그 분류 주간 퀘스트 목표 횟수 -1 */
    WEEK_EASY,
    /** 기상 퀘스트 다시 울림 감점 완화 (100 → 85 → 60%) */
    WAKE_SOFT,
}

data class Perk(val id: String, val cat: Cat, val tier: Int, val name: String, val desc: String, val eff: Eff, val v: Double = 0.0)

object Perks {
    private fun common(c: Cat, t1b: Perk? = null): List<Perk> = listOf(
        Perk("${c.name}_1a", c, 1, "${c.label} 보상 +10%", "이 분류 보상 비율이 커져요", Eff.CAT_BOOST, 0.10),
        t1b ?: Perk("${c.name}_1b", c, 1, "크리티컬", "${c.label} 퀘스트가 10% 확률로 보상 2배", Eff.CRIT, 0.10),
        Perk("${c.name}_2a", c, 2, "주간 보상 +30%", "${c.label} 주간 퀘스트를 깨면 30% 더", Eff.WEEK_BOOST, 0.30),
        Perk("${c.name}_2b", c, 2, "제시간 보너스", "시작 시각 앞뒤 30분 안에 끝내면 +20%", Eff.ON_TIME, 0.20),
        Perk("${c.name}_4a", c, 4, "${c.label} 보상 +30%", "이 분류 보상 비율이 크게 커져요", Eff.CAT_BOOST, 0.30),
        Perk("${c.name}_4b", c, 4, "모든 보상 +6%", "분류와 상관없이 모든 퀘스트 보상이 늘어요", Eff.ALL_BOOST, 0.06),
    )

    val ALL: List<Perk> = buildList {
        addAll(common(Cat.WIL, Perk("WIL_1b", Cat.WIL, 1, "부드러운 기상", "다시 울림 감점이 100→85→60%로 줄어요", Eff.WAKE_SOFT)))
        add(Perk("WIL_3a", Cat.WIL, 3, "연속 보호막", "일주일에 한 번, 하루 놓쳐도 연속 달성이 이어져요", Eff.STREAK_SHIELD))
        add(Perk("WIL_3b", Cat.WIL, 3, "빠른 불꽃", "연속 보너스가 7·14일 대신 5·10일부터", Eff.STREAK_FAST))
        addAll(common(Cat.INT))
        add(Perk("INT_3a", Cat.INT, 3, "빠른 성장", "모든 EXP +15%", Eff.XP_BOOST, 0.15))
        add(Perk("INT_3b", Cat.INT, 3, "요령", "공부 주간 퀘스트 목표가 1회 줄어요", Eff.WEEK_EASY))
        addAll(common(Cat.STR))
        add(Perk("STR_3a", Cat.STR, 3, "강타", "운동 크리티컬 확률 +15%", Eff.CRIT, 0.15))
        add(Perk("STR_3b", Cat.STR, 3, "운동 보상 +20%", "이 분류 보상 비율이 커져요", Eff.CAT_BOOST, 0.20))
        addAll(common(Cat.MND))
        add(Perk("MND_3a", Cat.MND, 3, "부지런한 손", "서브 퀘스트 보상 +40%", Eff.SIDE_BOOST, 0.40))
        add(Perk("MND_3b", Cat.MND, 3, "요령", "취미 주간 퀘스트 목표가 1회 줄어요", Eff.WEEK_EASY))
        addAll(common(Cat.VIT))
        add(Perk("VIT_3a", Cat.VIT, 3, "알뜰 살림", "생활비 절약 보너스 +30%", Eff.SAVE_BOOST, 0.30))
        add(Perk("VIT_3b", Cat.VIT, 3, "연속 보호막", "일주일에 한 번, 하루 놓쳐도 연속 달성이 이어져요", Eff.STREAK_SHIELD))
    }

    private val byId = ALL.associateBy { it.id }
    fun of(id: String): Perk? = byId[id]
    fun options(c: Cat, tier: Int): List<Perk> = ALL.filter { it.cat == c && it.tier == tier }.sortedBy { it.id }
    fun slot(c: Cat, tier: Int) = "${c.name}_$tier"
}

/** 지금 가진 스킬 */
fun AppState.myPerks(): List<Perk> = perks.values.mapNotNull { Perks.of(it) }

fun AppState.has(e: Eff): Boolean = myPerks().any { it.eff == e }

fun AppState.effSum(e: Eff, c: Cat? = null): Double =
    myPerks().filter { it.eff == e && (c == null || it.cat == c) }.sumOf { it.v }

/** 열렸지만 아직 고르지 않은 칸 수 */
fun AppState.openSlots(): Int = Cat.entries.sumOf { c -> (1..4).count { t -> statOf(c) >= t * 5 && Perks.slot(c, t) !in perks } }

/** 스킬 고르기. 칸이 열려 있고 아직 안 골랐을 때만 */
fun AppState.choosePerk(id: String): AppState {
    val p = Perks.of(id) ?: return this
    val slot = Perks.slot(p.cat, p.tier)
    if (slot in perks || statOf(p.cat) < p.tier * 5) return this
    return copy(perks = perks + (slot to id))
}

/** 주간 목표 하나. 분류 전체를 묶은 것(key = "INT")이거나 퀘스트 하나(key = "q12") */
data class WGoal(val key: String, val cat: Cat, val title: String, val target: Int, val questIds: Set<Int>, val share: Double)

fun AppState.weeklyGoals(): List<WGoal> = weekly.flatMap { (c, w) ->
    val qs = quests.filter { it.cat == c && it.active }
    if (!w.split || qs.isEmpty()) listOf(WGoal(c.name, c, w.title, weekTarget(c), quests.filter { it.cat == c }.map { it.id }.toSet(), 1.0))
    else {
        val tot = qs.sumOf { it.days.size }.coerceAtLeast(1)
        val easy = myPerks().count { it.eff == Eff.WEEK_EASY && it.cat == c }
        qs.map { q ->
            val t = max(1, (w.each[q.id] ?: q.days.size.coerceAtLeast(1)) - easy)
            WGoal("q${q.id}", c, "${q.title} 주 ${t}회", t, setOf(q.id), q.days.size.toDouble() / tot)
        }
    }
}

/** 이번 주 그 목표의 완료 횟수 */
fun AppState.wgDone(g: WGoal, todayDay: Long = today): Int {
    val ws = wk(todayDay)
    return doneLog.filterKeys { it in ws..todayDay }.values.sumOf { l -> l.count { it in g.questIds } }
}

fun AppState.wgReward(g: WGoal): Long = r10(weekReward(g.cat) * g.share)

fun AppState.wgPaid(g: WGoal): Boolean = weeklyPaid[wk(today)]?.containsKey(g.key) == true

/** 스킬이 반영된 주간 목표 횟수 */
fun AppState.weekTarget(c: Cat): Int {
    val w = weekly[c] ?: return 0
    val easy = myPerks().count { it.eff == Eff.WEEK_EASY && it.cat == c }
    return max(1, w.target - easy)
}
