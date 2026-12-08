package com.zong.lifequest.domain

import java.time.Instant
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/** 퀘스트 하나를 깼을 때 화면 연출에 필요한 결과 */
data class Gain(
    val won: Long = 0,
    val xp: Int = 0,
    val levelUps: Int = 0,
    val newLevel: Int = 0,
    /** 오늘 퀘스트를 모두 깼으면 새 연속 일수 */
    val streak: Int? = null,
    val streakBonus: Long = 0,
    val weeklyCat: Cat? = null,
    val weeklyWon: Long = 0,
    /** 크리티컬(보상 2배) 터짐 */
    val crit: Boolean = false,
    /** 제시간 보너스 받음 */
    val onTime: Boolean = false,
)

fun millisToDay(ms: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toEpochDay()

// ───────────────────────── 성장 ─────────────────────────

/** XP 를 더하고 레벨업 수를 돌려준다. 레벨업마다 스탯 포인트 +1 (기간 동안 최대 20점) */
fun AppState.gainXp(x: Int): Pair<AppState, Int> {
    var nx = xp + x
    var nl = lv
    var np = pts
    var ups = 0
    var earned = earnedPts()
    while (nx >= Bal.XP_PER_LEVEL) {
        nx -= Bal.XP_PER_LEVEL
        nl++
        ups++
        if (earned < Bal.PTS_MAX) {
            np++
            earned++
        }
    }
    return copy(xp = max(0, nx), lv = nl, pts = np) to ups
}

fun AppState.addSaved(n: Long): AppState {
    val g = goal ?: return this
    val e = (dayEarn[today] ?: 0L) + n
    return copy(goal = g.copy(saved = max(0, g.saved + n)), dayEarn = dayEarn + (today to e))
}

fun AppState.plusStat(c: Cat): AppState {
    val v = statOf(c)
    if (pts <= 0 || v >= Bal.PTS_MAX) return this
    return copy(pts = pts - 1, stats = stats + (c to v + 1))
}

// ───────────────────────── 하루 넘기기 ─────────────────────────

/**
 * 앱을 열거나 날짜가 바뀌었을 때 부른다.
 * 어제까지의 완료율을 잔디에 남기고, 끊긴 연속 달성을 정리하고, 하루·주·월 단위 서브퀘스트를 판정한다.
 */
fun AppState.rollover(t: Long): AppState {
    if (today == 0L) return copy(today = t, quickDay = t, since = if (since == 0L) t else since)
    if (t <= today) return this
    // 예전 저장 파일: 쓰기 시작한 날을 목표 시작일로 본다
    var s = if (since == 0L) copy(since = minOf(today, goal?.startDay ?: today)) else this
    val old = today
    val msgs = ArrayList<String>()

    // 1) 잔디: 마지막으로 연 날의 완료율
    val sched = questsOn(old)
    if (sched.isNotEmpty()) {
        val done = sched.count { doneToday.containsKey(it.id) }
        s = s.copy(hist = s.hist + (old to done.toDouble() / sched.size))
    }

    // 2) 연속 달성: 마지막으로 다 깬 날 이후 퀘스트가 있던 날을 놓쳤으면 끊긴다
    val last = s.streakDay
    if (s.streak > 0 && last != null) {
        var d = last + 1
        var broken = false
        var guard = 0
        while (d < t && guard < 400) {
            if (s.questsOn(d).isNotEmpty()) { broken = true; break }
            d++; guard++
        }
        // 연속 보호막: 주 1회, 놓친 하루를 덮는다 (그다음 날도 놓쳤으면 끊긴다)
        if (broken && s.has(Eff.STREAK_SHIELD) && s.shieldWeek != s.wk(d)) {
            var e = d + 1
            var again = false
            while (e < t && e - d < 400) {
                if (s.questsOn(e).isNotEmpty()) { again = true; break }
                e++
            }
            if (!again) {
                s = s.copy(streakDay = d, shieldWeek = s.wk(d))
                msgs += "연속 보호막이 ${s.streak}일 연속 달성을 지켰어요"
                broken = false
            }
        }
        if (broken) {
            msgs += "연속 달성이 ${s.streak}일에서 끊겼어요. 오늘부터 다시 시작해요"
            s = s.copy(streak = 0, streakDay = null, prevStreakDay = null)
        }
    }

    // 3) 결제 바로 분류하기 (하루가 끝날 때 판정)
    val pay = s.side.firstOrNull { it.auto == SideAuto.PAY && it.active }
    if (pay != null && s.quickN > 0 && s.quickOk >= s.quickN) {
        s = s.payoutSide(pay)
        msgs += "어제 결제 알림을 모두 바로 분류했어요 · ${sideRewardText(pay)}"
    }

    // 4) 무지출 데이 (주 1회)
    val ns = s.side.firstOrNull { it.auto == SideAuto.NO_SPEND && it.active }
    if (ns != null) {
        val y = t - 1
        val spentY = s.pays.any { it.kind == PayKind.SPEND && !it.ignored && millisToDay(it.timeMillis) == y }
        val doneThisWeek = ns.lastDoneDay?.let { s.wk(it) == s.wk(y) } ?: false
        if (!spentY && !doneThisWeek && y >= old) {
            s = s.payoutSide(ns).let { st -> st.copy(side = st.side.map { if (it.id == ns.id) it.copy(lastDoneDay = y) else it }) }
            msgs += "무지출 데이 달성 · ${sideRewardText(ns)}"
        }
    }

    // 5) 월이 바뀌면 생활비 절약 보너스
    val oldMonth = monthKey(old)
    // 그달 1일부터 쓰고 있었던 달만 판정 (중간에 설치한 달은 남은 생활비가 실제보다 커 보여서 제외)
    val monthFirst = java.time.LocalDate.ofEpochDay(old).withDayOfMonth(1).toEpochDay()
    if (monthKey(t) != oldMonth && oldMonth !in s.budgetPaidMonths && s.since in 1..monthFirst) {
        val b = s.side.firstOrNull { it.auto == SideAuto.BUDGET && it.active }
        if (b != null && s.goal != null) {
            val left = s.budget - s.spentIn(oldMonth)
            if (left > 0) {
                val bonus = s.budgetBonus(left, b)
                if (bonus > 0) {
                    s = s.addSaved(bonus)
                    msgs += "지난달 생활비 ${won(left)} 남겨서 절약 보너스 +${won(bonus)}"
                }
            }
            s = s.copy(budgetPaidMonths = s.budgetPaidMonths + oldMonth)
        }
    }

    // 6) 오늘 기록 비우기, 오래된 기록 정리
    // 잔디(최대 26주)에서 지난 기록을 볼 수 있게 넉넉히 남긴다
    val keepFrom = t - 400
    s = s.copy(
        today = t,
        doneToday = emptyMap(),
        memoToday = emptySet(),
        streakBonusToday = 0,
        quickDay = t, quickN = 0, quickOk = 0,
        doneLog = s.doneLog.filterKeys { it >= keepFrom },
        skipped = s.skipped.filterKeys { it >= keepFrom },
        failed = s.failed.filterKeys { it >= t - 400 },
        moved = s.moved.filterKeys { it >= keepFrom },
        dayEarn = s.dayEarn.filterKeys { it >= keepFrom },
        pastPaid = (s.pastPaid + (old to (doneToday + (if (streakDay == old && streakBonusToday > 0) mapOf(STREAK_KEY to Completion(streakBonusToday, 0)) else emptyMap()))))
            .filterKeys { it >= t - PAST_EDIT_DAYS - 1 },
        weeklyPaid = s.weeklyPaid.filterKeys { it >= s.wk(t) - 7 },
        pays = s.pays.sortedByDescending { it.timeMillis }.take(600),
        inbox = s.inbox + msgs,
    )
    return s
}

/**
 * 생활비 절약 보너스. 남긴 돈과 절약 목표를 함께 본다.
 * 남긴 돈의 20%에서 시작해서, 절약 목표에 가까울수록 50%까지 올라간다.
 * 목표를 넘겨 남긴 부분은 60%를 쳐준다. 상한은 목표 금액의 20%.
 */
fun AppState.budgetBonus(left: Long, b: SideQuest? = null): Long {
    val g = goal ?: return 0
    if (left <= 0) return 0
    val tgt = saveGoal.coerceAtLeast(1)
    val inGoal = min(left, tgt).toDouble()
    val over = (left - tgt).coerceAtLeast(0).toDouble()
    val rate = Bal.SAVE_BASE + (Bal.SAVE_FULL - Bal.SAVE_BASE) * (inGoal / tgt)
    val raw = (inGoal * rate + over * Bal.SAVE_OVER) * (1 + effSum(Eff.SAVE_BOOST))
    return min(r10(raw), r10(g.price * Bal.BUDGET_CAP))
}

/**
 * 생활비 계획. 생활비(budget)에서 남길 돈(saveGoal)을 빼면 이번 달 쓸 돈(cap).
 * 오늘까지 적정 지출(paceNow)과 실제 지출을 비교하고, 이 속도면 월말에 남는 돈(projLeft)을 본다.
 * 월초 며칠은 표본이 적어서 계획 속도보다 낙관적으로 보지 않는다.
 */
data class SavePlan(val cap: Long, val spent: Long, val paceNow: Long, val projLeft: Long, val day: Int, val days: Int) {
    val onTrack: Boolean get() = spent <= paceNow
    val perDayLeft: Long get() = if (days - day + 1 <= 0) 0 else ((cap - spent).coerceAtLeast(0)) / (days - day + 1)
}

fun AppState.savePlan(spent: Long, todayDay: Long = today): SavePlan {
    val d = java.time.LocalDate.ofEpochDay(todayDay)
    val days = d.lengthOfMonth(); val day = d.dayOfMonth
    val cap = (budget - saveGoal).coerceAtLeast(0)
    val paceNow = cap * day / days
    val myRate = spent.toDouble() / day
    val planRate = cap.toDouble() / days
    val rate = if (day < 7) max(myRate, planRate) else myRate
    val projSpent = (max(spent.toDouble(), rate * day) + rate * (days - day)).toLong()
    return SavePlan(cap, spent, paceNow, ((budget - projSpent) / 1000.0).roundToLong() * 1000, day, days)
}

fun AppState.spentIn(month: String): Long =
    pays.filter { it.kind == PayKind.SPEND && !it.ignored && monthKey(millisToDay(it.timeMillis)) == month }.sumOf { it.amount }

fun AppState.sideRewardText(x: SideQuest): String = when (x.kind) {
    SideKind.XP -> "+${x.value} EXP"
    SideKind.WON -> "+${won(x.value.toLong())}"
    SideKind.PCT -> "남은 돈의 ${x.value}%"
}

/** 서브 퀘스트 보상 지급 (PCT 는 월말 판정에서 따로 처리) */
fun AppState.payoutSide(x: SideQuest): AppState {
    val k = 1 + effSum(Eff.SIDE_BOOST)
    return when (x.kind) {
        SideKind.XP -> gainXp((x.value * k).roundToLong().toInt()).first
        SideKind.WON -> addSaved(r10(x.value * k))
        SideKind.PCT -> this
    }
}

// ───────────────────────── 퀘스트 완료 ─────────────────────────

/**
 * factor: 기상 퀘스트에서 다시 울림을 누른 만큼 보상을 줄일 때 쓴다
 * nowMin: 지금 시각(분). 제시간 보너스 판정에 쓴다. 모르면 null
 * roll: 0~1 난수. 크리티컬 판정에 쓴다 (테스트에서 고정할 수 있게)
 */
fun AppState.complete(id: Int, factor: Double = 1.0, nowMin: Int? = null, roll: Double = Math.random()): Pair<AppState, Gain> {
    val q = quests.firstOrNull { it.id == id } ?: return this to Gain()
    if (doneToday.containsKey(id)) return this to Gain()
    if (isFailed(id)) return unfailQuest(id).complete(id, factor, nowMin, roll)
    val r = reward(q)
    val crit = roll < effSum(Eff.CRIT, q.cat)
    val onTime = q.startMin != null && nowMin != null && kotlin.math.abs(nowMin - q.startMin) <= 30 && effSum(Eff.ON_TIME, q.cat) > 0
    val mult = factor * (if (crit) 2.0 else 1.0) * (if (onTime) 1 + effSum(Eff.ON_TIME, q.cat) else 1.0)
    val wonQ = r10(r.won * mult)
    val xpQ = max(1, (r.xp * factor).roundToLong().toInt())

    var s = copy(
        doneToday = doneToday + (id to Completion(wonQ, xpQ)),
        doneLog = doneLog + (today to ((doneLog[today] ?: emptyList()) + id)),
    ).addSaved(wonQ)
    val (s2, ups) = s.gainXp(xpQ)
    s = s2

    var gain = Gain(won = wonQ, xp = xpQ, levelUps = ups, newLevel = s.lv, crit = crit, onTime = onTime)

    // 주간 퀘스트: 목표 횟수를 채운 순간 그 몫을 받는다 (분류 묶음 또는 퀘스트별)
    val ws = wk(today)
    for (g in s.weeklyGoals().filter { id in it.questIds }) {
        val paidThisWeek = s.weeklyPaid[ws] ?: emptyMap()
        if (g.key !in paidThisWeek && s.wgDone(g) >= g.target) {
            val wr = s.wgReward(g)
            s = s.addSaved(wr).copy(weeklyPaid = s.weeklyPaid + (ws to paidThisWeek + (g.key to wr)))
            gain = gain.copy(weeklyCat = q.cat, weeklyWon = gain.weeklyWon + wr)
        }
    }

    // 오늘 퀘스트를 다 깼으면 연속 달성
    val sched = s.questsOn(today)
    if (sched.isNotEmpty() && sched.all { s.doneToday.containsKey(it.id) } && s.streakDay != today) {
        val n = s.streak + 1
        val bonus = s.streakBonus(n)
        s = s.copy(streak = n, prevStreakDay = s.streakDay, streakDay = today, streakBonusToday = bonus).addSaved(bonus)
        gain = gain.copy(streak = n, streakBonus = bonus)
    }
    return s to gain
}

fun AppState.uncomplete(id: Int): AppState {
    val c = doneToday[id] ?: return this
    val q = quests.firstOrNull { it.id == id }
    var s = copy(
        doneToday = doneToday - id,
        doneLog = doneLog + (today to ((doneLog[today] ?: emptyList()) - id)),
        xp = max(0, xp - c.xp),
    ).addSaved(-c.won)
    if (s.streakDay == today) {
        s = s.copy(streak = max(0, s.streak - 1), streakDay = s.prevStreakDay, streakBonusToday = 0).addSaved(-streakBonusToday)
    }
    if (q != null) {
        val ws = wk(today)
        for (g in s.weeklyGoals().filter { id in it.questIds }) {
            val paid = s.weeklyPaid[ws] ?: emptyMap()
            val amt = paid[g.key] ?: continue
            if (s.wgDone(g) < g.target) s = s.addSaved(-amt).copy(weeklyPaid = s.weeklyPaid + (ws to paid - g.key))
        }
    }
    return s
}

fun AppState.toggleMemo(id: Int): AppState =
    copy(memoToday = if (id in memoToday) memoToday - id else memoToday + id)

/** 알람을 껐을 때 오늘의 기상 퀘스트를 완료한다. 다시 울림 1번마다 보상이 줄어든다 (500 → 300 → 100) */
fun AppState.completeWake(snoozes: Int, nowMin: Int? = null): Pair<AppState, Gain> {
    val q = questsOn(today).firstOrNull { it.wake && !doneToday.containsKey(it.id) } ?: return this to Gain()
    val soft = has(Eff.WAKE_SOFT)
    val f = when (snoozes) {
        0 -> 1.0
        1 -> if (soft) 0.85 else 0.6
        else -> if (soft) 0.6 else 0.2
    }
    return complete(q.id, f, nowMin)
}

// ───────────────────────── 퀘스트 편집 ─────────────────────────

fun AppState.upsertQuest(q: Quest): AppState {
    var list = quests
    // 기상 퀘스트는 하나만
    if (q.wake) list = list.map { if (it.id != q.id && it.wake) it.copy(wake = false) else it }
    return if (q.id > 0 && list.any { it.id == q.id }) {
        copy(quests = list.map { if (it.id == q.id) q else it })
    } else {
        copy(quests = list + q.copy(id = nextId), nextId = nextId + 1)
    }
}

/** 오늘 퀘스트를 미룰 수 있는지: 아직 안 깼고, 이미 한 번 미룬 게 아니고, 하루 2개까지 */
fun AppState.canPostpone(id: Int): Boolean =
    !isDone(id) && !isFailed(id) && questsOn(today).any { it.id == id } && id !in moved[today].orEmpty() && skipped[today].orEmpty().size < 2

/**
 * 놓친(못 할 것 같은) 퀘스트를 내일로 미룬다. 오늘 일정에서 빠지니 연속 달성도 지킬 수 있다.
 * 내일 원래 있는 퀘스트면 내일 것과 합쳐진다(한 번만 하면 됨).
 */
fun AppState.postpone(id: Int): AppState {
    if (!canPostpone(id)) return this
    val tm = today + 1
    val s = copy(skipped = skipped + (today to skipped[today].orEmpty() + id))
    val already = s.questsOn(tm).any { it.id == id }
    var r = if (already) s else s.copy(moved = s.moved + (tm to s.moved[tm].orEmpty() + id))
    // 남은 오늘 퀘스트를 이미 다 깼으면 연속 달성
    val sched = r.questsOn(today)
    if (sched.isNotEmpty() && sched.all { r.doneToday.containsKey(it.id) } && r.streakDay != today) {
        val n = r.streak + 1
        val bonus = r.streakBonus(n)
        r = r.copy(streak = n, prevStreakDay = r.streakDay, streakDay = today, streakBonusToday = bonus).addSaved(bonus)
    }
    return r
}

/** 아직 실제 계좌로 옮기지 않은 저금통 금액 */
fun AppState.toSettle(): Long = goal?.let { (it.saved - it.moved).coerceAtLeast(0) } ?: 0

/** 저금통 정산: 지금까지 모은 돈을 실제 계좌로 옮겼다고 기록 */
fun AppState.settle(): AppState {
    val g = goal ?: return this
    return copy(goal = g.copy(moved = g.saved))
}

fun AppState.deleteQuest(id: Int): AppState = copy(quests = quests.filterNot { it.id == id })

fun AppState.toggleQuestActive(id: Int): AppState =
    copy(quests = quests.map { if (it.id == id) it.copy(active = !it.active) else it })

fun AppState.setWeekly(c: Cat, title: String, target: Int, split: Boolean = false, each: Map<Int, Int> = emptyMap()): AppState =
    copy(weekly = weekly + (c to WeeklyQuest(title, target.coerceIn(1, 21), split, each.mapValues { it.value.coerceIn(1, 14) })))

// ───────────────────────── 목표 ─────────────────────────

fun AppState.setGoal(name: String, price: Long, start: Long, until: Long): AppState {
    val g = goal
    val ng = if (g == null) Goal(name, price, 0, start, until) else g.copy(name = name, price = price, startDay = start, untilDay = until)
    return copy(goal = ng)
}

/**
 * 목표를 이뤘거나 새로 시작할 때: 레벨·스탯·스킬·연속 달성·잔디가 처음으로 돌아간다.
 * resetQuests 면 퀘스트·주간 퀘스트도 비운다. 가계부(결제, 계좌, 월급 나누기)는 그대로 둔다.
 */
fun AppState.startNewGoal(bought: Boolean, t: Long, resetQuests: Boolean = false): AppState {
    val g = goal
    var s = this
    var carry = g?.saved ?: 0
    if (bought && g != null && g.saved >= g.price) {
        s = s.copy(trophies = listOf(Trophy(g.name, g.price, t)) + s.trophies)
        carry = g.saved - g.price
    }
    return s.copy(
        lv = 1, xp = 0, pts = 0,
        stats = Cat.entries.associateWith { 0 },
        perks = emptyMap(), shieldWeek = null,
        quests = if (resetQuests) emptyList() else s.quests,
        weekly = if (resetQuests) defaultWeekly() else s.weekly,
        doneToday = if (resetQuests) emptyMap() else s.doneToday,
        doneLog = if (resetQuests) emptyMap() else s.doneLog,
        weeklyPaid = if (resetQuests) emptyMap() else s.weeklyPaid,
        streak = 0, streakDay = null, prevStreakDay = null, streakBonusToday = 0,
        hist = emptyMap(),
        goal = Goal("새 목표", 100_000, carry, t, t + 44),
    )
}

// ───────────────────────── 서브 퀘스트 ─────────────────────────

fun AppState.upsertSide(x: SideQuest): AppState =
    if (x.id > 0 && side.any { it.id == x.id }) copy(side = side.map { if (it.id == x.id) x else it })
    else copy(side = side + x.copy(id = nextId), nextId = nextId + 1)

fun AppState.deleteSide(id: Int): AppState = copy(side = side.filterNot { it.id == id && it.auto == null })

fun AppState.toggleSide(id: Int): AppState = copy(side = side.map { if (it.id == id) it.copy(active = !it.active) else it })

/** 직접 만든 서브퀘스트는 기간마다 한 번 스스로 체크한다 */
fun AppState.sideDoneThisPeriod(x: SideQuest, t: Long = today): Boolean {
    val d = x.lastDoneDay ?: return false
    return when (x.period) {
        Period.DAILY -> d == t
        Period.WEEKLY -> wk(d) == wk(t)
        Period.MONTHLY -> monthKey(d) == monthKey(t)
    }
}

/** 실수로 누른 서브 퀘스트 체크 되돌리기 (이번 기간에 받은 보상을 뺀다) */
fun AppState.uncheckSide(id: Int): AppState {
    val x = side.firstOrNull { it.id == id } ?: return this
    if (x.auto != null || !sideDoneThisPeriod(x)) return this
    var s = copy(side = side.map { if (it.id == id) it.copy(lastDoneDay = null) else it })
    when (x.kind) {
        SideKind.XP -> s = s.copy(xp = max(0, s.xp - x.value))
        SideKind.WON -> s = s.addSaved(-x.value.toLong())
        SideKind.PCT -> {}
    }
    return s
}

fun AppState.checkSide(id: Int): Pair<AppState, Int> {
    val x = side.firstOrNull { it.id == id } ?: return this to 0
    if (x.auto != null || sideDoneThisPeriod(x)) return this to 0
    var s = copy(side = side.map { if (it.id == id) it.copy(lastDoneDay = today, failDay = null) else it })
    var ups = 0
    when (x.kind) {
        SideKind.XP -> { val (a, u) = s.gainXp(x.value); s = a; ups = u }
        SideKind.WON -> s = s.addSaved(x.value.toLong())
        SideKind.PCT -> {}
    }
    return s to ups
}

// ───────────────────────── 가계부 ─────────────────────────

enum class PayOutcome { NEW, AUTO, DUPLICATE, CANCELLED, INCOME, TRANSFER, IGNORED_INPUT }

/** 알림 단서로 내 계좌 찾기 (계좌의 '알림 단어'가 단서에 들어 있으면) */
fun AppState.matchAccount(hint: String, source: String = ""): Account? {
    val text = "$hint $source".lowercase()
    if (text.isBlank()) return null
    return accounts
        .flatMap { a -> a.hints.filter { it.isNotBlank() }.map { h -> a to h.lowercase() } }
        .filter { (_, h) -> h.split(' ').filter { it.isNotBlank() }.all { text.contains(it) } }
        .maxByOrNull { (_, h) -> h.length }?.first
}

/** 계좌 잔액 옮기기 */
fun AppState.moveAcct(name: String?, delta: Long): AppState {
    if (name == null || delta == 0L) return this
    return copy(accounts = accounts.map { if (it.name == name) it.copy(balance = it.balance + delta) else it })
}

/** 결제 하나가 계좌 잔액에 주는 영향. sign = 1 반영, -1 되돌리기 */
fun AppState.applyPay(p: Payment, sign: Int): AppState {
    if (p.ignored) return this
    val a = p.amount * sign
    return when (p.kind) {
        PayKind.SPEND -> moveAcct(p.account, -a)
        PayKind.INCOME -> moveAcct(p.account, a)
        PayKind.TRANSFER -> moveAcct(p.account, -a).moveAcct(p.toAccount, a)
    }
}

/** 알림 속 잔액으로 계좌를 맞춘다 (나중에 토스 등 잔액 알림도 이 길로 들어온다) */
fun AppState.syncBalance(account: String?, balance: Long?, nowMillis: Long): AppState {
    if (account == null || balance == null) return this
    return copy(accounts = accounts.map { if (it.name == account) it.copy(balance = balance, syncedAt = nowMillis) else it })
}

private fun AppState.livingAccount(): String? = split.firstOrNull()?.account?.takeIf { n -> accounts.any { it.name == n } }

/**
 * 알림에서 읽은 결제·입금을 받는다.
 * 같은 금액이 2분 안에 또 오면 하나로 합치고, '취소'는 원래 결제를 찾아 지운다.
 * 어느 계좌인지 알아보면 그 계좌 잔액을 움직이고, 알림에 잔액이 있으면 그 값으로 맞춘다.
 * 내 계좌에서 빠진 돈과 다른 내 계좌로 들어온 돈이 10분 안에 같은 금액이면 이체로 합친다.
 */
fun AppState.receive(p: ParsedPay, nowMillis: Long, id: Long = nowMillis): Pair<AppState, PayOutcome> {
    if (p.amount <= 0) return this to PayOutcome.IGNORED_INPUT
    if (p.cancel) {
        val orig = pays.filter { it.amount == p.amount && it.kind == PayKind.SPEND && !it.ignored }
            .filter { p.merchant.isBlank() || it.merchant == p.merchant || it.merchant.contains(p.merchant) || p.merchant.contains(it.merchant) }
            .maxByOrNull { it.timeMillis }
            ?: return this to PayOutcome.IGNORED_INPUT
        return copy(pays = pays.filterNot { it.id == orig.id }).applyPay(orig, -1) to PayOutcome.CANCELLED
    }
    val dup = pays.any { it.amount == p.amount && it.kind == p.kind && it.acctHint == p.acct && kotlin.math.abs(it.timeMillis - nowMillis) <= 120_000 }
    if (dup) return this to PayOutcome.DUPLICATE

    var s = this
    if (s.quickDay != s.today) s = s.copy(quickDay = s.today, quickN = 0, quickOk = 0)
    val matched = s.matchAccount(p.acct, p.source)?.name

    if (p.kind == PayKind.INCOME) {
        val pay = Payment(id, p.merchant.ifBlank { "입금" }, p.amount, p.source, nowMillis, PayKind.INCOME,
            account = matched, acctHint = p.acct, balanceAfter = p.balance, acctSure = matched != null)
        s = s.copy(pays = listOf(pay) + s.pays, quickN = s.quickN + 1).applyPay(pay, 1).syncBalance(matched, p.balance, nowMillis)
        val t = s.pairTransfer(pay)
        return if (t != null) t to PayOutcome.TRANSFER else s to PayOutcome.INCOME
    }

    val known = memory[p.merchant]
    val pay = Payment(id, p.merchant.ifBlank { "알 수 없는 가게" }, p.amount, p.source, nowMillis, PayKind.SPEND,
        category = known, auto = known != null, account = matched ?: s.livingAccount(), acctHint = p.acct, balanceAfter = p.balance,
        acctSure = matched != null)
    s = s.copy(pays = listOf(pay) + s.pays, quickN = s.quickN + 1).applyPay(pay, 1).syncBalance(matched, p.balance, nowMillis)
    if (matched != null) s.pairTransfer(pay)?.let { return it to PayOutcome.TRANSFER }
    if (known != null) s = s.copy(quickOk = s.quickOk + 1)
    return s to (if (known != null) PayOutcome.AUTO else PayOutcome.NEW)
}

/** 방금 들어온 거래와 짝이 맞는 반대쪽 거래(다른 내 계좌, 같은 금액, 10분 안)가 있으면 이체 하나로 합친다 */
private fun AppState.pairTransfer(x: Payment): AppState? {
    if (x.account == null || matchAccount(x.acctHint, x.source) == null) return null
    val want = if (x.kind == PayKind.SPEND) PayKind.INCOME else PayKind.SPEND
    val y = pays.firstOrNull { o ->
        o.id != x.id && o.kind == want && !o.ignored && o.amount == x.amount && o.account != null && o.account != x.account &&
            kotlin.math.abs(o.timeMillis - x.timeMillis) <= 600_000 && matchAccount(o.acctHint, o.source) != null
    } ?: return null
    val out = if (x.kind == PayKind.SPEND) x else y
    val inn = if (x.kind == PayKind.SPEND) y else x
    val t = out.copy(kind = PayKind.TRANSFER, toAccount = inn.account, acctSure = true, merchant = "${out.account} → ${inn.account}", category = "이체", held = false, auto = true)
    // 잔액은 양쪽 거래로 이미 맞춰져 있으니 목록만 합친다
    return copy(
        pays = pays.filterNot { it.id == inn.id }.map { if (it.id == out.id) t else it },
        quickOk = min(quickN, quickOk + 1),
    ).autoSplit(t)
}

/** 월급 나눠 담기 중이면, 규칙과 같은 금액·계좌로 옮긴 이체를 '옮겼어요'로 자동 체크한다 (잔액은 이미 반영됨) */
fun AppState.autoSplit(t: Payment): AppState {
    val run = splitRun ?: return this
    val i = split.indices.firstOrNull { j -> !run.done.getOrElse(j) { true } && split[j].amount == t.amount && split[j].account == t.toAccount } ?: return this
    val (s, _) = splitMove(i, moveMoney = false)
    return s.copy(inbox = s.inbox + "${split[i].name} ${won(t.amount)} 이체를 알아보고 나눠 담기를 체크했어요")
}

/** 생활비 통장 잔액을 함께 움직인다 */
fun AppState.adjustLiving(delta: Long): AppState = moveAcct(livingAccount() ?: split.firstOrNull()?.account, delta)

/** 계좌 단서를 그 계좌의 알림 단어로 기억한다 (다른 계좌에 있던 같은 단어는 뺀다) */
private fun AppState.learnHint(account: String, hint: String): AppState {
    val h = hint.trim()
    if (h.isEmpty()) return this
    return copy(accounts = accounts.map { a ->
        when {
            a.name == account && h !in a.hints -> a.copy(hints = a.hints + h)
            a.name != account && h in a.hints -> a.copy(hints = a.hints - h)
            else -> a
        }
    })
}

/** 결제·입금의 계좌를 직접 고른다. 잔액을 옮기고, 알림 단서를 그 계좌로 기억한다 */
fun AppState.setPayAccount(payId: Long, account: String?): AppState {
    val p = pays.firstOrNull { it.id == payId } ?: return this
    val np = p.copy(account = account, acctSure = account != null)
    var s = applyPay(p, -1).copy(pays = pays.map { if (it.id == payId) np else it }).applyPay(np, 1)
    if (account != null) s = s.learnHint(account, p.acctHint.ifBlank { p.source })
    return s
}

/** 내 계좌끼리 옮긴 돈으로 바꾼다. 지출·수입 통계에서 빠진다 */
fun AppState.makeTransfer(payId: Long, from: String, to: String, fromNotice: Boolean = false): AppState {
    val p = pays.firstOrNull { it.id == payId } ?: return this
    if (from == to) return this
    val wasPending = p.category == null || p.held
    val np = p.copy(kind = PayKind.TRANSFER, account = from, toAccount = to, category = "이체", held = false, ignored = false, auto = false, acctSure = true)
    var s = applyPay(p, -1).copy(pays = pays.map { if (it.id == payId) np else it }).applyPay(np, 1)
    val mine = if (p.kind == PayKind.INCOME) to else from
    s = s.learnHint(mine, p.acctHint.ifBlank { p.source }).autoSplit(np)
    return if (wasPending && (fromNotice || p.held)) s.markQuick(true) else s
}

private fun AppState.markQuick(fromNotice: Boolean): AppState =
    if (fromNotice) copy(quickOk = min(quickN, quickOk + 1)) else this

/** 기록: 분류를 정해 남긴다. 처음 보는 분류면 만든다 */
fun AppState.classify(payId: Long, cat: String, color: Long? = null, fromNotice: Boolean): AppState {
    val p = pays.firstOrNull { it.id == payId } ?: return this
    val wasPending = p.category == null || p.held
    var s = this
    if (cats.none { it.name == cat }) s = s.copy(cats = s.cats + LedgerCat(cat, color ?: LEDGER_COLORS[s.cats.size % LEDGER_COLORS.size]))
    s = s.copy(
        pays = s.pays.map { if (it.id == payId) it.copy(category = cat, held = false, auto = false) else it },
        memory = s.memory + (p.merchant to cat),
    )
    return if (wasPending && (fromNotice || p.held)) s.markQuick(true) else s
}

fun AppState.hold(payId: Long): AppState = copy(pays = pays.map { if (it.id == payId) it.copy(held = true) else it })

/** 무시: 처리한 것으로 세고 지출에서도 뺀다 */
fun AppState.ignore(payId: Long, fromNotice: Boolean): AppState {
    val p = pays.firstOrNull { it.id == payId } ?: return this
    if (p.ignored) return this
    val s = applyPay(p, -1).copy(pays = pays.map { if (it.id == payId) it.copy(ignored = true, held = false) else it })
    return s.markQuick(fromNotice || p.held)
}

fun AppState.deletePay(payId: Long): AppState {
    val p = pays.firstOrNull { it.id == payId } ?: return this
    return applyPay(p, -1).copy(pays = pays.filterNot { it.id == payId })
}

fun AppState.addManualPay(merchant: String, amount: Long, cat: String?, nowMillis: Long, account: String? = null): AppState {
    val pay = Payment(nowMillis, merchant.ifBlank { "직접 입력" }, amount, "직접 입력", nowMillis, PayKind.SPEND, category = cat,
        account = account ?: livingAccount(), acctSure = true)
    var s = copy(pays = listOf(pay) + pays).applyPay(pay, 1)
    if (cat != null && s.cats.none { it.name == cat }) s = s.copy(cats = s.cats + LedgerCat(cat, LEDGER_COLORS[s.cats.size % LEDGER_COLORS.size]))
    return s
}

/** 계좌 목록 저장. 이름을 바꾼 계좌는 결제 기록과 월급 나누기 규칙에서도 바꾼다 */
fun AppState.saveAccounts(before: List<Account>, after: List<Account>): AppState {
    val ren = before.zip(after).filter { (a, b) -> a.name != b.name && b.name.isNotBlank() }.associate { (a, b) -> a.name to b.name.trim() }
    fun r(n: String?) = n?.let { ren[it] ?: it }
    return copy(
        accounts = after.filter { it.name.isNotBlank() }.map { it.copy(name = it.name.trim()) },
        pays = pays.map { if (it.account in ren || it.toAccount in ren) it.copy(account = r(it.account), toAccount = r(it.toAccount)) else it },
        split = split.map { it.copy(account = r(it.account)!!) },
    )
}

/**
 * 지출 ↔ 수입 바꾸기. 알림 문구만으로는 헷갈리는 경우(환불, 더치페이 받기, 출금 알림인데 사실 입금 등)를 직접 고친다.
 * 계좌 잔액을 되돌린 뒤 반대로 반영하고, 분류는 다시 고르게 비운다.
 */
fun AppState.switchKind(payId: Long): AppState {
    val p = pays.firstOrNull { it.id == payId } ?: return this
    val nk = when (p.kind) {
        PayKind.SPEND -> PayKind.INCOME
        PayKind.INCOME -> PayKind.SPEND
        PayKind.TRANSFER -> return this
    }
    val np = p.copy(kind = nk, category = null, auto = false, held = false, ignored = false, toAccount = null)
    return applyPay(p, -1).copy(pays = pays.map { if (it.id == payId) np else it }).applyPay(np, 1)
}

/** 거래 이름과 금액 고치기. 계좌 잔액도 바뀐 금액으로 다시 맞춘다 */
fun AppState.editPay(payId: Long, merchant: String, amount: Long): AppState {
    val p = pays.firstOrNull { it.id == payId } ?: return this
    if (amount <= 0) return this
    val np = p.copy(merchant = merchant.trim().ifEmpty { p.merchant }, amount = amount)
    var s = applyPay(p, -1).copy(pays = pays.map { if (it.id == payId) np else it }).applyPay(np, 1)
    // 이름을 바꾸면 분류 기억도 새 이름으로
    if (np.merchant != p.merchant && np.category != null && np.kind == PayKind.SPEND) s = s.copy(memory = s.memory + (np.merchant to np.category))
    return s
}

/** 직접 적는 수입 (현금으로 받은 돈 등) */
fun AppState.addManualIncome(from: String, amount: Long, nowMillis: Long, account: String?): AppState {
    val pay = Payment(nowMillis, from.ifBlank { "직접 입력" }, amount, "직접 입력", nowMillis, PayKind.INCOME, category = "입금",
        account = account, acctSure = true)
    return copy(pays = listOf(pay) + pays).applyPay(pay, 1)
}

// ───────────────────────── 가계부 초기화 ─────────────────────────

/** 결제·입금·이체 기록을 모두 지운다. 계좌 잔액은 기록 전으로 되돌린다 */
fun AppState.clearPays(): AppState {
    var s = this
    for (p in pays) s = s.applyPay(p, -1)
    return s.copy(pays = emptyList(), quickN = 0, quickOk = 0)
}

/** 분류와 가게 기억을 지운다 (기록의 분류는 '분류 필요'로 돌아간다) */
fun AppState.clearCats(): AppState =
    copy(cats = emptyList(), memory = emptyMap(), pays = pays.map { if (it.kind == PayKind.SPEND) it.copy(category = null, auto = false) else it })

/** 저금통 금액을 직접 고친다 (잘못 들어간 보너스 정리 등) */
fun AppState.setSaved(n: Long): AppState {
    val g = goal ?: return this
    return copy(goal = g.copy(saved = n.coerceAtLeast(0), moved = g.moved.coerceAtMost(n.coerceAtLeast(0))))
}

/** 이번 달 계좌별 들어오고 나간 돈 (이체 포함) */
data class AcctFlow(val name: String, val out: Long, val inn: Long)

fun AppState.flows(month: String): List<AcctFlow> {
    val ps = pays.filter { !it.ignored && monthKey(millisToDay(it.timeMillis)) == month }
    return accounts.map { a ->
        val out = ps.filter { (it.kind == PayKind.SPEND || it.kind == PayKind.TRANSFER) && it.account == a.name }.sumOf { it.amount }
        val inn = ps.filter { (it.kind == PayKind.INCOME && it.account == a.name) || (it.kind == PayKind.TRANSFER && it.toAccount == a.name) }.sumOf { it.amount }
        AcctFlow(a.name, out, inn)
    }
}

fun AppState.pending(): List<Payment> = pays.filter { it.kind == PayKind.SPEND && it.category == null && !it.ignored }

fun AppState.pendingIncome(): List<Payment> = pays.filter { it.kind == PayKind.INCOME && it.category == null && !it.ignored }

/** 월급으로 보이는 입금인지 (설정한 월급의 80% 이상이거나 '급여'라는 말이 있으면) */
fun AppState.looksLikeSalary(p: Payment): Boolean =
    p.kind == PayKind.INCOME && (p.amount >= income * 0.8 || p.merchant.contains("급여") || p.merchant.contains("월급"))

/** 입금 '기록': 월급이면 나눠 담기를 시작하고, 아니면 입금으로만 남긴다 */
fun AppState.recordIncome(payId: Long, fromNotice: Boolean): AppState {
    val p = pays.firstOrNull { it.id == payId } ?: return this
    var s = copy(pays = pays.map { if (it.id == payId) it.copy(category = if (looksLikeSalary(it)) "월급" else "입금", held = false) else it })
    s = s.markQuick(fromNotice || p.held)
    if (looksLikeSalary(p)) s = s.startSplit(p.amount, millisToDay(p.timeMillis), p.account)
    return s
}

fun AppState.startSplit(amount: Long, day: Long, from: String? = null): AppState =
    copy(splitRun = SplitRun(monthKey(day), amount, split.map { false }, from = from))

/** 나눠 담기에서 '옮겼어요' 하나. 다 옮기면 서브퀘스트 보상. 돌려주는 Int 는 레벨업 수(-1 이면 아직 덜 옮김) */
fun AppState.splitMove(i: Int, moveMoney: Boolean = true): Pair<AppState, Int> {
    val run = splitRun ?: return this to -1
    if (i !in run.done.indices || run.done[i]) return this to -1
    val rule = split.getOrNull(i) ?: return this to -1
    var s = copy(splitRun = run.copy(done = run.done.mapIndexed { j, b -> b || j == i }, held = false))
    if (moveMoney) {
        s = s.copy(accounts = if (s.accounts.any { it.name == rule.account })
            s.accounts.map { if (it.name == rule.account) it.copy(balance = it.balance + rule.amount) else it }
        else s.accounts + Account(rule.account, "", rule.amount))
        if (run.from != null && run.from != rule.account) s = s.moveAcct(run.from, -rule.amount)
    }
    if (i == 0) s = s.copy(budget = rule.amount)
    val finished = s.splitRun!!.done.all { it }
    if (!finished) return s to -1
    val sq = s.side.firstOrNull { it.auto == SideAuto.SPLIT && it.active } ?: return s to 0
    return when (sq.kind) {
        SideKind.XP -> s.gainXp(sq.value)
        SideKind.WON -> s.addSaved(sq.value.toLong()) to 0
        SideKind.PCT -> s to 0
    }
}

fun AppState.saveSplitRules(inc: Long, rules: List<SplitRule>): AppState {
    val oldNames = split.map { it.account }
    var accts = accounts
    rules.forEachIndexed { i, r ->
        val old = oldNames.getOrNull(i)
        accts = if (old != null && old != r.account && accts.any { it.name == old }) accts.map { if (it.name == old) it.copy(name = r.account) else it }
        else if (accts.none { it.name == r.account }) accts + Account(r.account, "", 0) else accts
    }
    return copy(income = inc, split = rules, budget = rules.firstOrNull()?.amount ?: budget, accounts = accts)
}

val LEDGER_COLORS = listOf(0xFFFFA940, 0xFF5AD8E6, 0xFFFF6F61, 0xFF6FE0BD, 0xFFB9A6FF, 0xFFFFCB5C, 0xFFC2A383, 0xFF7AA2FF)

// ───────────────────────── 알람 ─────────────────────────

fun AppState.upsertAlarm(a: Alarm): AppState {
    val list = if (a.id > 0 && alarms.any { it.id == a.id }) alarms.map { if (it.id == a.id) a else it }
    else alarms + a.copy(id = nextId)
    return copy(alarms = list.sortedBy { it.hour * 60 + it.minute }, nextId = if (a.id > 0 && alarms.any { it.id == a.id }) nextId else nextId + 1)
}

fun AppState.deleteAlarm(id: Int): AppState = copy(alarms = alarms.filterNot { it.id == id })

fun AppState.toggleAlarm(id: Int): AppState = copy(alarms = alarms.map { if (it.id == id) it.copy(enabled = !it.enabled) else it })

/** 한 번만 울리는 알람은 울리고 나면 꺼진다 */
fun AppState.alarmFired(id: Int): AppState = copy(alarms = alarms.map { if (it.id == id && it.days.isEmpty()) it.copy(enabled = false) else it })

// ───────────────────────── 처음 실행 ─────────────────────────

/** 처음 실행할 때 넣어 두는 예시. 기획서의 확정 사항(월급 140만원, 7시 기상 등)을 따른다 */
fun firstRunState(t: Long): AppState {
    val qs = listOf(
        Quest(1, "7시 기상", Cat.WIL, WEEKDAYS, 7 * 60, 0, wake = true),
        Quest(2, "방 청소", Cat.WIL, ALL_DAYS, null, 20),
        Quest(3, "영어 공부", Cat.INT, setOf(1, 3, 5), 9 * 60, 120, memo = "적어도 단어 30개까지는 하기"),
        Quest(4, "헬스", Cat.STR, setOf(1, 3, 5), 19 * 60, 60),
        Quest(5, "일기 쓰기", Cat.MND, ALL_DAYS, 23 * 60, 15),
        Quest(6, "영화 한 편", Cat.VIT, setOf(6), null, 0),
    )
    return AppState(
        nextId = 100,
        quests = qs,
        today = t,
        since = t,
        quickDay = t,
        goal = Goal("무선 이어폰", 100_000, 0, t, t + 44),
        alarms = listOf(Alarm(1, 7, 0, WEEKDAYS, "기상", wakeQuest = true, enabled = false)),
    )
}


// ───────────────────────── 실패 처리 ─────────────────────────
//
// 못 한 퀘스트를 솔직하게 '실패'로 닫는다. 벌금·경험치 감소는 없다.
// - 보상은 없고, 그날은 '다 깬 날'이 아니므로 연속 달성은 끊긴다 (보호막은 그대로 적용).
//   연속을 지키고 싶으면 '내일로 미루기'를 쓰면 된다.
// - 주간·월간 리포트에 실패 횟수로 남고, 완료율 분모에 들어간다.
// - 나중에 해냈으면 완료를 누르면 실패가 지워지고 정상 보상을 받는다.

fun AppState.isFailed(id: Int, day: Long = today): Boolean = id in failed[day].orEmpty()

fun AppState.canFail(id: Int): Boolean =
    !isDone(id) && !isFailed(id) && questsOn(today).any { it.id == id }

fun AppState.failQuest(id: Int): AppState {
    if (!canFail(id)) return this
    return copy(failed = failed + (today to failed[today].orEmpty() + id))
}

fun AppState.unfailQuest(id: Int): AppState {
    if (!isFailed(id)) return this
    val l = failed[today].orEmpty() - id
    return copy(failed = if (l.isEmpty()) failed - today else failed + (today to l))
}

fun AppState.sideFailedThisPeriod(x: SideQuest, t: Long = today): Boolean {
    val d = x.failDay ?: return false
    return when (x.period) {
        Period.DAILY -> d == t
        Period.WEEKLY -> wk(d) == wk(t)
        Period.MONTHLY -> monthKey(d) == monthKey(t)
    }
}

/** 직접 만든 서브퀘스트를 이번 기간 실패로 닫는다 (자동 판정 미션은 앱이 판정하므로 제외) */
fun AppState.failSide(id: Int): AppState {
    val x = side.firstOrNull { it.id == id } ?: return this
    if (x.auto != null || sideDoneThisPeriod(x) || sideFailedThisPeriod(x)) return this
    return copy(side = side.map { if (it.id == id) it.copy(failDay = today) else it })
}

fun AppState.unfailSide(id: Int): AppState =
    copy(side = side.map { if (it.id == id) it.copy(failDay = null) else it })


// ───────────────────────── 용돈·추가 입금 나눠 담기 ─────────────────────────

/** 체크된 칸의 돈 이동을 계좌 잔액에 반영(sign=1) 또는 되돌림(-1) */
private fun AppState.applyStashPart(st: Stash, part: StashPart, sign: Int): AppState {
    if (!part.done || part.amount == 0L) return this
    var s = moveAcct(part.account, part.amount * sign)
    if (st.from != null && st.from != part.account) s = s.moveAcct(st.from, -part.amount * sign)
    return s
}

private fun AppState.applyStash(st: Stash, sign: Int): AppState =
    st.parts.fold(this) { acc, p -> acc.applyStashPart(st, p, sign) }

/** 새로 만들거나(id=0) 고친다. 고칠 때는 예전 이동을 되돌리고 새로 반영한다 */
fun AppState.saveStash(st: Stash): AppState {
    val parts = st.parts.filter { it.account.isNotBlank() }
    val old = stashes.firstOrNull { it.id == st.id && st.id != 0L }
    var s = if (old != null) applyStash(old, -1) else this
    val n = st.copy(id = old?.id ?: (System.currentTimeMillis().coerceAtLeast((stashes.maxOfOrNull { it.id } ?: 0L) + 1)), parts = parts)
    s = s.applyStash(n, 1)
    val list = if (old != null) s.stashes.map { if (it.id == n.id) n else it } else s.stashes + n
    return s.copy(stashes = list.sortedByDescending { it.day }.take(200))
}

/** 한 칸 체크/해제: 체크하면 그 계좌로 옮긴 것으로 본다 */
fun AppState.toggleStashPart(id: Long, i: Int): AppState {
    val st = stashes.firstOrNull { it.id == id } ?: return this
    val part = st.parts.getOrNull(i) ?: return this
    val np = part.copy(done = !part.done)
    val s = if (part.done) applyStashPart(st, part, -1) else applyStashPart(st, np, 1)
    val ns = st.copy(parts = st.parts.mapIndexed { j, p -> if (j == i) np else p })
    return s.copy(stashes = s.stashes.map { if (it.id == id) ns else it })
}

fun AppState.deleteStash(id: Long): AppState {
    val st = stashes.firstOrNull { it.id == id } ?: return this
    return applyStash(st, -1).let { it.copy(stashes = it.stashes.filterNot { x -> x.id == id }) }
}
