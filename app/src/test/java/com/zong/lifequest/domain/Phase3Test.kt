package com.zong.lifequest.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Phase3Test {
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()

    /** 12/1(화)에 시작하면 매주 화~월 */
    @Test fun weekFollowsStartDay() {
        val start = day(2026, 12, 1)
        val s = firstRunState(start).rollover(start)
        assertEquals(start, s.weekAnchor)
        assertEquals(start, s.wk(start))
        assertEquals(start, s.wk(day(2026, 12, 7)))           // 월요일까지 같은 주
        assertEquals(day(2026, 12, 8), s.wk(day(2026, 12, 8))) // 화요일부터 새 주
        assertEquals("12/1(화) 시작 · 매주 화~월", s.weekRule())
    }

    /** 주가 해·달을 넘어가도 7일 단위가 그대로 */
    @Test fun weekCrossesMonthAndYear() {
        val start = day(2026, 12, 1)
        val s = firstRunState(start).rollover(start)
        assertEquals(day(2026, 12, 29), s.wk(day(2027, 1, 4)))
        assertEquals(day(2027, 1, 5), s.wk(day(2027, 1, 5)))
        val (a, b) = periodRange(false, day(2027, 1, 1), 0, s.weekAnchor)
        assertEquals(day(2026, 12, 29), a); assertEquals(day(2027, 1, 4), b)
    }

    /** 주가 바뀌면 주간 횟수가 0부터 */
    @Test fun weeklyProgressResetsEachWeek() {
        val start = day(2026, 12, 1)
        var s = firstRunState(start).rollover(start).setWeekly(Cat.MND, "일기 주 3회", 3)
        val g = s.weeklyGoals().first { it.cat == Cat.MND }
        for (d in 0L..2L) {
            s = s.rollover(start + d).complete(5, roll = 1.0).first
        }
        assertEquals(3, s.wgDone(g))
        assertTrue(s.wgPaid(g))
        s = s.rollover(start + 7)
        assertEquals(0, s.wgDone(s.weeklyGoals().first { it.cat == Cat.MND }))
        assertTrue(!s.wgPaid(s.weeklyGoals().first { it.cat == Cat.MND }))
    }

    /** 같은 분류 퀘스트 두 개를 따로 목표로 */
    @Test fun splitWeeklyGoals() {
        val start = day(2026, 12, 1)
        var s = firstRunState(start).rollover(start)
        s = s.copy(quests = s.quests + Quest(9, "수학 공부", Cat.INT, ALL_DAYS, null, 30))
        s = s.setWeekly(Cat.INT, "공부", 3, split = true, each = mapOf(3 to 2, 9 to 4))
        val gs = s.weeklyGoals().filter { it.cat == Cat.INT }
        assertEquals(setOf("q3", "q9"), gs.map { it.key }.toSet())
        assertEquals(2, gs.first { it.key == "q3" }.target)
        assertEquals(4, gs.first { it.key == "q9" }.target)
    }

    /** 앱을 월말에 깔면 그 달 절약 보너스는 주지 않는다 (11월 30일 설치 → 12/1) */
    @Test fun noMonthBonusForPartialMonth() {
        val nov30 = day(2026, 11, 30)
        var s = firstRunState(nov30).rollover(nov30)
        val before = s.goal!!.saved
        s = s.rollover(day(2026, 12, 1))
        assertEquals(before, s.goal!!.saved)
    }

    @Test fun completeThenUndoRestores() {
        val t = day(2026, 12, 2)
        val s0 = firstRunState(t).rollover(t)
        val s1 = s0.complete(5, roll = 1.0).first.uncomplete(5)
        assertEquals(s0.goal!!.saved, s1.goal!!.saved)
        assertEquals(s0.xp, s1.xp)
        assertTrue(!s1.isDone(5))
    }

    @Test fun setSavedAndClearPays() {
        val t = day(2026, 12, 2)
        var s = firstRunState(t).rollover(t).setSaved(0)
        assertEquals(0, s.goal!!.saved)
        s = s.addManualPay("마트", 10_000, null, System.currentTimeMillis()).clearPays()
        assertTrue(s.pays.isEmpty())
    }

    /** 생활비 60만 · 남길 돈 10만: 월초에는 목표대로 10만 남는 것으로 보고, 많이 쓰면 줄어든다 */
    @Test fun savePlanPace() {
        val s = firstRunState(day(2026, 12, 1)).copy(budget = 600_000, saveGoal = 100_000)
        val p1 = s.savePlan(0, day(2026, 12, 1))
        assertEquals(500_000, p1.cap)
        assertEquals(100_000, p1.projLeft)
        assertTrue(p1.onTrack)
        val p2 = s.savePlan(300_000, day(2026, 12, 15)) // 반달에 30만
        assertTrue(!p2.onTrack)
        assertTrue(p2.projLeft < 0)
        val p3 = s.savePlan(150_000, day(2026, 12, 16))
        assertTrue(p3.onTrack)
        assertTrue(p3.projLeft > 100_000)
    }
}
