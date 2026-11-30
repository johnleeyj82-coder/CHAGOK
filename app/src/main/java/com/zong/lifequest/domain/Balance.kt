package com.zong.lifequest.domain

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * 보상 밸런스 (기획서 2.5, 12/1 확정안).
 * 모든 돈은 '하루 보상'이라는 하나의 풀에서 나오고, 분류끼리 몫으로 나눈다.
 */
object Bal {
    const val K = 0.791
    const val PTS_MAX = 20
    const val FR_MAIN = 0.70
    const val FR_WEEK = 0.15
    const val FR_STREAK = 0.10
    const val FR_SIDE = 0.05
    const val XP_TARGET = 0.92
    const val XP_PER_LEVEL = 100
    /** 생활비 절약 보너스: 남긴 돈의 20%에서 시작해 절약 목표를 채우면 50%까지 */
    const val SAVE_BASE = 0.20
    const val SAVE_FULL = 0.50
    /** 절약 목표를 넘겨 남긴 돈은 60%까지 */
    const val SAVE_OVER = 0.60
    /** 절약 보너스 상한: 목표 금액의 20% */
    const val BUDGET_CAP = 0.20
}

fun r10(x: Double): Long = (x / 10.0).roundToLong() * 10

fun dayOf(epochDay: Long): Int = LocalDate.ofEpochDay(epochDay).dayOfWeek.value

fun weekStart(epochDay: Long): Long = LocalDate.ofEpochDay(epochDay).with(DayOfWeek.MONDAY).toEpochDay()

/** 시작일을 기준으로 7일씩 끊은 주의 첫날. 12/1(화)에 시작하면 매주 화~월. anchor 가 0이면 월~일. */
fun weekStart(epochDay: Long, anchor: Long): Long =
    if (anchor <= 0) weekStart(epochDay) else anchor + Math.floorDiv(epochDay - anchor, 7L) * 7L

/** 주 기준일: 목표 시작일, 없으면 기록 시작일 */
val AppState.weekAnchor: Long get() = goal?.startDay ?: since

/** 이 앱의 '한 주' 첫날 (시작일 기준) */
fun AppState.wk(epochDay: Long = today): Long = weekStart(epochDay, weekAnchor)

fun monthKey(epochDay: Long): String {
    val d = LocalDate.ofEpochDay(epochDay)
    return "%04d-%02d".format(d.year, d.monthValue)
}

/** 기간(일). 최소 7일. 목표가 없으면 30일로 친다. */
fun AppState.periodDays(): Int {
    val g = goal ?: return 30
    return max(7, (g.untilDay - g.startDay + 1).toInt())
}

fun AppState.earnedPts(): Int = stats.values.sum() + pts

fun AppState.pool(): Double {
    val price = goal?.price ?: 100_000L
    return Bal.K * price / periodDays() * (1 + min(earnedPts(), Bal.PTS_MAX).toDouble() / Bal.PTS_MAX)
}

fun AppState.statOf(c: Cat): Int = stats[c] ?: 0

fun AppState.weightOf(c: Cat, st: Map<Cat, Int> = stats): Double {
    val s = st[c] ?: 0
    return c.base * (1 + c.per * s) * (1 + effSum(Eff.CAT_BOOST, c))
}

fun AppState.activeQuests(): List<Quest> = quests.filter { it.active }

fun AppState.activeCats(): List<Cat> = Cat.entries.filter { c -> quests.any { it.active && it.cat == c } }

/** 그 분류의 한 주 횟수 */
fun AppState.catCount(c: Cat): Int = quests.filter { it.active && it.cat == c }.sumOf { it.days.size }

/** 그 분류의 한 주 총 시간(분), 시간이 없으면 30분으로 친다 */
fun AppState.catLoad(c: Cat): Int = quests.filter { it.active && it.cat == c }.sumOf { (it.durationMin.takeIf { m -> m > 0 } ?: 30) * it.days.size }

fun AppState.shares(st: Map<Cat, Int> = stats): Map<Cat, Double> {
    val ks = activeCats()
    val w = HashMap<Cat, Double>()
    var t = 0.0
    for (k in ks) {
        val v = weightOf(k, st) * min(1.0, catCount(k) / 3.0)
        w[k] = v
        t += v
    }
    return Cat.entries.associateWith { k -> if (t > 0) (w[k] ?: 0.0) / t else 0.0 }
}

fun AppState.xpPerDay(): Double = Bal.PTS_MAX * Bal.XP_PER_LEVEL / (Bal.XP_TARGET * periodDays())

data class Reward(val won: Long, val won0: Long, val xp: Int, val boost: Boolean, val share: Double)

/** 퀘스트 한 번의 보상. 아직 저장 안 된(편집 중인) 퀘스트도 계산할 수 있게 q 를 따로 받는다. */
fun AppState.reward(q: Quest): Reward {
    // 편집 중인 퀘스트는 목록에 반영한 상태로 계산
    val s = if (quests.any { it.id == q.id }) this else copy(quests = quests + q.copy(id = -1))
    val mins = q.durationMin.takeIf { it > 0 } ?: 30
    val load = s.catLoad(q.cat).takeIf { it > 0 } ?: (mins * max(1, q.days.size))
    val cnt = s.catCount(q.cat).takeIf { it > 0 } ?: max(1, q.days.size)
    val sh = s.shares()[q.cat] ?: 0.0
    val all = 1 + effSum(Eff.ALL_BOOST)
    val won = r10(7 * s.pool() * Bal.FR_MAIN * sh * mins / load * all)
    val zero = Cat.entries.associateWith { 0 }
    val sh0 = s.shares(zero)[q.cat] ?: 0.0
    val won0 = r10(7 * s.pool() * Bal.FR_MAIN * sh0 * mins / load)
    val bw = Cat.entries.sumOf { it.base }
    val xp = max(3, (7 * s.xpPerDay() * (q.cat.base / bw) / cnt * (1 + effSum(Eff.XP_BOOST))).roundToInt())
    return Reward(won, won0, xp, (stats[q.cat] ?: 0) > 0 && won > won0, sh)
}

fun AppState.weekReward(c: Cat): Long =
    r10(7 * pool() * Bal.FR_WEEK * (shares()[c] ?: 0.0) * (1 + effSum(Eff.WEEK_BOOST, c)))

fun streakTier(n: Int, fast: Boolean = false): Double = when {
    n >= (if (fast) 10 else 14) -> 2.0
    n >= (if (fast) 5 else 7) -> 1.5
    else -> 1.0
}

/** 다 깬 날 받는 연속 달성 보너스. n 은 오늘을 포함한 연속 일수 */
fun AppState.streakBonus(n: Int): Long = r10(pool() * Bal.FR_STREAK * streakTier(n, has(Eff.STREAK_FAST)))

fun AppState.sideWon(x: SideQuest): Long {
    val n = max(1, side.count { it.active })
    val occ = when (x.period) {
        Period.DAILY -> 7.0
        Period.WEEKLY -> 1.0
        Period.MONTHLY -> 0.25
    }
    return r10(7 * pool() * Bal.FR_SIDE / n / occ)
}

/** 오늘 해야 하는 퀘스트 (시간 순, 시간 없는 건 맨 아래) */
fun AppState.questsOn(epochDay: Long): List<Quest> {
    val dow = dayOf(epochDay)
    val skip = skipped[epochDay].orEmpty()
    val add = moved[epochDay].orEmpty()
    return quests.filter { it.active && ((dow in it.days && it.id !in skip) || it.id in add) }
        .sortedWith(compareBy({ it.startMin ?: Int.MAX_VALUE }, { it.id }))
}

fun AppState.isDone(id: Int): Boolean = doneToday.containsKey(id)

/** 이번 주(시작일 기준 7일) 그 분류 완료 횟수 */
fun AppState.weekDone(c: Cat, todayDay: Long = today): Int {
    val ws = wk(todayDay)
    val ids = quests.filter { it.cat == c }.map { it.id }.toSet()
    return doneLog.filterKeys { it in ws..todayDay }.values.sumOf { l -> l.count { it in ids } }
}

/** 연속 달성 불꽃: 목표 기간 대비 연속 일수 비율로 색이 바뀐다. (안쪽색, 바깥색, 이름) */
data class Flame(val inner: Long, val outer: Long, val name: String)

fun AppState.flame(): Flame {
    val r = streak.toDouble() / periodDays()
    return when {
        r >= 0.75 -> Flame(0xFFE8F6FF, 0xFF7CC8FF, "푸른 불꽃")
        r >= 0.5 -> Flame(0xFFFFD28A, 0xFFFF4E2E, "활활")
        r >= 0.3 -> Flame(0xFFFFCB5C, 0xFFFF7A1A, "불붙음")
        r >= 0.15 -> Flame(0xFFFFE0A3, 0xFFFFA940, "따뜻함")
        else -> Flame(0xFFC9B79C, 0xFF8A6A44, "불씨")
    }
}

/** 계획 곡선: 처음엔 작게, 레벨이 오를수록 커지는 보상을 반영 */
fun AppState.planSaved(todayDay: Long = today): Long {
    val g = goal ?: return 0
    val el = (todayDay - g.startDay).toDouble().coerceAtLeast(0.0)
    val x = (el / periodDays()).coerceAtMost(1.0)
    return r10(g.price * (x + 0.5 * x * x) / 1.5)
}

/** 완료율별 예상 달성 일수 (목표 설정 화면 미리보기). 시뮬레이션 결과(2.5 ⑥)를 근사 */
fun estimateDays(period: Int, rate: Double): Int {
    // 92% → 기간, 100% → 0.89배, 80% → 1.2배, 65% → 1.53배, 50% → 2.07배
    val pts = listOf(1.0 to 0.89, 0.92 to 1.0, 0.8 to 1.2, 0.65 to 1.53, 0.5 to 2.07, 0.3 to 3.4)
    for (i in 0 until pts.size - 1) {
        val (r1, f1) = pts[i]
        val (r2, f2) = pts[i + 1]
        if (rate <= r1 && rate >= r2) {
            val t = (r1 - rate) / (r1 - r2)
            return (period * (f1 + (f2 - f1) * t)).roundToInt()
        }
    }
    return if (rate > 1.0) (period * 0.89).roundToInt() else (period * 3.4).roundToInt()
}

fun AppState.xpNeed(): Int = Bal.XP_PER_LEVEL

fun won(n: Long): String = "%,d원".format(n)

fun fmtMin(m: Int): String = if (m >= 60) "${m / 60}시간" + (if (m % 60 > 0) " ${m % 60}분" else "") else "${m}분"

fun fmtTime(min: Int): String = "%02d:%02d".format(min / 60, min % 60)

private val DN = listOf("", "월", "화", "수", "목", "금", "토", "일")

fun dayName(d: Int): String = DN[d]

fun dayLabel(days: Set<Int>): String = when {
    days.size == 7 -> "매일"
    days == WEEKDAYS -> "평일"
    days == WEEKEND -> "주말"
    days.isEmpty() -> "한 번"
    else -> days.sorted().joinToString("·") { DN[it] }
}

fun questMeta(q: Quest): String = listOfNotNull(
    dayLabel(q.days),
    q.startMin?.let { fmtTime(it) } ?: "시간 자유",
    q.durationMin.takeIf { it > 0 }?.let { fmtMin(it) },
).joinToString(" · ")

/** 스탯 5점 단계 수 (0~4) */
fun tierCount(s: Int): Int = floor(s / 5.0).toInt().coerceIn(0, 4)

/** "12/1(화) 시작 · 매주 화~월" */
fun AppState.weekRule(): String {
    val a = weekAnchor
    if (a <= 0) return "매주 월~일"
    val d = LocalDate.ofEpochDay(a)
    val first = dayName(dayOf(a))
    val last = dayName(dayOf(a + 6))
    return "${d.monthValue}/${d.dayOfMonth}($first) 시작 · 매주 $first~$last"
}

/** "이번 주 12/1~12/7" */
fun AppState.weekRangeText(): String {
    val ws = wk()
    val a = LocalDate.ofEpochDay(ws); val b = LocalDate.ofEpochDay(ws + 6)
    return "이번 주 ${a.monthValue}/${a.dayOfMonth}~${b.monthValue}/${b.dayOfMonth}"
}
