package com.zong.lifequest.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StashTest {
    private val t = LocalDate.of(2026, 12, 2).toEpochDay()
    private fun st(): AppState {
        val s = firstRunState(t).rollover(t)
        return s.copy(accounts = listOf(Account("입출금", "", 100_000), Account("적금", "", 0), Account("증권 계좌", "", 0)))
    }
    private fun bal(s: AppState, n: String) = s.accounts.first { it.name == n }.balance

    @Test fun checkMovesMoneyAndUncheckReverts() {
        var s = st().saveStash(Stash(0, t, "용돈", 100_000, "입출금", listOf(StashPart("적금", 60_000), StashPart("증권 계좌", 30_000))))
        val x = s.stashes.single()
        assertEquals(10_000, x.left)
        s = s.toggleStashPart(x.id, 0)
        assertEquals(60_000, bal(s, "적금")); assertEquals(40_000, bal(s, "입출금"))
        assertTrue(s.stashes.single().parts[0].done)
        s = s.toggleStashPart(x.id, 0)
        assertEquals(0, bal(s, "적금")); assertEquals(100_000, bal(s, "입출금"))
    }

    @Test fun editKeepsBalancesConsistent() {
        var s = st().saveStash(Stash(0, t, "용돈", 100_000, "입출금", listOf(StashPart("적금", 60_000))))
        val id = s.stashes.single().id
        s = s.toggleStashPart(id, 0)
        // 금액을 50,000 으로 고침 (체크는 유지)
        s = s.saveStash(s.stashes.single().let { it.copy(parts = listOf(it.parts[0].copy(amount = 50_000))) })
        assertEquals(50_000, bal(s, "적금")); assertEquals(50_000, bal(s, "입출금"))
        s = s.deleteStash(id)
        assertEquals(0, bal(s, "적금")); assertEquals(100_000, bal(s, "입출금"))
        assertTrue(s.stashes.isEmpty())
    }

    @Test fun cashSourceDoesNotTouchOtherAccount() {
        var s = st().saveStash(Stash(0, t, "세뱃돈", 50_000, null, listOf(StashPart("적금", 50_000))))
        s = s.toggleStashPart(s.stashes.single().id, 0)
        assertEquals(50_000, bal(s, "적금")); assertEquals(100_000, bal(s, "입출금"))
        assertTrue(s.stashes.single().allDone)
    }

    @Test fun survivesSerialization() {
        val s = st().saveStash(Stash(0, t, "용돈", 10_000, "입출금", listOf(StashPart("적금", 10_000, true))))
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val back = json.decodeFromString(AppState.serializer(), json.encodeToString(AppState.serializer(), s))
        assertEquals(s.stashes, back.stashes)
    }
}
