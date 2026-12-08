package com.zong.lifequest.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PastEditTest {
    private val t = LocalDate.of(2026, 12, 2).toEpochDay() // 수
    private fun st() = firstRunState(t).rollover(t)

    private fun AppState.doAll(d: Long): AppState {
        var s = this
        for (q in s.questsOn(d)) s = s.complete(q.id, roll = 1.0).first
        return s
    }

    @Test fun onlyRecentPastDaysEditable() {
        val s = st().rollover(t + 10)
        assertFalse(s.canEditPast(t + 10)) // 오늘
        assertTrue(s.canEditPast(t + 9))
        assertTrue(s.canEditPast(t + 3))
        assertFalse(s.canEditPast(t + 2)) // 8일 전
        assertFalse(st().rollover(t + 1).canEditPast(t - 1)) // 쓰기 전
    }

    @Test fun markForgottenQuestDoneGivesRewardAndBack() {
        var s = st()
        val qs = s.questsOn(t)
        s = s.complete(qs[0].id, roll = 1.0).first.rollover(t + 1)
        val saved0 = s.goal!!.saved
        val xp0 = s.xp + s.lv * Bal.XP_PER_LEVEL
        val earn0 = s.dayEarn[t] ?: 0L
        val s1 = s.setPastMark(t, qs[1].id, DayMark.DONE)
        assertEquals(DayMark.DONE, s1.dayLog(t).items.first { it.id == qs[1].id }.mark)
        assertTrue(s1.goal!!.saved > saved0)
        assertTrue(s1.xp + s1.lv * Bal.XP_PER_LEVEL > xp0)
        assertEquals(s1.goal!!.saved - saved0, (s1.dayEarn[t] ?: 0L) - earn0)
        assertEquals(2.0 / qs.size, s1.hist[t]!!, 1e-9)
        // 되돌리면 저금통이 원래대로
        val s2 = s1.setPastMark(t, qs[1].id, DayMark.MISSED)
        assertEquals(saved0, s2.goal!!.saved)
        assertEquals(DayMark.MISSED, s2.dayLog(t).items.first { it.id == qs[1].id }.mark)
    }

    @Test fun undoOriginalCompletionUsesPaidAmount() {
        var s = st()
        val id = s.questsOn(t).first().id
        val (a, g) = s.complete(id, roll = 0.0) // 크리티컬일 수도 있는 실제 보상
        s = a.rollover(t + 1)
        val saved0 = s.goal!!.saved
        s = s.setPastMark(t, id, DayMark.FAILED)
        assertEquals(saved0 - g.won, s.goal!!.saved)
        assertTrue(s.isFailed(id, t))
        assertEquals(DayMark.FAILED, s.dayLog(t).items.first { it.id == id }.mark)
    }

    @Test fun failedToDoneClearsFail() {
        var s = st()
        val id = s.questsOn(t).first().id
        s = s.failQuest(id).rollover(t + 1).setPastMark(t, id, DayMark.DONE)
        assertFalse(s.isFailed(id, t))
        assertTrue(id in s.doneLog[t].orEmpty())
    }

    @Test fun fillingYesterdayRestoresStreak() {
        var s = st().doAll(t)
        assertEquals(1, s.streak)
        s = s.rollover(t + 1)
        val qs = s.questsOn(t + 1)
        for (q in qs.drop(1)) s = s.complete(q.id, roll = 1.0).first
        s = s.rollover(t + 2)
        assertEquals(0, s.streak) // 어제 하나 깜빡해서 끊김
        s = s.doAll(t + 2)
        assertEquals(1, s.streak)
        val saved0 = s.goal!!.saved
        s = s.setPastMark(t + 1, qs[0].id, DayMark.DONE)
        assertEquals(3, s.streak)
        assertEquals(t + 2, s.streakDay)
        assertEquals(t + 1, s.prevStreakDay)
        assertTrue(s.goal!!.saved > saved0)
        assertTrue((s.pastPaid[t + 1]?.get(STREAK_KEY)?.won ?: 0) > 0)
        // 다시 못 함으로 돌리면 연속 1일, 보너스도 되돌림
        s = s.setPastMark(t + 1, qs[0].id, DayMark.MISSED)
        assertEquals(1, s.streak)
        assertEquals(saved0, s.goal!!.saved)
        // 오늘 완료 취소도 일관되게 동작
        s = s.uncomplete(s.questsOn(t + 2).last().id)
        assertEquals(0, s.streak)
    }

    @Test fun unmarkingBreaksStreak() {
        var s = st().doAll(t).rollover(t + 1).doAll(t + 1).rollover(t + 2)
        assertEquals(2, s.streak)
        s = s.setPastMark(t + 1, s.questsOn(t + 1).first().id, DayMark.FAILED)
        assertEquals(0, s.streak)
        assertEquals(null, s.streakDay)
    }

    @Test fun weeklyRewardPaidWhenBackfillReachesTarget() {
        var s = st().setWeekly(Cat.MND, "일기 2회", 2) // 일기 쓰기(5) 매일
        s = s.complete(5, roll = 1.0).first.rollover(t + 1)
        val ws = s.wk(t)
        assertFalse(s.weeklyPaid[ws].orEmpty().containsKey("MND"))
        s = s.complete(5, roll = 1.0).first
        assertTrue(s.weeklyPaid[ws].orEmpty().containsKey("MND"))
        s = s.uncomplete(5)
        assertFalse(s.weeklyPaid[ws].orEmpty().containsKey("MND"))
        // 어제 것을 지우고 다시 채우는 경로
        s = s.rollover(t + 2)
        s = s.setPastMark(t + 1, 5, DayMark.DONE)
        assertTrue(s.weeklyPaid[ws].orEmpty().containsKey("MND"))
        val saved = s.goal!!.saved
        s = s.setPastMark(t, 5, DayMark.MISSED)
        assertFalse(s.weeklyPaid[ws].orEmpty().containsKey("MND"))
        assertTrue(s.goal!!.saved < saved)
    }

    @Test fun cannotEditUnscheduledOrToday() {
        var s = st().rollover(t + 1)
        assertEquals(s, s.setPastMark(t, 999, DayMark.DONE))
        assertEquals(s, s.setPastMark(t + 1, 5, DayMark.DONE))
        assertEquals(s, s.setPastMark(t, 5, DayMark.OPEN))
        val notOnWed = s.quests.first { 3 !in it.days }.id
        assertEquals(s, s.setPastMark(t, notOnWed, DayMark.DONE))
    }

    @Test fun pastPaidKeptForEditWindow() {
        var s = st()
        val id = s.questsOn(t).first().id
        s = s.complete(id, roll = 1.0).first.rollover(t + 1)
        assertTrue(s.pastPaid[t].orEmpty().containsKey(id))
        s = s.rollover(t + 20)
        assertFalse(s.pastPaid.containsKey(t))
    }
}
