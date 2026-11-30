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
            else if (d < today) miss[q.id] = (miss[q.id] ?: 0) + 1
        }
        d++
    }
    val earned = (weekStartDay..end).sumOf { dayEarn[it] ?: 0L }
    val missed = miss.entries.sortedByDescending { it.value }.mapNotNull { (id, n) -> quests.firstOrNull { it.id == id }?.let { it to n } }.take(3)
    return WeekReport(weekStartDay, end, sched, done, earned, byCat, missed, weeklyPaid[weekStartDay]?.keys ?: emptySet(), perfect)
}
