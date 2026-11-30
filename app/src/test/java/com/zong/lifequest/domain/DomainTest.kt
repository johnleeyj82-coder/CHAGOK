package com.zong.lifequest.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class PayParserTest {
    private fun p(t: String?, x: String?, app: String = "") = PayParser.parse(t, x, app)

    @Test fun shinhanBracket() {
        val r = assertNotNull(p(null, "[신한카드] 승인 6,500원 스타벅스 강남점 11/30 08:12"))
        assertEquals(6500, r.amount); assertEquals("스타벅스 강남점", r.merchant); assertEquals("신한카드", r.source)
        assertEquals(PayKind.SPEND, r.kind); assertFalse(r.cancel)
    }
    @Test fun kbWithRunningTotal() {
        val r = assertNotNull(p("KB국민카드", "KB국민카드1234승인 홍*동 18,000원 일시불 11/28 15:10 교보문고 누적 523,000원"))
        assertEquals(18000, r.amount); assertEquals("교보문고", r.merchant); assertEquals("KB국민카드", r.source)
    }
    @Test fun hyundaiParen() {
        val r = assertNotNull(p("현대카드 승인", "홍*동 12,400원(일시불) 카카오T 11/29 19:02"))
        assertEquals(12400, r.amount); assertEquals("카카오T", r.merchant)
    }
    @Test fun cancel() {
        val r = assertNotNull(p(null, "[신한카드] 승인취소 6,500원 스타벅스 강남점 11/30 09:12"))
        assertTrue(r.cancel); assertEquals("스타벅스 강남점", r.merchant)
    }
    @Test fun salaryIncome() {
        val r = assertNotNull(p("입금 1,400,000원", "주식회사라이프 → 내 입출금통장(1234)", "카카오뱅크"))
        assertEquals(1_400_000, r.amount); assertEquals(PayKind.INCOME, r.kind); assertEquals("주식회사라이프", r.merchant)
    }
    @Test fun tossPay() {
        val r = assertNotNull(p("토스페이", "스타벅스에서 6,500원 결제했어요"))
        assertEquals(6500, r.amount); assertEquals("스타벅스", r.merchant)
    }
    @Test fun won() {
        val r = assertNotNull(p("Samsung Wallet", "₩23,800 결제 완료 올리브영 강남"))
        assertEquals(23800, r.amount); assertEquals("올리브영 강남", r.merchant)
    }
    @Test fun promoIgnored() { assertNull(p("신한카드", "12월 이벤트! 최대 10,000원 캐시백 혜택을 받으세요")) }
    @Test fun nonPayIgnored() { assertNull(p("카카오톡", "오늘 저녁 7시에 보자")) }
    @Test fun transferOut() {
        val r = assertNotNull(p("출금 50,000원", "홍길동 → 생활비 통장", "카카오뱅크"))
        assertEquals(PayKind.SPEND, r.kind); assertEquals(50000, r.amount)
    }
}

class BalanceTest {
    private val t0 = LocalDate.of(2026, 12, 1).toEpochDay() // 화요일
    private fun st() = firstRunState(t0)

    @Test fun poolMatchesPlanExample() {
        // 10만원, 45일 → 하루 1,758원 (기획서 2.5 ①)
        val s = st()
        assertEquals(45, s.periodDays())
        assertEquals(1758.0, s.pool(), 1.0)
    }
    @Test fun sharesSumToOne() {
        val s = st()
        assertEquals(1.0, s.shares().values.sum(), 1e-9)
        val s2 = s.copy(stats = s.stats + (Cat.STR to 13), focus = Cat.STR)
        assertEquals(1.0, s2.shares().values.sum(), 1e-9)
        assertTrue(s2.shares()[Cat.STR]!! > s.shares()[Cat.STR]!!)
    }
    @Test fun vitLowestBase() { assertTrue(Cat.entries.all { it == Cat.VIT || it.base > Cat.VIT.base }) }
    @Test fun rewardPositive() {
        val s = st()
        s.quests.forEach { q -> val r = s.reward(q); assertTrue(r.won > 0, q.title); assertTrue(r.xp >= 3) }
    }
    @Test fun fullWeekRoughlyMatchesDailyPool() {
        // 일주일 메인 퀘스트를 다 깨면 하루 풀 × 7 × 70% 정도
        val s = st()
        var total = 0L
        for (d in 0 until 7) { val day = t0 + d; s.questsOn(day).forEach { total += s.reward(it).won } }
        val expect = s.pool() * 7 * Bal.FR_MAIN
        assertTrue(kotlin.math.abs(total - expect) / expect < 0.08, "total=$total expect=$expect")
    }
}

class LogicTest {
    private val t0 = LocalDate.of(2026, 12, 1).toEpochDay() // 화요일
    private fun st() = firstRunState(t0)

    @Test fun completeAndUndo() {
        val s = st()
        val q = s.questsOn(t0).first()
        val (a, g) = s.complete(q.id)
        assertTrue(g.won > 0); assertEquals(g.won, a.goal!!.saved); assertTrue(a.isDone(q.id))
        val b = a.uncomplete(q.id)
        assertEquals(0, b.goal!!.saved); assertFalse(b.isDone(q.id))
    }
    @Test fun allClearStreakAndUndo() {
        var s = st()
        val qs = s.questsOn(t0)
        var last = Gain()
        qs.forEach { val (a, g) = s.complete(it.id); s = a; last = g }
        assertEquals(1, s.streak); assertEquals(1, last.streak); assertTrue(last.streakBonus > 0)
        val before = s.goal!!.saved
        s = s.uncomplete(qs.last().id)
        assertEquals(0, s.streak)
        assertTrue(s.goal!!.saved < before - last.streakBonus + 1)
    }
    @Test fun rolloverBreaksStreakAfterMissedDay() {
        var s = st()
        s.questsOn(t0).forEach { s = s.complete(it.id).first }
        assertEquals(1, s.streak)
        s = s.rollover(t0 + 1)
        assertEquals(1, s.streak) // 다음 날은 아직 진행 중
        assertEquals(1.0, s.hist[t0])
        s = s.rollover(t0 + 3) // t0+1, t0+2 를 놓침
        assertEquals(0, s.streak)
        assertTrue(s.inbox.any { it.contains("끊겼") })
    }
    @Test fun levelUpGivesPoint() {
        val (s, ups) = st().gainXp(250)
        assertEquals(2, ups); assertEquals(3, s.lv); assertEquals(50, s.xp); assertEquals(2, s.pts)
        val s2 = s.plusStat(Cat.INT)
        assertEquals(1, s2.statOf(Cat.INT)); assertEquals(1, s2.pts)
    }
    @Test fun pointsCapAtTwenty() {
        val (s, _) = st().gainXp(100 * 30)
        assertEquals(20, s.pts)
    }
    @Test fun weeklyPaysOnce() {
        var s = st().setWeekly(Cat.STR, "운동 1회", 1)
        val q = s.quests.first { it.cat == Cat.STR }
        val day = t0 + 1 // 수요일 (헬스 월수금)
        s = s.rollover(day)
        val (a, g) = s.complete(q.id)
        assertEquals(Cat.STR, g.weeklyCat); assertTrue(g.weeklyWon > 0)
        val b = a.uncomplete(q.id)
        assertEquals(0, b.goal!!.saved)
    }
    @Test fun wakeSnoozeReduces() {
        val s = st()
        val full = s.completeWake(0).second.won
        val less = s.completeWake(1).second.won
        assertTrue(less < full, "$less < $full")
    }
    @Test fun ledgerFlow() {
        var s = st()
        val now = 1_800_000_000_000L
        val (a, o) = s.receive(ParsedPay(6500, "스타벅스", "신한카드", PayKind.SPEND), now)
        assertEquals(PayOutcome.NEW, o); s = a
        assertEquals(1, s.pending().size)
        s = s.classify(s.pays.first().id, "카페", null, fromNotice = true)
        assertEquals(0, s.pending().size); assertEquals("카페", s.memory["스타벅스"]); assertEquals(1, s.quickOk)
        val (b, o2) = s.receive(ParsedPay(5900, "스타벅스", "신한카드", PayKind.SPEND), now + 600_000)
        assertEquals(PayOutcome.AUTO, o2); assertEquals("카페", b.pays.first().category)
        val (c, o3) = b.receive(ParsedPay(5900, "스타벅스", "카드문자", PayKind.SPEND), now + 630_000)
        assertEquals(PayOutcome.DUPLICATE, o3)
        val (d, o4) = c.receive(ParsedPay(5900, "스타벅스", "신한카드", PayKind.SPEND, cancel = true), now + 900_000)
        assertEquals(PayOutcome.CANCELLED, o4); assertEquals(1, d.pays.size)
    }
    @Test fun holdIsNotQuick() {
        var s = st()
        val (a, _) = s.receive(ParsedPay(3200, "GS25", "신한카드", PayKind.SPEND), 1_800_000_000_000L); s = a
        s = s.hold(s.pays.first().id)
        assertEquals(0, s.quickOk); assertEquals(1, s.pending().size)
        s = s.ignore(s.pays.first().id, fromNotice = false)
        assertEquals(1, s.quickOk); assertEquals(0, s.pending().size)
    }
    @Test fun salarySplit() {
        var s = st()
        val (a, o) = s.receive(ParsedPay(1_400_000, "주식회사라이프", "카카오뱅크", PayKind.INCOME), 1_800_000_000_000L); s = a
        assertEquals(PayOutcome.INCOME, o)
        s = s.recordIncome(s.pays.first().id, fromNotice = true)
        assertNotNull(s.splitRun)
        val lv = s.lv; val xp = s.xp
        s = s.splitMove(0).first; s = s.splitMove(1).first
        val (z, _) = s.splitMove(2)
        assertTrue(z.splitRun!!.done.all { it })
        assertEquals(xp + 30, z.xp + (z.lv - lv) * 100)
        assertEquals(600_000, z.accounts.first { it.name == "생활비 통장" }.balance)
    }
    @Test fun budgetBonusAtMonthEnd() {
        var s = st().rollover(LocalDate.of(2026, 12, 20).toEpochDay())
        s = s.addManualPay("마트", 100_000, "장보기", java.time.LocalDate.of(2026, 12, 20).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
        val before = s.goal!!.saved
        s = s.rollover(LocalDate.of(2027, 1, 2).toEpochDay())
        // 남은 50만원이면 보너스가 크지만 목표 금액(10만원)의 20%인 2만원으로 막힌다
        assertEquals(before + 20_000, s.goal!!.saved)
    }
    @Test fun newGoalResets() {
        var s = st().gainXp(500).first.addSaved(120_000)
        s = s.startNewGoal(bought = true, t = t0 + 30)
        assertEquals(1, s.lv); assertEquals(0, s.pts); assertEquals(20_000, s.goal!!.saved); assertEquals(1, s.trophies.size)
    }
    @Test fun serializationRoundTrip() {
        val s = st().complete(1).first
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val txt = json.encodeToString(AppState.serializer(), s)
        assertEquals(s, json.decodeFromString(AppState.serializer(), txt))
    }
}
