package com.zong.lifequest.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PerkTest {
    private val t = java.time.LocalDate.of(2026, 11, 30).toEpochDay()
    private fun base() = firstRunState(t).rollover(t)

    @Test fun everySlotHasTwoChoices() {
        for (c in Cat.entries) for (tier in 1..4) assertEquals(2, Perks.options(c, tier).size, "$c $tier")
    }

    @Test fun choosingNeedsPointsAndIsPermanent() {
        var s = base()
        assertEquals(s, s.choosePerk("INT_1b"))
        s = s.copy(stats = s.stats + (Cat.INT to 5))
        assertEquals(1, s.openSlots())
        s = s.choosePerk("INT_1b")
        assertEquals("INT_1b", s.perks["INT_1"])
        assertEquals(s, s.choosePerk("INT_1a"))
        assertEquals(0, s.openSlots())
    }

    @Test fun critDoublesReward() {
        val s = base().copy(stats = base().stats + (Cat.INT to 5)).choosePerk("INT_1b")
        val q = s.questsOn(t).firstOrNull { it.cat == Cat.INT } ?: return
        val normal = s.complete(q.id, roll = 0.99).second
        val crit = s.complete(q.id, roll = 0.01).second
        assertTrue(crit.crit); assertFalse(normal.crit)
        assertEquals(normal.won * 2, crit.won)
    }

    @Test fun weekEasyLowersTarget() {
        val s = base().copy(stats = base().stats + (Cat.INT to 15))
        val before = s.weekTarget(Cat.INT)
        val after = s.choosePerk("INT_3b").weekTarget(Cat.INT)
        assertEquals(maxOf(1, before - 1), after)
    }

    @Test fun shieldKeepsStreakOnce() {
        val s0 = base()
        val day = t
        // 이틀 전까지 3일 연속, 어제는 놓침
        val s = s0.copy(streak = 3, streakDay = day - 2, today = day - 1, stats = s0.stats + (Cat.WIL to 15)).choosePerk("WIL_3a")
        val hasQuestYesterday = s.questsOn(day - 1).isNotEmpty()
        val r = s.rollover(day)
        if (hasQuestYesterday) {
            assertEquals(3, r.streak)
            assertEquals(weekStart(day - 1), r.shieldWeek)
        }
        val noShield = s0.copy(streak = 3, streakDay = day - 2, today = day - 1).rollover(day)
        if (hasQuestYesterday) assertEquals(0, noShield.streak)
    }

    @Test fun saveBonusGrowsWithGoal() {
        val s = base().copy(goal = Goal("노트북", 2_000_000, 0, t, t + 90), saveGoal = 100_000)
        val half = s.budgetBonus(50_000)
        val full = s.budgetBonus(100_000)
        val over = s.budgetBonus(150_000)
        assertEquals(17_500, half) // 50,000 × (20% + 30% × 0.5)
        assertEquals(50_000, full)
        assertEquals(80_000, over)
        assertEquals(400_000, s.budgetBonus(10_000_000)) // 상한: 목표 금액의 20%
    }

    @Test fun newGoalCanKeepOrResetQuests() {
        val s = base().copy(stats = base().stats + (Cat.INT to 5)).choosePerk("INT_1a")
        val keep = s.startNewGoal(false, t, resetQuests = false)
        assertEquals(s.quests, keep.quests)
        assertTrue(keep.perks.isEmpty())
        assertEquals(s.pays, keep.pays)
        val wipe = s.startNewGoal(false, t, resetQuests = true)
        assertTrue(wipe.quests.isEmpty())
        assertEquals(s.accounts, wipe.accounts)
    }
}
