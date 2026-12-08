package com.zong.lifequest.domain

import kotlinx.serialization.Serializable

/**
 * 퀘스트 분류 = 스탯. 기획서 2.5 ③ 기준.
 * base: 기본 가중치 (여가가 가장 낮다), per: 스탯 1점당 몫 증가율 (WIL만 가파르게).
 */
@Serializable
enum class Cat(val abbr: String, val label: String, val base: Double, val per: Double, val color: Long) {
    WIL("WIL", "루틴", 0.9, 0.16, 0xFFFFA940),
    INT("INT", "공부", 1.0, 0.12, 0xFF5AD8E6),
    STR("STR", "운동", 1.0, 0.12, 0xFFFF6F61),
    MND("MND", "취미", 0.9, 0.12, 0xFFB9A6FF),
    VIT("VIT", "여가", 0.7, 0.12, 0xFF6FE0BD);
}

/** 메인 퀘스트. days: java.time.DayOfWeek 값(1=월 … 7=일). */
@Serializable
data class Quest(
    val id: Int,
    val title: String,
    val cat: Cat,
    val days: Set<Int> = ALL_DAYS,
    /** 하루 중 시작 시각(분). null 이면 '언제든'. */
    val startMin: Int? = null,
    /** 걸리는 시간(분). 0 이면 보상 계산에서 30분으로 친다. */
    val durationMin: Int = 0,
    val memo: String = "",
    val active: Boolean = true,
    /** 기상 퀘스트: 알람을 끄면 자동 완료. */
    val wake: Boolean = false,
)

val ALL_DAYS = setOf(1, 2, 3, 4, 5, 6, 7)
val WEEKDAYS = setOf(1, 2, 3, 4, 5)
val WEEKEND = setOf(6, 7)

@Serializable
data class WeeklyQuest(
    val title: String,
    val target: Int,
    /** true 면 이 분류의 일일 퀘스트마다 따로 주간 목표를 둔다 */
    val split: Boolean = false,
    /** 따로 둘 때 퀘스트별 주 목표 횟수 (없으면 그 퀘스트의 요일 수) */
    val each: Map<Int, Int> = emptyMap(),
)

@Serializable
data class Goal(
    val name: String,
    val price: Long,
    val saved: Long,
    val startDay: Long,
    val untilDay: Long,
    /** 실제 계좌로 옮긴(정산한) 금액 */
    val moved: Long = 0,
)

@Serializable
data class Trophy(val name: String, val price: Long, val day: Long)

@Serializable
enum class Period(val label: String) { DAILY("매일"), WEEKLY("매주"), MONTHLY("매월") }

@Serializable
enum class SideKind { XP, WON, PCT }

/** 서브 퀘스트에서 앱이 자동으로 판정하는 종류. */
@Serializable
enum class SideAuto { PAY, BUDGET, SPLIT, NO_SPEND }

@Serializable
data class SideQuest(
    val id: Int,
    val title: String,
    val period: Period,
    val kind: SideKind,
    val value: Int,
    val active: Boolean = true,
    val auto: SideAuto? = null,
    /** 사용자가 직접 만든 서브 퀘스트의 마지막 완료 날짜(epochDay). */
    val lastDoneDay: Long? = null,
    /** 이번 기간에 '실패'로 처리한 날짜. 벌점은 없고 기록만 남는다. */
    val failDay: Long? = null,
)

@Serializable
data class LedgerCat(val name: String, val color: Long)

@Serializable
enum class PayKind {
    SPEND,
    INCOME,
    /** 내 계좌끼리 옮긴 돈. 지출도 수입도 아니다 */
    TRANSFER,
}

@Serializable
data class Payment(
    val id: Long,
    val merchant: String,
    val amount: Long,
    val source: String,
    val timeMillis: Long,
    val kind: PayKind = PayKind.SPEND,
    val category: String? = null,
    val held: Boolean = false,
    val ignored: Boolean = false,
    /** 기억해 둔 가게라서 자동으로 분류됨 */
    val auto: Boolean = false,
    /** 돈이 빠진(지출·이체) 또는 들어온(입금) 내 계좌. 이 계좌 잔액에 이미 반영돼 있다 */
    val account: String? = null,
    /** 이체일 때 돈이 들어간 내 계좌 */
    val toAccount: String? = null,
    /** 알림에서 알아본 계좌 단서 (예: "우리 1234") */
    val acctHint: String = "",
    /** 알림에 찍힌 거래 후 잔액 */
    val balanceAfter: Long? = null,
    /** 계좌를 알림 단어로 알아봤거나 직접 골랐음 (아니면 기록 전에 골라야 한다) */
    val acctSure: Boolean = false,
)

@Serializable
data class SplitRule(val name: String, val amount: Long, val account: String, val color: Long)

/** 이번 달 월급 나눠 담기 진행 상황 */
@Serializable
data class SplitRun(
    val month: String,
    val amount: Long,
    val done: List<Boolean>,
    val held: Boolean = false,
    /** 월급이 들어온 계좌. 옮길 때 여기서 뺀다 */
    val from: String? = null,
)

/** 용돈·추가 입금을 어느 계좌에 얼마 넣었는지 */
@Serializable
data class StashPart(val account: String, val amount: Long, val done: Boolean = false)

@Serializable
data class Stash(
    val id: Long,
    val day: Long,
    val title: String,
    val total: Long,
    /** 돈이 들어온 계좌. 체크하면 여기서 빠지고 담은 계좌로 들어간다. null 이면 현금 등 (빼지 않음) */
    val from: String? = null,
    val parts: List<StashPart> = emptyList(),
) {
    val placed: Long get() = parts.sumOf { it.amount }
    val left: Long get() = total - placed
    val allDone: Boolean get() = parts.isNotEmpty() && parts.all { it.done } && left <= 0
}

@Serializable
data class Account(
    val name: String,
    val bank: String,
    val balance: Long,
    /** 알림에서 이 계좌를 알아볼 단어들 (예: "우리 1234", "토스") */
    val hints: List<String> = emptyList(),
    /** 알림 속 잔액으로 마지막으로 맞춘 시각 */
    val syncedAt: Long? = null,
)

@Serializable
enum class SoundKind { DEFAULT, FILE, SPOTIFY }

@Serializable
data class Alarm(
    val id: Int,
    val hour: Int,
    val minute: Int,
    /** 비어 있으면 한 번만 울림 */
    val days: Set<Int> = WEEKDAYS,
    val name: String = "알람",
    val sound: SoundKind = SoundKind.DEFAULT,
    val soundUri: String? = null,
    val soundName: String = "기본 알람음",
    val volume: Int = 70,
    val ramp: Boolean = true,
    val vibrate: Boolean = true,
    val snoozeMin: Int = 5,
    val wakeQuest: Boolean = false,
    val enabled: Boolean = true,
    /** 알람을 끄면 열 Spotify 재생목록·앨범·곡 링크 (선택) */
    val spotifyUri: String? = null,
)

/** 오늘 완료한 퀘스트 하나의 기록 (되돌리기용으로 받은 보상을 같이 남긴다) */
@Serializable
data class Completion(val won: Long, val xp: Int)

@Serializable
data class Weather(
    val place: String = "",
    val lo: Int,
    val hi: Int,
    val rain: Int,
    val hours: List<HourWx> = emptyList(),
    val fetchedAt: Long,
    /** 비가 가장 많이 올 때의 시각 라벨, 예: "오후" */
    val rainWhen: String = "",
)

@Serializable
data class HourWx(val label: String, val temp: Int, val rain: Int)

@Serializable
data class Settings(
    /** 소리보다 화면 연출이 기본이라 효과음은 꺼진 채로 시작 */
    val sfx: Boolean = false,
    val haptics: Boolean = true,
    val questReminder: Boolean = true,
    val onboarded: Boolean = false,
    /** 결제·입금 알림을 어떻게 띄울지 */
    val payAlert: PayAlert = PayAlert.POPUP,
)

@Serializable
enum class PayAlert {
    /** 알림창 팝업 (무시·보류·기록 버튼) */
    POPUP,
    /** 알람처럼 전체 화면으로 바로 기록 */
    FULL,
    /** 알림 없이 가계부에만 쌓기 */
    OFF,
}

@Serializable
data class AppState(
    val version: Int = 1,
    val nextId: Int = 100,

    // 퀘스트
    val quests: List<Quest> = emptyList(),
    val weekly: Map<Cat, WeeklyQuest> = defaultWeekly(),
    /** 날짜(epochDay) → 그날 완료한 퀘스트 id */
    val doneLog: Map<Long, List<Int>> = emptyMap(),
    /** 미룬 퀘스트: 그날 일정에서 빠진 것 */
    val skipped: Map<Long, List<Int>> = emptyMap(),
    /** 날짜 → 그날 '실패'로 처리한 퀘스트. 보상·벌점 없이 기록만 (연속 달성은 그날 다 못 깬 것과 같다) */
    val failed: Map<Long, List<Int>> = emptyMap(),
    /** 미룬 퀘스트: 그날 일정에 더해진 것 */
    val moved: Map<Long, List<Int>> = emptyMap(),
    /** 저금통 정산일 (매달 며칠, 1~28) */
    val settleDay: Int = 25,
    /** 오늘(today) 완료 기록 */
    val today: Long = 0,
    val doneToday: Map<Int, Completion> = emptyMap(),
    val memoToday: Set<Int> = emptySet(),
    /** 주간 퀘스트 보상 지급 기록 (weekStart → 분류 → 받은 금액) */
    /** 주 첫날(시작일 기준) → 주간 목표 키("INT" 또는 퀘스트별 "q12") → 받은 보상 */
    val weeklyPaid: Map<Long, Map<String, Long>> = emptyMap(),
    /** 차곡을 처음 쓰기 시작한 날. 이보다 먼저 시작한 달은 절약 보너스를 주지 않는다 */
    val since: Long = 0,
    /** 날짜 → 하루 완료율 (잔디) */
    val hist: Map<Long, Double> = emptyMap(),
    /** 날짜 → 그날 저금통에 들어간 돈 (리포트용, 최근 70일) */
    val dayEarn: Map<Long, Long> = emptyMap(),
    /** 날짜 → 퀘스트 id → 그날 받은 보상 (지난 기록 고치기에서 되돌릴 때 쓴다, 최근 8일). 키 -1 은 연속 달성 보너스 */
    val pastPaid: Map<Long, Map<Int, Completion>> = emptyMap(),

    // 성장
    val lv: Int = 1,
    val xp: Int = 0,
    val pts: Int = 0,
    val stats: Map<Cat, Int> = Cat.entries.associateWith { 0 },
    /** 예전 버전의 포커스 스탯. 지금은 쓰지 않고 스킬로 대신한다 (저장 파일 호환용) */
    val focus: Cat = Cat.INT,
    /** 고른 스킬: 칸("INT_2") → 스킬 id("INT_2b") */
    val perks: Map<String, String> = emptyMap(),
    /** 연속 보호막을 쓴 주(첫날) */
    val shieldWeek: Long? = null,
    val streak: Int = 0,
    /** 마지막으로 '다 깬 날' */
    val streakDay: Long? = null,
    val prevStreakDay: Long? = null,
    val streakBonusToday: Long = 0,

    // 목표
    val goal: Goal? = null,
    val trophies: List<Trophy> = emptyList(),

    // 서브 퀘스트
    val side: List<SideQuest> = defaultSide(),

    // 가계부
    val cats: List<LedgerCat> = emptyList(),
    val memory: Map<String, String> = emptyMap(),
    val pays: List<Payment> = emptyList(),
    val income: Long = 1_400_000,
    val split: List<SplitRule> = defaultSplit(),
    val splitRun: SplitRun? = null,
    /** 용돈·추가 입금 나눠 담기 기록 */
    val stashes: List<Stash> = emptyList(),
    val budget: Long = 600_000,
    /** 한 달에 생활비에서 남기고 싶은 금액 (절약 목표) */
    val saveGoal: Long = 100_000,
    val budgetPaidMonths: Set<String> = emptySet(),
    val accounts: List<Account> = defaultAccounts(),
    /** 결제 알림 바로 분류하기: 오늘 들어온 알림 수 / 처리한 수 */
    val quickDay: Long = 0,
    val quickN: Int = 0,
    val quickOk: Int = 0,

    // 알람
    val alarms: List<Alarm> = emptyList(),

    // 날씨·설정
    val weather: Weather? = null,
    val settings: Settings = Settings(),

    /** 앱을 열었을 때 보여 줄 알림 문구 (하루가 넘어가며 생긴 보상 등) */
    val inbox: List<String> = emptyList(),
)

fun defaultWeekly(): Map<Cat, WeeklyQuest> = mapOf(
    Cat.WIL to WeeklyQuest("루틴 지키기 10회", 10),
    Cat.INT to WeeklyQuest("공부 4회", 4),
    Cat.STR to WeeklyQuest("운동 3회", 3),
    Cat.MND to WeeklyQuest("취미 3회", 3),
    Cat.VIT to WeeklyQuest("여가 1회", 1),
)

fun defaultSide(): List<SideQuest> = listOf(
    SideQuest(1, "결제 알림 오면 바로 분류", Period.DAILY, SideKind.XP, 15, true, SideAuto.PAY),
    SideQuest(2, "생활비 예산보다 덜 쓰기", Period.MONTHLY, SideKind.PCT, 10, true, SideAuto.BUDGET),
    SideQuest(3, "월급 들어오면 바로 나눠 담기", Period.MONTHLY, SideKind.XP, 30, true, SideAuto.SPLIT),
    SideQuest(4, "무지출 데이", Period.WEEKLY, SideKind.XP, 20, false, SideAuto.NO_SPEND),
)

fun defaultSplit(): List<SplitRule> = listOf(
    SplitRule("생활비", 600_000, "생활비 통장", 0xFFFFA940),
    SplitRule("주식", 200_000, "증권 계좌", 0xFF5AD8E6),
    SplitRule("저축", 600_000, "적금", 0xFF6FE0BD),
)

fun defaultAccounts(): List<Account> = listOf(
    Account("생활비 통장", "", 0),
    Account("증권 계좌", "", 0),
    Account("적금", "", 0),
)
