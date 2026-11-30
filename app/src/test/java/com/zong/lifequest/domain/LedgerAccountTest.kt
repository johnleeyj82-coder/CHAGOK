package com.zong.lifequest.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LedgerAccountTest {
    private val t = java.time.LocalDate.of(2026, 12, 10).toEpochDay()
    private val now = java.time.LocalDate.of(2026, 12, 10).atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun st(): AppState = firstRunState(t).rollover(t).copy(
        accounts = listOf(
            Account("생활비 통장", "", 300_000, hints = listOf("우리 1234")),
            Account("증권 계좌", "", 0, hints = listOf("토스증권")),
            Account("적금", "", 0, hints = listOf("카카오뱅크")),
        ),
    )

    @Test fun parserReadsAccountAndBalance() {
        val p = assertNotNull(PayParser.parse("[우리은행]", "우리(1234) 출금 50,000원 12/10 12:00 잔액 1,234,567원"))
        assertEquals(50_000, p.amount)
        assertEquals(1_234_567, p.balance)
        assertTrue(p.acct.contains("1234"), p.acct)
        val m = assertNotNull(PayParser.parse("신한카드", "신한카드(5678)승인 홍*동 12,000원 일시불 스타벅스"))
        assertTrue(m.acct.endsWith("5678"), m.acct)
        assertNull(m.balance)
    }

    @Test fun spendGoesToMatchedAccountAndSyncsBalance() {
        val p = ParsedPay(50_000, "마트", "우리은행", PayKind.SPEND, acct = "우리은행 1234", balance = 777_000)
        val (s, out) = st().receive(p, now)
        assertEquals(PayOutcome.NEW, out)
        val a = s.accounts.first { it.name == "생활비 통장" }
        assertEquals(777_000, a.balance)
        assertNotNull(a.syncedAt)
        assertEquals("생활비 통장", s.pays.first().account)
    }

    @Test fun pairsTransferBetweenMyAccounts() {
        var s = st()
        s = s.receive(ParsedPay(200_000, "토스증권", "우리은행", PayKind.SPEND, acct = "우리 1234"), now).first
        val (s2, out) = s.receive(ParsedPay(200_000, "홍길동", "토스증권", PayKind.INCOME, acct = "토스증권"), now + 60_000, now + 60_000)
        assertEquals(PayOutcome.TRANSFER, out)
        val tr = s2.pays.filter { it.kind == PayKind.TRANSFER }
        assertEquals(1, tr.size)
        assertEquals("생활비 통장", tr[0].account); assertEquals("증권 계좌", tr[0].toAccount)
        assertEquals(1, s2.pays.size)
        assertEquals(100_000, s2.accounts.first { it.name == "생활비 통장" }.balance)
        assertEquals(200_000, s2.accounts.first { it.name == "증권 계좌" }.balance)
        assertEquals(0, s2.spentIn(monthKey(t)))
    }

    @Test fun transferChecksSalarySplit() {
        var s = st().startSplit(1_400_000, t, "생활비 통장")
        s = s.receive(ParsedPay(200_000, "", "우리은행", PayKind.SPEND, acct = "우리 1234"), now).first
        s = s.receive(ParsedPay(200_000, "", "토스증권", PayKind.INCOME, acct = "토스증권"), now + 1000, now + 1000).first
        assertEquals(listOf(false, true, false), s.splitRun!!.done)
    }

    @Test fun strangersAreNotTransfers() {
        var s = st()
        s = s.receive(ParsedPay(10_000, "친구", "우리은행", PayKind.SPEND, acct = "우리 1234"), now).first
        val (_, out) = s.receive(ParsedPay(10_000, "다른 친구", "모르는은행", PayKind.INCOME, acct = "모르는은행 9999"), now + 1000, now + 1000)
        assertEquals(PayOutcome.INCOME, out)
    }

    @Test fun manualAccountAndTransferLearnHints() {
        var s = st()
        s = s.receive(ParsedPay(30_000, "편의점", "하나카드", PayKind.SPEND, acct = "하나카드 4321"), now).first
        val id = s.pays.first().id
        s = s.setPayAccount(id, "적금")
        assertTrue("하나카드 4321" in s.accounts.first { it.name == "적금" }.hints)
        assertEquals(-30_000, s.accounts.first { it.name == "적금" }.balance)
        s = s.makeTransfer(id, "적금", "증권 계좌")
        assertEquals(PayKind.TRANSFER, s.pays.first().kind)
        assertEquals(30_000, s.accounts.first { it.name == "증권 계좌" }.balance)
        assertEquals(-30_000, s.accounts.first { it.name == "적금" }.balance)
        s = s.deletePay(id)
        assertEquals(0, s.accounts.first { it.name == "적금" }.balance)
        assertEquals(0, s.accounts.first { it.name == "증권 계좌" }.balance)
    }

    @Test fun renamingAccountUpdatesRecords() {
        var s = st().receive(ParsedPay(5_000, "카페", "우리", PayKind.SPEND, acct = "우리 1234"), now).first
        val after = s.accounts.map { if (it.name == "생활비 통장") it.copy(name = "주거래") else it }
        s = s.saveAccounts(s.accounts, after)
        assertEquals("주거래", s.pays.first().account)
        assertEquals("주거래", s.split.first().account)
    }

    @Test fun accountMustBeConfirmed() {
        var s = st()
        s = s.receive(ParsedPay(9_000, "식당", "모르는카드", PayKind.SPEND, acct = "모르는카드 0000"), now).first
        val p = s.pays.first()
        assertEquals(false, p.acctSure)
        s = s.setPayAccount(p.id, "생활비 통장")
        assertEquals(true, s.pays.first().acctSure)
        val m = st().receive(ParsedPay(9_000, "식당", "우리은행", PayKind.SPEND, acct = "우리 1234"), now).first
        assertEquals(true, m.pays.first().acctSure)
    }

    @Test fun switchSpendToIncomeMovesBalanceBack() {
        var s = st()
        s = s.receive(ParsedPay(20_000, "환불", "우리은행", PayKind.SPEND, acct = "우리 1234"), now).first
        val id = s.pays.first().id
        assertEquals(280_000, s.accounts.first { it.name == "생활비 통장" }.balance)
        s = s.switchKind(id)
        assertEquals(PayKind.INCOME, s.pays.first().kind)
        assertEquals(320_000, s.accounts.first { it.name == "생활비 통장" }.balance)
        assertEquals(0, s.spentIn(monthKey(t)))
        s = s.switchKind(id)
        assertEquals(280_000, s.accounts.first { it.name == "생활비 통장" }.balance)
    }

    @Test fun manualIncome() {
        val s = st().addManualIncome("용돈", 50_000, now, "적금")
        assertEquals(50_000, s.accounts.first { it.name == "적금" }.balance)
        assertEquals(PayKind.INCOME, s.pays.first().kind)
    }

    @Test fun editNameAndAmount() {
        var s = st().receive(ParsedPay(10_000, "알수없음", "우리은행", PayKind.SPEND, acct = "우리 1234"), now).first
        val id = s.pays.first().id
        s = s.editPay(id, "동네 마트", 12_500)
        assertEquals("동네 마트", s.pays.first().merchant)
        assertEquals(12_500, s.pays.first().amount)
        assertEquals(287_500, s.accounts.first { it.name == "생활비 통장" }.balance)
    }
}
