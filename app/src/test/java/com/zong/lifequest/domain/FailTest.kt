package com.zong.lifequest.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FailTest {
    private val t = LocalDate.of(2026, 12, 2).toEpochDay() // 수
    private fun st() = firstRunState(t).rollover(t)

    @Test fun failGivesNoRewardNoPenalty() {
        val s0 = st()
        val s1 = s0.failQuest(5)
        assertTrue(s1.isFailed(5))
        assertEquals(s0.goal!!.saved, s1.goal!!.saved)
        assertEquals(s0.xp, s1.xp)
        assertFalse(s1.canPostpone(5))
        assertFalse(s1.canFail(5))
        assertEquals(s0, s1.unfailQuest(5))
    }

    @Test fun completingFailedQuestClearsFail() {
        val s0 = st()
        val (s1, g) = s0.failQuest(5).complete(5, roll = 1.0)
        assertTrue(g.won > 0)
        assertTrue(s1.isDone(5))
        assertFalse(s1.isFailed(5))
    }

    @Test fun cannotFailDoneQuest() {
        val s = st().complete(5, roll = 1.0).first
        assertFalse(s.canFail(5))
        assertEquals(s, s.failQuest(5))
    }

    @Test fun failBreaksStreakLikeMissedDay() {
        var s = st()
        val qs = s.questsOn(t)
        for (q in qs.dropLast(1)) s = s.complete(q.id, roll = 1.0).first
        s = s.failQuest(qs.last().id)
        assertEquals(0, s.streak)
        s = s.rollover(t + 1)
        assertEquals(0, s.streak)
    }

    @Test fun failsShowInReports() {
        var s = st().failQuest(5)
        val w = s.weekReport(s.wk())
        assertEquals(1, w.failed)
        assertTrue(w.missed.any { it.first.id == 5 })
        val m = s.monthReport(t)
        assertEquals(1, m.failed)
        assertTrue(m.scheduled >= 1)
        s = s.rollover(t + 1)
        assertEquals(1, s.monthReport(t).failed)
    }

    @Test fun sideFailAndUndo() {
        var s = st().upsertSide(SideQuest(0, "물 2L", Period.DAILY, SideKind.XP, 10))
        val x = s.side.last()
        s = s.failSide(x.id)
        val f = s.side.first { it.id == x.id }
        assertTrue(s.sideFailedThisPeriod(f))
        assertEquals(0, s.checkSide(x.id).let { (a, _) -> if (a.sideFailedThisPeriod(a.side.first { it.id == x.id })) 1 else 0 })
        s = s.unfailSide(x.id)
        assertFalse(s.sideFailedThisPeriod(s.side.first { it.id == x.id }))
        // 다음 날엔 실패 표시가 풀린다
        s = s.failSide(x.id).rollover(t + 1)
        assertFalse(s.sideFailedThisPeriod(s.side.first { it.id == x.id }))
    }
}
