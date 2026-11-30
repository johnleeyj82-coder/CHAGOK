package com.zong.lifequest.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Phase2Test {
    private val t = LocalDate.of(2026, 12, 10).toEpochDay() // 목
    private fun st() = firstRunState(t).rollover(t)

    @Test fun postponeMovesQuestToTomorrow() {
        val s = st()
        val q = s.questsOn(t).first { !it.wake }
        assertTrue(s.canPostpone(q.id))
        val p = s.postpone(q.id)
        assertFalse(p.questsOn(t).any { it.id == q.id })
        assertTrue(p.questsOn(t + 1).any { it.id == q.id })
        assertFalse(p.canPostpone(q.id))
    }

    @Test fun postponeLimitTwoPerDay() {
        var s = st()
        val qs = s.questsOn(t)
        if (qs.size < 3) return
        s = s.postpone(qs[0].id).postpone(qs[1].id)
        assertFalse(s.canPostpone(qs[2].id))
    }

    @Test fun postponingLastQuestCompletesStreak() {
        var s = st()
        val qs = s.questsOn(t)
        for (q in qs.dropLast(1)) s = s.complete(q.id, roll = 1.0).first
        assertEquals(0, s.streak)
        s = s.postpone(qs.last().id)
        assertEquals(1, s.streak)
    }

    @Test fun settlement() {
        var s = st().addSaved(30_000)
        assertEquals(s.goal!!.saved, s.toSettle())
        s = s.settle()
        assertEquals(0, s.toSettle())
        s = s.addSaved(5_000)
        assertEquals(5_000, s.toSettle())
    }

    @Test fun monthReportCountsDone() {
        var s = st()
        val q = s.questsOn(t).first()
        s = s.complete(q.id, roll = 1.0).first
        val r = s.monthReport(LocalDate.of(2026, 12, 1).toEpochDay())
        assertEquals(LocalDate.of(2026, 12, 1).toEpochDay(), r.start)
        assertEquals(t, r.end)
        assertTrue(r.done >= 1)
        assertTrue(r.earned > 0)
    }

    @Test fun difficultyTipForAlwaysDone() {
        var s = st()
        val q = s.quests.first { it.active && !it.wake }
        // 지난 2주 동안 그 퀘스트가 있던 날은 다 깼다고 기록
        val log = HashMap(s.doneLog)
        for (d in (t - 14) until t) if (s.questsOn(d).any { it.id == q.id }) log[d] = listOf(q.id)
        s = s.copy(doneLog = log)
        assertTrue(s.difficultyTips().any { it.contains(q.title) && it.contains("늘리") }, s.difficultyTips().toString())
    }
}
