package com.zong.lifequest.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 소비 분석 (주간·월간). 가계 상담에서 먼저 보는 것만 골라 짧게 보여 준다:
 * 지난 기간 대비 총액, 어디에 가장 많이 썼나, 무엇이 늘었나, 주말·시간대 습관, 자주 가는 곳, 소소한 결제의 합, 무지출 날, 이 속도면 월말에 어떻게 되나.
 */
data class CatSpend(val name: String, val amount: Long, val share: Double, val prev: Long)

data class MerchantSpend(val name: String, val count: Int, val amount: Long)

data class SpendReport(
    val month: Boolean,
    val start: Long,
    val end: Long,
    val total: Long,
    val prevTotal: Long,
    val count: Int,
    val days: Int,
    /** 주간: 시작일 기준 7칸, 월간: 1일부터 말일까지 날짜별 */
    val daily: List<Long>,
    val cats: List<CatSpend>,
    val merchants: List<MerchantSpend>,
    val biggest: Payment?,
    val noSpendDays: Int,
    val weekendRatio: Double?,
    val nightShare: Double,
    val smallCount: Int,
    val smallSum: Long,
    /** 월간·이번 달만: 이 속도로 쓰면 월말 남는(+)·넘치는(-) 생활비 */
    val projectedLeft: Long?,
    val insights: List<String>,
)

private fun dayOfMillis(ms: Long): Long = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
private fun hourOf(ms: Long): Int = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).hour

/** 기간 계산: 주간은 시작일 기준 7일(기준 없으면 월~일), 월간은 그 달 1일~말일. offset 0 = 이번, -1 = 지난 */
fun periodRange(month: Boolean, today: Long, offset: Int, anchor: Long = 0): Pair<Long, Long> {
    return if (month) {
        val d = LocalDate.ofEpochDay(today).withDayOfMonth(1).plusMonths(offset.toLong())
        d.toEpochDay() to d.plusMonths(1).minusDays(1).toEpochDay()
    } else {
        val ws = weekStart(today, anchor) + 7L * offset
        ws to ws + 6
    }
}

private fun manwon(n: Long): String = when {
    abs(n) >= 10_000 -> {
        val m = abs(n) / 10_000.0
        (if (m >= 10) "${m.roundToInt()}만원" else "${"%.1f".format(m).removeSuffix(".0")}만원")
    }
    else -> won(abs(n))
}

fun AppState.spendReport(month: Boolean, offset: Int = 0): SpendReport {
    val (st, en) = periodRange(month, today, offset, weekAnchor)
    val (pst, pen) = periodRange(month, today, offset - 1, weekAnchor)
    val spends = pays.filter { it.kind == PayKind.SPEND && !it.ignored }
    val cur = spends.filter { dayOfMillis(it.timeMillis) in st..en }
    val prev = spends.filter { dayOfMillis(it.timeMillis) in pst..pen }
    val isNow = today in st..en
    // 이번 기간이면 오늘까지만 센다
    val lastDay = if (isNow) today else en
    val days = (lastDay - st + 1).toInt().coerceAtLeast(1)
    // 지난 기간도 같은 날수까지만 비교 (이번 달 10일까지 vs 지난달 10일까지)
    val prevCmp = if (isNow) prev.filter { dayOfMillis(it.timeMillis) - pst < days } else prev
    val total = cur.sumOf { it.amount }
    val prevTotal = prevCmp.sumOf { it.amount }

    val daily = (0..(en - st).toInt()).map { i -> cur.filter { dayOfMillis(it.timeMillis) == st + i }.sumOf { it.amount } }
    val prevBy = prevCmp.groupBy { it.category ?: "미분류" }.mapValues { (_, v) -> v.sumOf { it.amount } }
    val cats = cur.groupBy { it.category ?: "미분류" }.map { (k, v) ->
        val a = v.sumOf { it.amount }
        CatSpend(k, a, if (total > 0) a.toDouble() / total else 0.0, prevBy[k] ?: 0)
    }.sortedByDescending { it.amount }
    val merchants = cur.groupBy { it.merchant }.map { (k, v) -> MerchantSpend(k, v.size, v.sumOf { it.amount }) }
        .sortedWith(compareByDescending<MerchantSpend> { it.count }.thenByDescending { it.amount })
    val biggest = cur.maxByOrNull { it.amount }
    val noSpend = daily.take(days).count { it == 0L }

    // 주말 대 평일 하루 평균
    var wkd = 0L; var wkdN = 0; var wke = 0L; var wkeN = 0
    for (i in 0 until days) {
        val dow = dayOf(st + i)
        if (dow >= 6) { wke += daily[i]; wkeN++ } else { wkd += daily[i]; wkdN++ }
    }
    val weekendRatio = if (wkeN > 0 && wkdN > 0 && wkd > 0) (wke.toDouble() / wkeN) / (wkd.toDouble() / wkdN) else null
    val night = cur.filter { hourOf(it.timeMillis) >= 21 || hourOf(it.timeMillis) < 4 }.sumOf { it.amount }
    val nightShare = if (total > 0) night.toDouble() / total else 0.0
    val small = cur.filter { it.amount < 10_000 }

    val projected = if (month && isNow) {
        val len = (en - st + 1).toInt()
        val pace = total.toDouble() / days * len
        budget - pace.toLong()
    } else null

    // 눈에 띄는 것부터 최대 3개
    val ins = ArrayList<Pair<Int, String>>()
    val unit = if (month) "지난달" else "지난주"
    if (total == 0L) {
        ins += 100 to "이 기간에는 결제가 없어요"
    } else {
        if (prevTotal > 0) {
            val ch = (total - prevTotal).toDouble() / prevTotal
            val pct = (abs(ch) * 100).roundToInt()
            if (pct >= 5) ins += (50 + pct.coerceAtMost(50)) to "$unit 같은 기간보다 ${manwon(total - prevTotal)} ${if (ch > 0) "더" else "덜"} 썼어요 (${if (ch > 0) "+" else "-"}$pct%)"
            else ins += 40 to "${unit} 같은 기간과 비슷하게 썼어요"
        }
        cats.firstOrNull()?.let { c -> ins += (40 + (c.share * 40).roundToInt()) to "${c.name}에 가장 많이 썼어요 · ${(c.share * 100).roundToInt()}%" }
        cats.filter { it.prev > 0 || it.amount >= 20_000 }.maxByOrNull { it.amount - it.prev }?.let { c ->
            val up = c.amount - c.prev
            if (up >= 10_000 && c.prev > 0) ins += (45 + (up / 5_000).toInt().coerceAtMost(40)) to "${c.name}이(가) ${unit}보다 ${manwon(up)} 늘었어요"
        }
        weekendRatio?.let { r -> if (r >= 1.5) ins += (45 + ((r - 1.5) * 20).roundToInt().coerceAtMost(30)) to "주말에는 평일보다 하루 ${"%.1f".format(r)}배 써요" }
        if (nightShare >= 0.3) ins += (45 + (nightShare * 40).roundToInt()) to "밤 9시 이후 결제가 ${(nightShare * 100).roundToInt()}%예요"
        merchants.firstOrNull { it.count >= 3 }?.let { m -> ins += (40 + m.count * 3) to "${m.name} ${m.count}번 · ${manwon(m.amount)}" }
        if (small.size >= 5) ins += (42 + small.size) to "1만원 안 되는 결제 ${small.size}번이 모여 ${manwon(small.sumOf { it.amount })}"
        if (noSpend >= 2) ins += (35 + noSpend * 3) to "무지출 데이 ${noSpend}일"
        projected?.let { p -> ins += 90 to (if (p >= 0) "이 속도면 월말에 생활비 ${manwon(p)} 남아요" else "이 속도면 월말에 생활비가 ${manwon(p)} 넘쳐요") }
    }
    val insights = ins.sortedByDescending { it.first }.map { it.second }.distinct().take(3)

    return SpendReport(month, st, en, total, prevTotal, cur.size, days, daily, cats, merchants, biggest, noSpend,
        weekendRatio, nightShare, small.size, small.sumOf { it.amount }, projected, insights)
}
