package com.zong.lifequest.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DayLogTest {
    private val t = LocalDate.of(2026, 12, 2).toEpochDay() // 수
    private fun st() = firstRunState(t).rollover(t)

    @Test fun pastDayShowsDoneFailedMovedMissed() {
        var s = st()
        val qs = s.questsOn(t)
        assertTrue(qs.size >= 4)
        s = s.complete(qs[0].id, roll = 1.0).first
        s = s.failQuest(qs[1].id)
        s = s.postpone(qs[2].id)
        s = s.rollover(t + 1)
        val log = s.dayLog(t)
        assertTrue(log.known)
        fun mark(id: Int) = log.items.first { it.title == qs.first { q -> q.id == id }.title }.mark
        assertEquals(DayMark.DONE, mark(qs[0].id))
        assertEquals(DayMark.FAILED, mark(qs[1].id))
        assertEquals(DayMark.MOVED, mark(qs[2].id))
        assertEquals(DayMark.MISSED, mark(qs[3].id))
        assertEquals(1, log.done)
        assertTrue(log.earned > 0)
    }

    @Test fun todayShowsOpen() {
        val s = st()
        assertTrue(s.dayLog(t).items.all { it.mark == DayMark.OPEN })
    }

    @Test fun beforeInstallUnknown() {
        assertFalse(st().dayLog(t - 3).known)
    }

    @Test fun historyKeptForMonths() {
        var s = st()
        val id = s.questsOn(t).first().id
        s = s.complete(id, roll = 1.0).first
        s = s.rollover(t + 150)
        assertEquals(DayMark.DONE, s.dayLog(t).items.first().mark)
    }
}
