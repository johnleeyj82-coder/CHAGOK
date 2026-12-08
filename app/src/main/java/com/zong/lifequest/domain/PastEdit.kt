package com.zong.lifequest.domain

import kotlin.math.max

// ───────────────────────── 지난 기록 고치기 (잔디 칸) ─────────────────────────
//
// 깜빡하고 체크 못 한 날을 나중에 바로잡는다. 오늘은 홈 체크리스트에서 하고, 여기서는 어제부터 7일 전까지.
// - 완료로 바꾸면 그 퀘스트의 기본 보상(크리티컬·제시간 보너스 없이)과 EXP 를 그날 몫으로 받는다.
//   주간 목표를 채우게 되면 그 주의 주간 보상도, 그날이 '다 깬 날'이 되면 연속 달성 보너스도 받는다.
// - 완료를 취소하면 그때 받은 보상을 되돌린다 (레벨은 내려가지 않는다. 오늘 완료 취소와 같다).
// - 연속 달성은 고친 날이 '다 깬 날'이 되거나 아니게 되면 기록을 따라 다시 센다.

/** 며칠 전까지 고칠 수 있는지 */
const val PAST_EDIT_DAYS = 7

/** pastPaid 에서 연속 달성 보너스를 담는 키 */
const val STREAK_KEY = -1

/** 그날 기록을 고칠 수 있는지: 어제~7일 전, 앱을 쓰기 시작한 뒤, 지금 목표를 시작한 뒤 */
fun AppState.canEditPast(d: Long): Boolean {
    val low = maxOf(since, goal?.startDay ?: 0L, today - PAST_EDIT_DAYS)
    return d < today && d >= low
}

/** 그날 퀘스트를 다 깼는지 (퀘스트가 없던 날은 false) */
fun AppState.fullDay(d: Long): Boolean {
    val sch = questsOn(d)
    val done = doneLog[d].orEmpty()
    return sch.isNotEmpty() && sch.all { it.id in done }
}

/** 지난 날짜 몫으로 저금통에 넣거나 뺀다 (그날 모은 돈에 기록) */
private fun AppState.addSavedOn(d: Long, n: Long): AppState {
    val g = goal ?: return this
    if (n == 0L) return this
    val e = (dayEarn[d] ?: 0L) + n
    return copy(goal = g.copy(saved = max(0, g.saved + n)), dayEarn = dayEarn + (d to e))
}

private fun AppState.paidOn(d: Long, key: Int): Completion? = pastPaid[d]?.get(key)

private fun AppState.setPaid(d: Long, key: Int, c: Completion?): AppState {
    val m = pastPaid[d].orEmpty()
    val nm = if (c == null) m - key else m + (key to c)
    return copy(pastPaid = if (nm.isEmpty()) pastPaid - d else pastPaid + (d to nm))
}

/** 그 주(시작일 기준 7일) 목표 g 의 완료 횟수 */
private fun AppState.wgDoneInWeek(g: WGoal, ws: Long): Int =
    doneLog.filterKeys { it in ws..minOf(ws + 6, today) }.values.sumOf { l -> l.count { it in g.questIds } }

data class StreakChain(val n: Int, val head: Long?, val prev: Long?)

/**
 * from 부터 거꾸로 걸으며 이어진 '다 깬 날'을 센다. 퀘스트 없는 날은 건너뛰고,
 * 오늘은 아직 진행 중이라 다 못 깼어도 끊기지 않는다. 연속 보호막을 쓴 주의 하루는 이어 준다.
 */
fun AppState.streakChain(from: Long): StreakChain {
    val low = maxOf(since, goal?.startDay ?: 0L)
    var n = 0
    val marks = ArrayList<Long>()
    var bridge: Long? = null
    val used = HashSet<Long>()
    var d = from
    while (d >= low && from - d <= 400) {
        val sch = questsOn(d)
        if (sch.isNotEmpty()) {
            val done = doneLog[d].orEmpty()
            when {
                sch.all { it.id in done } -> {
                    n++
                    bridge?.let { marks += it }
                    bridge = null
                    marks += d
                }
                d == today -> {}
                has(Eff.STREAK_SHIELD) && shieldWeek == wk(d) && bridge == null && used.add(wk(d)) -> bridge = d
                else -> break
            }
        }
        d--
    }
    val head = marks.getOrNull(0)
    val prev = marks.getOrNull(1)
    return StreakChain(n, head, prev)
}

/** 연속 달성을 기록에서 다시 센다 */
private fun AppState.recountStreak(): AppState {
    val c = streakChain(today)
    val bonusToday = if (c.head == today) streakBonusToday else 0
    return copy(streak = c.n, streakDay = c.head, prevStreakDay = c.prev, streakBonusToday = bonusToday)
}

/**
 * 지난 날 퀘스트 하나를 완료·실패·못 함 중 하나로 바꾼다.
 * mark 는 DONE, FAILED, MISSED 만 받는다. 고칠 수 없는 날이거나 바뀐 게 없으면 그대로 돌려준다.
 */
fun AppState.setPastMark(d: Long, id: Int, mark: DayMark): AppState {
    if (!canEditPast(d) || mark !in setOf(DayMark.DONE, DayMark.FAILED, DayMark.MISSED)) return this
    val q = quests.firstOrNull { it.id == id } ?: return this
    val wasDone = id in doneLog[d].orEmpty()
    val wasFailed = id in failed[d].orEmpty()
    if (!wasDone && questsOn(d).none { it.id == id }) return this
    val cur = when { wasDone -> DayMark.DONE; wasFailed -> DayMark.FAILED; else -> DayMark.MISSED }
    if (cur == mark) return this

    val fullBefore = fullDay(d)
    var s = this

    // 실패 표시
    val fl = s.failed[d].orEmpty() - id
    val nf = if (mark == DayMark.FAILED) fl + id else fl
    s = s.copy(failed = if (nf.isEmpty()) s.failed - d else s.failed + (d to nf))

    val ws = wk(d)
    if (mark == DayMark.DONE) {
        val r = s.reward(q)
        val c = Completion(r.won, r.xp)
        s = s.copy(doneLog = s.doneLog + (d to s.doneLog[d].orEmpty() + id)).addSavedOn(d, c.won).setPaid(d, id, c)
        s = s.gainXp(c.xp).first
        // 주간 목표를 이번에 채웠으면 그 주 보상
        for (g in s.weeklyGoals().filter { id in it.questIds }) {
            val paid = s.weeklyPaid[ws].orEmpty()
            if (g.key !in paid && s.wgDoneInWeek(g, ws) >= g.target) {
                val wr = s.wgReward(g)
                s = s.addSavedOn(d, wr).copy(weeklyPaid = s.weeklyPaid + (ws to paid + (g.key to wr)))
            }
        }
    } else if (wasDone) {
        val r = s.reward(q)
        val c = s.paidOn(d, id) ?: Completion(r.won, r.xp)
        s = s.copy(doneLog = s.doneLog + (d to s.doneLog[d].orEmpty() - id), xp = max(0, s.xp - c.xp))
            .addSavedOn(d, -c.won).setPaid(d, id, null)
        for (g in s.weeklyGoals().filter { id in it.questIds }) {
            val paid = s.weeklyPaid[ws].orEmpty()
            val amt = paid[g.key] ?: continue
            if (s.wgDoneInWeek(g, ws) < g.target) s = s.addSavedOn(d, -amt).copy(weeklyPaid = s.weeklyPaid + (ws to paid - g.key))
        }
    }
    if (s.doneLog[d]?.isEmpty() == true) s = s.copy(doneLog = s.doneLog - d)

    // 잔디 칸 색
    val sch = s.questsOn(d)
    if (sch.isNotEmpty()) s = s.copy(hist = s.hist + (d to sch.count { it.id in s.doneLog[d].orEmpty() }.toDouble() / sch.size))

    // 다 깬 날이 되거나 아니게 되면 연속 달성 보너스와 연속 일수를 다시 맞춘다
    val fullAfter = s.fullDay(d)
    if (fullAfter != fullBefore) {
        if (fullAfter) {
            val b = s.streakBonus(s.streakChain(d).n)
            s = s.addSavedOn(d, b).setPaid(d, STREAK_KEY, Completion(b, 0))
        } else {
            val b = paidOn(d, STREAK_KEY)?.won ?: streakBonus(streakChain(d).n)
            s = s.addSavedOn(d, -b).setPaid(d, STREAK_KEY, null)
        }
        s = s.recountStreak()
    }
    return s
}
