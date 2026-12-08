package com.zong.lifequest.domain

/** 주간 리포트: 완료율, 모은 돈, 분류별 횟수, 가장 자주 놓친 퀘스트 */
data class WeekReport(
    val start: Long,
    val end: Long,
    val scheduled: Int,
    val done: Int,
    val earned: Long,
    val byCat: Map<Cat, Int>,
    val missed: List<Pair<Quest, Int>>,
    val weeklyCleared: Set<Cat>,
    val perfectDays: Int,
    /** 직접 '실패'로 처리한 횟수 */
    val failed: Int = 0,
) {
    val rate: Double get() = if (scheduled == 0) 0.0 else done.toDouble() / scheduled
}

/**
 * weekStartDay 부터 7일(오늘까지만)을 정리한다.
 * 완료 기록은 최근 14일만 남기므로 이번 주와 지난주를 볼 수 있다.
 */
fun AppState.weekReport(weekStartDay: Long): WeekReport {
    val end = minOf(weekStartDay + 6, today)
    var sched = 0
    var done = 0
    var perfect = 0
    val byCat = HashMap<Cat, Int>()
    val miss = HashMap<Int, Int>()
    var d = weekStartDay
    while (d <= end) {
        val qs = questsOn(d)
        val ids = (doneLog[d] ?: emptyList()).toSet()
        val dn = qs.count { it.id in ids }
        sched += qs.size
        done += dn
        if (qs.isNotEmpty() && dn == qs.size) perfect++
        for (q in qs) {
            if (q.id in ids) byCat[q.cat] = (byCat[q.cat] ?: 0) + 1
            else if (d < today || isFailed(q.id, d)) miss[q.id] = (miss[q.id] ?: 0) + 1
        }
        d++
    }
    val earned = (weekStartDay..end).sumOf { dayEarn[it] ?: 0L }
    val missed = miss.entries.sortedByDescending { it.value }.mapNotNull { (id, n) -> quests.firstOrNull { it.id == id }?.let { it to n } }.take(3)
    return WeekReport(weekStartDay, end, sched, done, earned, byCat, missed, weeklyPaid[weekStartDay]?.keys.orEmpty().mapNotNull { k ->
        Cat.entries.firstOrNull { it.name == k } ?: k.removePrefix("q").toIntOrNull()?.let { id -> quests.firstOrNull { it.id == id }?.cat }
    }.toSet(), perfect, failCount(weekStartDay, end))
}

/** 기간 안에 '실패'로 처리한 횟수 (그날 일정에 있던 것만) */
fun AppState.failCount(from: Long, to: Long): Int =
    failed.filterKeys { it in from..to }.entries.sumOf { (d, l) -> l.count { id -> questsOn(d).any { it.id == id } } }

/** 월간 리포트: 퀘스트 완료율, 모은 돈, 분류별 완료율, 놓친 퀘스트, 쓴 돈, 난이도 제안 */
data class MonthReport(
    val start: Long,
    val end: Long,
    val scheduled: Int,
    val done: Int,
    val earned: Long,
    val perfectDays: Int,
    val catRate: Map<Cat, Pair<Int, Int>>,
    val missed: List<Pair<Quest, Int>>,
    val spent: Long,
    val tips: List<String>,
    /** 직접 '실패'로 처리한 횟수 */
    val failed: Int = 0,
) {
    val rate: Double get() = if (scheduled == 0) 0.0 else done.toDouble() / scheduled
}

fun AppState.monthReport(monthStartDay: Long): MonthReport {
    val ms = java.time.LocalDate.ofEpochDay(monthStartDay).withDayOfMonth(1)
    val start = ms.toEpochDay()
    val end = minOf(ms.plusMonths(1).minusDays(1).toEpochDay(), today)
    var sched = 0; var done = 0; var perfect = 0
    val cat = HashMap<Cat, Pair<Int, Int>>()
    val miss = HashMap<Int, Int>()
    var d = start
    while (d <= end) {
        val qs = questsOn(d)
        val ids = (doneLog[d] ?: emptyList()).toSet()
        val dn = qs.count { it.id in ids }
        // 오늘은 아직 끝나지 않았으니 깬 것과 실패로 닫은 것만 센다
        sched += if (d == today) dn + qs.count { !it.id.let(ids::contains) && isFailed(it.id, d) } else qs.size
        done += dn
        if (qs.isNotEmpty() && dn == qs.size) perfect++
        for (q in qs) {
            val (a, b) = cat[q.cat] ?: (0 to 0)
            if (q.id in ids) cat[q.cat] = (a + 1) to (b + 1)
            else if (d < today || isFailed(q.id, d)) { cat[q.cat] = a to (b + 1); miss[q.id] = (miss[q.id] ?: 0) + 1 }
        }
        d++
    }
    val earned = (start..end).sumOf { dayEarn[it] ?: 0L }
    val missed = miss.entries.sortedByDescending { it.value }.mapNotNull { (id, n) -> quests.firstOrNull { it.id == id }?.let { it to n } }.take(3)
    val spent = spendReport(true, monthOffset(start)).total
    return MonthReport(start, end, sched, done, earned, perfect, cat, missed, spent, difficultyTips(), failCount(start, end))
}

/** 이번 달 기준으로 몇 달 전인지 (spendReport 용) */
private fun AppState.monthOffset(day: Long): Int {
    val a = java.time.LocalDate.ofEpochDay(today).withDayOfMonth(1)
    val b = java.time.LocalDate.ofEpochDay(day).withDayOfMonth(1)
    return ((b.year - a.year) * 12 + (b.monthValue - a.monthValue))
}

/**
 * 자동 난이도 제안 (기획서 4장): 최근 2주 동안 90% 이상 깬 퀘스트는 "한 단계 올려볼까요?",
 * 50% 밑이면 "줄여볼까요?". 벌금 대신 난이도로 맞춘다.
 */
fun AppState.difficultyTips(): List<String> {
    val tips = ArrayList<Pair<Double, String>>()
    for (q in quests.filter { it.active && !it.wake }) {
        var n = 0; var k = 0
        for (d in (today - 14) until today) {
            if (questsOn(d).any { it.id == q.id }) { n++; if (doneLog[d].orEmpty().contains(q.id)) k++ }
        }
        if (n < 4) continue
        val r = k.toDouble() / n
        if (r >= 0.9) tips += r to "'${q.title}' 2주 동안 ${(r * 100).toInt()}% 깼어요. 시간을 늘리거나 요일을 더해 볼까요?"
        else if (r < 0.5) tips += (1 - r) to "'${q.title}'은(는) 2주 동안 ${(r * 100).toInt()}%였어요. 시간을 줄이거나 요일을 줄여 볼까요?"
    }
    return tips.sortedByDescending { it.first }.map { it.second }.take(3)
}

// ───────────────────────── 하루 기록 (잔디 칸 누르기) ─────────────────────────

enum class DayMark { DONE, FAILED, MOVED, MISSED, OPEN }

/** id: 고칠 수 있는 퀘스트면 그 id (지운 퀘스트·미룬 퀘스트는 null) */
data class DayItem(val title: String, val cat: Cat?, val mark: DayMark, val id: Int? = null)

data class DayLog(val day: Long, val items: List<DayItem>, val earned: Long, val known: Boolean) {
    val done: Int get() = items.count { it.mark == DayMark.DONE }
    val total: Int get() = items.count { it.mark != DayMark.MOVED }
}

/**
 * 그날 깬 것, 실패한 것, 미룬 것, 못 한 것. 일정은 지금의 퀘스트 설정으로 계산하므로
 * 나중에 요일을 바꾼 퀘스트는 예전 날짜에 다르게 보일 수 있다. 깬·실패·미룬 기록은 그날 그대로다.
 */
fun AppState.dayLog(d: Long): DayLog {
    if (since > 0 && d < since || d > today) return DayLog(d, emptyList(), 0, false)
    val done = doneLog[d].orEmpty()
    val fail = failed[d].orEmpty()
    val skip = skipped[d].orEmpty()
    val items = ArrayList<DayItem>()
    val seen = HashSet<Int>()
    fun title(id: Int) = quests.firstOrNull { it.id == id }
    for (q in questsOn(d)) {
        seen += q.id
        val m = when {
            q.id in done -> DayMark.DONE
            q.id in fail -> DayMark.FAILED
            d == today -> DayMark.OPEN
            else -> DayMark.MISSED
        }
        items += DayItem(q.title, q.cat, m, q.id)
    }
    for (id in done) if (seen.add(id)) items += DayItem(title(id)?.title ?: "지운 퀘스트", title(id)?.cat, DayMark.DONE, title(id)?.id)
    for (id in skip) if (seen.add(id)) items += DayItem(title(id)?.title ?: "지운 퀘스트", title(id)?.cat, DayMark.MOVED)
    val order = listOf(DayMark.DONE, DayMark.OPEN, DayMark.FAILED, DayMark.MOVED, DayMark.MISSED)
    return DayLog(d, items.sortedBy { order.indexOf(it.mark) }, dayEarn[d] ?: 0L, true)
}
