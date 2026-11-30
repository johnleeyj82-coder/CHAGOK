package com.zong.lifequest.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class MoreParserTest {
    private fun p(t: String?, x: String?, app: String = "") = assertNotNull(PayParser.parse(t, x, app), "$t / $x")

    @Test fun samsung() {
        val r = p("삼성카드", "삼성카드 승인 홍*동 25,000원 일시불 12/03 12:31 (주)우아한형제들 누적 1,234,567원")
        assertEquals(25000, r.amount); assertEquals("우아한형제들", r.merchant)
    }
    @Test fun lotteSms() {
        val r = p("1588-8100", "[Web발신]\n롯데카드(1*2*)승인\n홍*동\n15,800원 일시불\n12/03 13:05\nCU 역삼점")
        assertEquals(15800, r.amount); assertEquals("CU 역삼점", r.merchant)
    }
    @Test fun nh() {
        val r = p("NH농협카드", "NH카드1*2*승인\n홍*동\n7,000원 체크\n12/03 18:40\n김밥천국역삼\n총누적 123,000원")
        assertEquals(7000, r.amount); assertEquals("김밥천국역삼", r.merchant)
    }
    @Test fun hana() {
        val r = p(null, "하나카드 승인 홍*동 41,900원 일시불 12/03 20:15 쿠팡")
        assertEquals(41900, r.amount); assertEquals("쿠팡", r.merchant)
    }
    @Test fun kakaoPay() {
        val r = p("카카오페이", "결제 완료 · 스타벅스 5,900원")
        assertEquals(5900, r.amount); assertEquals("스타벅스", r.merchant)
    }
    @Test fun woori() {
        val r = p(null, "우리(1234)승인 홍*동님 9,900원 일시불 12/03 21:00 넷플릭스")
        assertEquals(9900, r.amount); assertEquals("넷플릭스", r.merchant)
    }
    @Test fun tossBankIncome() {
        val r = p("입금 50,000원", "홍길동 → 토스뱅크 통장", "토스")
        assertEquals(PayKind.INCOME, r.kind); assertEquals("홍길동", r.merchant)
    }
}

class ReportTest {
    @Test fun weekReportCounts() {
        val t0 = java.time.LocalDate.of(2026, 11, 30).toEpochDay() // 월요일
        var s = firstRunState(t0)
        s.questsOn(t0).forEach { s = s.complete(it.id).first }
        s = s.rollover(t0 + 1)
        val q = s.questsOn(t0 + 1).first()
        s = s.complete(q.id).first
        s = s.rollover(t0 + 2)
        val r = s.weekReport(t0)
        assertEquals(s.questsOn(t0).size + 1, r.done)
        assertEquals(1, r.perfectDays)
        kotlin.test.assertTrue(r.earned > 0)
        kotlin.test.assertTrue(r.missed.isNotEmpty())
    }
}

class WidgetInfoTest {
    @Test
    fun showsNextUndoneQuestAndProgress() {
        val t = java.time.LocalDate.of(2026, 11, 30).toEpochDay()
        val s = firstRunState(t)
        val w = s.widgetInfo(0)
        val todays = s.questsOn(t)
        kotlin.test.assertEquals(todays.size, w.total)
        if (todays.isNotEmpty()) {
            kotlin.test.assertEquals(todays.first().id, w.questId)
            kotlin.test.assertTrue(w.label.startsWith("NEXT QUEST"))
            val (s2, _) = s.complete(todays.first().id)
            val w2 = s2.widgetInfo(0)
            kotlin.test.assertEquals(1, w2.done)
            kotlin.test.assertTrue(w2.goalPct >= 0)
        } else {
            kotlin.test.assertEquals("REST DAY", w.label)
        }
    }
}
