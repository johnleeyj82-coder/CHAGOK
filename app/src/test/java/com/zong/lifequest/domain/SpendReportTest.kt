package com.zong.lifequest.domain

import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpendReportTest {
    // 2026-12-10 (목)
    private val t = LocalDate.of(2026, 12, 10).toEpochDay()
    private fun at(day: Long, h: Int) = LocalDate.ofEpochDay(day).atTime(h, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private var n = 1L
    private fun pay(day: Long, h: Int, amt: Long, m: String, c: String) =
        Payment(n++, m, amt, "카드", at(day, h), PayKind.SPEND, category = c)

    private fun st(): AppState {
        val ws = weekStart(t) // 12/7 월
        val list = listOf(
            pay(ws, 12, 8_000, "김밥집", "식비"),
            pay(ws + 1, 9, 4_500, "스타벅스", "카페"),
            pay(ws + 2, 9, 4_500, "스타벅스", "카페"),
            pay(ws + 3, 22, 30_000, "배달앱", "배달"),
            pay(ws + 3, 9, 4_500, "스타벅스", "카페"),
            // 지난주 같은 요일까지(월~목)
            pay(ws - 7, 12, 50_000, "마트", "식비"),
            pay(ws - 5, 12, 20_000, "배달앱", "배달"),
        )
        // 주는 목표 시작일 기준. 여기서는 월요일(12/7)에 시작한 것으로 둔다
        return firstRunState(t).rollover(t).let { it.copy(pays = list, goal = it.goal!!.copy(startDay = ws)) }
    }

    @Test fun weekly() {
        val r = st().spendReport(month = false)
        assertEquals(51_500, r.total)
        assertEquals(70_000, r.prevTotal)
        assertEquals(4, r.days)
        assertEquals(7, r.daily.size)
        assertEquals("배달", r.cats.first().name)
        assertEquals("스타벅스", r.merchants.first().name)
        assertEquals(3, r.merchants.first().count)
        assertTrue(r.insights.isNotEmpty() && r.insights.size <= 3)
        assertTrue(r.insights.any { it.contains("덜") }, r.insights.toString())
    }

    @Test fun monthlyProjection() {
        val r = st().spendReport(month = true)
        assertEquals(31, r.daily.size)
        assertTrue(r.projectedLeft != null)
        assertTrue(r.insights.any { it.contains("월말") }, r.insights.toString())
    }

    @Test fun emptyPeriod() {
        val r = st().spendReport(month = false, offset = -3)
        assertEquals(0, r.total)
        assertEquals(listOf("이 기간에는 결제가 없어요"), r.insights)
    }
}
