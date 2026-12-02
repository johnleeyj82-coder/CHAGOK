package com.zong.lifequest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zong.lifequest.domain.Account
import com.zong.lifequest.domain.Alarm
import com.zong.lifequest.domain.AppState
import com.zong.lifequest.domain.setSaved
import com.zong.lifequest.domain.clearCats
import com.zong.lifequest.domain.clearPays
import com.zong.lifequest.domain.wgReward
import com.zong.lifequest.domain.wgDone
import com.zong.lifequest.domain.weeklyGoals
import com.zong.lifequest.domain.editPay
import com.zong.lifequest.domain.addManualIncome
import com.zong.lifequest.domain.switchKind
import com.zong.lifequest.domain.PayAlert
import com.zong.lifequest.domain.questsOn
import com.zong.lifequest.domain.settle
import com.zong.lifequest.domain.toSettle
import com.zong.lifequest.domain.monthReport
import com.zong.lifequest.domain.difficultyTips
import com.zong.lifequest.domain.postpone
import com.zong.lifequest.domain.canPostpone
import com.zong.lifequest.domain.Payment
import com.zong.lifequest.domain.saveAccounts
import com.zong.lifequest.domain.makeTransfer
import com.zong.lifequest.domain.setPayAccount
import com.zong.lifequest.domain.Bal
import com.zong.lifequest.domain.Cat
import com.zong.lifequest.domain.LEDGER_COLORS
import com.zong.lifequest.domain.PayKind
import com.zong.lifequest.domain.Period
import com.zong.lifequest.domain.Quest
import com.zong.lifequest.domain.SideAuto
import com.zong.lifequest.domain.SideKind
import com.zong.lifequest.domain.SideQuest
import com.zong.lifequest.domain.SoundKind
import com.zong.lifequest.domain.WEEKDAYS
import com.zong.lifequest.domain.addManualPay
import com.zong.lifequest.domain.catCount
import com.zong.lifequest.domain.classify
import com.zong.lifequest.domain.deleteAlarm
import com.zong.lifequest.domain.deletePay
import com.zong.lifequest.domain.deleteQuest
import com.zong.lifequest.domain.deleteSide
import com.zong.lifequest.domain.estimateDays
import com.zong.lifequest.domain.fmtTime
import com.zong.lifequest.domain.hold
import com.zong.lifequest.domain.ignore
import com.zong.lifequest.domain.isDone
import com.zong.lifequest.domain.looksLikeSalary
import com.zong.lifequest.domain.questMeta
import com.zong.lifequest.domain.recordIncome
import com.zong.lifequest.domain.reward
import com.zong.lifequest.domain.saveSplitRules
import com.zong.lifequest.domain.setGoal
import com.zong.lifequest.domain.setWeekly
import com.zong.lifequest.domain.splitMove
import com.zong.lifequest.domain.startNewGoal
import com.zong.lifequest.domain.weekTarget
import com.zong.lifequest.domain.budgetBonus
import com.zong.lifequest.domain.toggleQuestActive
import com.zong.lifequest.domain.upsertAlarm
import com.zong.lifequest.domain.upsertQuest
import com.zong.lifequest.domain.upsertSide
import com.zong.lifequest.domain.weekDone
import com.zong.lifequest.domain.weekReward
import com.zong.lifequest.domain.weekReport
import com.zong.lifequest.domain.won
import com.zong.lifequest.domain.millisToDay
import com.zong.lifequest.domain.deleteStash
import com.zong.lifequest.domain.saveStash
import com.zong.lifequest.domain.StashPart
import com.zong.lifequest.domain.Stash
import com.zong.lifequest.domain.isFailed
import com.zong.lifequest.domain.canFail
import com.zong.lifequest.domain.failQuest
import com.zong.lifequest.domain.unfailQuest
import com.zong.lifequest.domain.wk
import com.zong.lifequest.domain.weekAnchor
import com.zong.lifequest.domain.weekRule
import com.zong.lifequest.domain.weekRangeText
import com.zong.lifequest.ui.theme.C
import com.zong.lifequest.ui.theme.HudFamily
import com.zong.lifequest.ui.theme.body
import com.zong.lifequest.ui.theme.col
import com.zong.lifequest.ui.theme.hud
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
private fun Title(text: String, sub: String? = null, subColor: Color = C.soft) {
    if (sub != null) Text(sub, style = body(13.sp, color = subColor))
    Text(text, style = body(22.sp, FontWeight.Bold, C.ink), modifier = Modifier.padding(bottom = 2.dp))
}

private fun md(day: Long): String = LocalDate.ofEpochDay(day).let { "${it.monthValue}/${it.dayOfMonth}" }

private fun ymd(day: Long): String = LocalDate.ofEpochDay(day).let { "${it.year}. ${it.monthValue}. ${it.dayOfMonth}." }

@Composable
fun SheetContent(ui: UiState, s: AppState, sh: Sheet) {
    Column {
        when (sh) {
            is Sheet.QuestEdit -> QuestEditSheet(ui, s, sh.id)
            is Sheet.QuestDetail -> QuestDetailSheet(ui, s, sh.id)
            is Sheet.Weekly -> WeeklySheet(ui, s, sh.cat)
            Sheet.Goal -> GoalSheet(ui, s)
            Sheet.NewGoal -> NewGoalSheet(ui, s)
            is Sheet.SideEdit -> SideSheet(ui, s, sh.id)
            is Sheet.Pay -> PaySheet(ui, s, sh.id, sh.fromNotice)
            is Sheet.Income -> IncomeSheet(ui, s, sh.id, sh.fromNotice)
            Sheet.Split -> SplitSheet(ui, s)
            Sheet.SplitRules -> SplitRulesSheet(ui, s)
            is Sheet.Stash -> StashSheet(ui, s, sh.id, sh.payId)
            Sheet.Weather -> WeatherSheet(ui, s)
            Sheet.Me -> MeSheet(ui, s)
            Sheet.Cats -> CatsSheet(ui, s)
            is Sheet.AlarmEdit -> AlarmSheet(ui, s, sh.id)
            Sheet.ManualPay -> ManualPaySheet(ui, s)
            Sheet.Accounts -> AccountsSheet(ui, s)
            Sheet.Credits -> CreditsSheet()
            is Sheet.Report -> ReportSheet(ui, s, sh.weekStart)
            Sheet.SaveGoal -> SaveGoalSheet(ui, s)
            is Sheet.MonthReport -> MonthReportSheet(ui, s, sh.monthStart)
            Sheet.Settle -> SettleSheet(ui, s)
            Sheet.LedgerReset -> LedgerResetSheet(ui, s)
            is Sheet.Spend -> SpendSheet(ui, s, sh.month, sh.offset)
        }
    }
}

// ───────────────────────── 퀘스트 ─────────────────────────

@Composable
private fun ColumnScope.QuestEditSheet(ui: UiState, s: AppState, id: Int) {
    val p = LocalPlatform.current
    val q0 = s.quests.firstOrNull { it.id == id }
    var st by remember(id) { mutableStateOf(q0 ?: Quest(0, "", Cat.INT, WEEKDAYS)) }
    var durText by remember(id) { mutableStateOf(q0?.durationMin?.takeIf { it > 0 }?.toString() ?: "") }
    Title(if (q0 != null) "퀘스트 수정" else "퀘스트 추가")

    FieldLabel("이름")
    Field(st.title, { st = st.copy(title = it) }, placeholder = "예: 토익 단어 50개")

    FieldLabel("분류")
    ChipRow {
        for (k in Cat.entries) Chip(k.label, st.cat == k, dot = k.col, sub = k.abbr) { st = st.copy(cat = k) }
    }

    FieldLabel("요일")
    DaysPicker(st.days) { st = st.copy(days = it) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            FieldLabel("시작 시간", optional = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                PickerBox(st.startMin?.let { fmtTime(it) } ?: "언제든", Modifier.weight(1f), placeholder = st.startMin == null) {
                    p.pickTime(st.startMin ?: (9 * 60)) { st = st.copy(startMin = it) }
                }
                if (st.startMin != null) {
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(34.dp).clip(CircleShape).background(C.pn2).press { st = st.copy(startMin = null) }, contentAlignment = Alignment.Center) {
                        Icon(Ic.close, "시간 지우기", tint = C.soft, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        Column(Modifier.weight(1f)) {
            FieldLabel("걸리는 시간(분)", optional = true)
            Field(durText, { durText = it; st = st.copy(durationMin = it.toIntOrNull()?.coerceIn(0, 600) ?: 0) }, placeholder = "-", number = true, enabled = !st.wake)
        }
    }

    FieldLabel("메모", optional = true)
    Field(st.memo, { st = st.copy(memo = it) }, placeholder = "예: 적어도 단어 30개까지는 하기")

    if (st.cat == Cat.WIL) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("기상 퀘스트", style = body(15.sp, color = C.ink))
                Text("기상 알람을 끄면 자동으로 완료돼요", style = body(12.5.sp, color = C.soft))
            }
            Toggle(st.wake) { st = st.copy(wake = !st.wake, durationMin = 0) }
        }
    }

    // 보상 미리보기 (편집 중인 내용 그대로)
    val preview = if (q0 != null) s.copy(quests = s.quests.map { if (it.id == id) st else it }) else s
    val r = preview.reward(st)
    val w = s.weekly[st.cat]
    Preview {
        Text(
            buildAnnotatedString {
                append("한 번 보상 ")
                withStyle(SpanStyle(fontFamily = HudFamily, fontWeight = FontWeight.Bold, color = if (r.boost) st.cat.col else C.gold)) { append("+${won(r.won)}") }
                append(" · ")
                withStyle(SpanStyle(fontFamily = HudFamily, fontWeight = FontWeight.Bold, color = C.cy)) { append("+${r.xp} EXP") }
                s.weeklyGoals().firstOrNull { st.id in it.questIds }?.let { g -> append(" · 주간 ${s.wgDone(g)}/${g.target}") }
            },
            style = body(13.5.sp, color = C.soft),
        )
        Text("같은 분류 퀘스트가 많으면 한 번 보상이 나눠져요", style = body(12.sp, color = C.faint), modifier = Modifier.padding(top = 4.dp))
    }

    Spacer(Modifier.height(16.dp))
    PressButton(if (q0 != null) "저장" else "추가하기", Modifier.fillMaxWidth(), big = true) {
        val fin = st.copy(title = st.title.trim().ifEmpty { "새 퀘스트" }, memo = st.memo.trim())
        ui.store.update { it.upsertQuest(fin) }
        p.haptic(Haptic.SUCCESS); p.sfx(Sfx.CREATE)
        ui.close(); ui.toast(if (q0 != null) "저장했어요" else "퀘스트를 추가했어요")
    }
    if (q0 != null) {
        Spacer(Modifier.height(12.dp))
        ListRow(if (q0.active) "잠시 쉬기" else "다시 켜기") {
            ui.store.update { it.toggleQuestActive(id) }
            ui.close(); ui.toast(if (q0.active) "쉬는 중으로 바꿨어요" else "다시 켰어요")
        }
        ListRow("삭제", danger = true) {
            ui.store.update { it.deleteQuest(id) }
            p.sfx(Sfx.REMOVE); ui.close(); ui.toast("삭제했어요")
        }
    }
}

@Composable
private fun ColumnScope.QuestDetailSheet(ui: UiState, s: AppState, id: Int) {
    val p = LocalPlatform.current
    val q = s.quests.firstOrNull { it.id == id } ?: return
    val r = s.reward(q)
    val w = s.weekly[q.cat]
    Title(q.title, "${q.cat.abbr} · ${q.cat.label}", q.cat.col)
    Text(questMeta(q), style = body(13.sp, color = C.soft))
    if (q.memo.isNotBlank()) Text(q.memo, style = body(13.sp, color = C.faint), modifier = Modifier.padding(top = 4.dp))
    Preview {
        Row { Text("기본 보상", style = body(13.5.sp, color = C.soft), modifier = Modifier.weight(1f)); Text("+${won(r.won0)}", style = hud(14.sp, FontWeight.SemiBold, C.ink)) }
        if (r.boost) Row(Modifier.padding(top = 6.dp)) {
            Text("${q.cat.abbr} 스탯 보너스", style = body(13.5.sp, color = q.cat.col), modifier = Modifier.weight(1f))
            Text("+${won(r.won - r.won0)} ▲", style = hud(14.sp, FontWeight.SemiBold, q.cat.col))
        }
        Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(1.dp).background(C.ln))
        Row { Text("보상", style = body(13.5.sp, color = C.soft), modifier = Modifier.weight(1f)); Text("+${won(r.won)} · +${r.xp} EXP", style = hud(14.sp, FontWeight.Bold, C.ink)) }
        Text("이 분류 몫 ${(r.share * 100).roundToInt()}%", style = body(12.sp, color = C.faint), modifier = Modifier.padding(top = 6.dp))
    }
    for (g in s.weeklyGoals().filter { id in it.questIds }) {
        val wd = s.wgDone(g)
        Preview {
            Row { Text(g.title, style = body(13.sp, color = C.ink), modifier = Modifier.weight(1f)); Text("$wd/${g.target}", style = hud(13.sp, FontWeight.Bold, C.ink)) }
            Spacer(Modifier.height(8.dp))
            HudBar(wd.toFloat() / g.target, q.cat.col, height = 7.dp)
        }
    }
    Spacer(Modifier.height(16.dp))
    val done = s.isDone(id)
    val today = s.questsOn(s.today).any { it.id == id }
    if (today) PressButton(if (done) "완료 취소" else "완료하기", Modifier.fillMaxWidth(), big = true, color = if (done) C.pn2 else C.amb, textColor = if (done) C.ink else C.onAmb) {
        ui.close()
        ui.clearQuest(id, p)
    } else Text("오늘은 이 퀘스트가 없는 날이에요", style = body(13.sp, color = C.soft))
    if (today && s.canPostpone(id)) {
        Spacer(Modifier.height(8.dp))
        GhostButton("내일로 미루기", Modifier.fillMaxWidth()) {
            ui.store.update { it.postpone(id) }
            p.haptic(Haptic.TICK)
            ui.close(); ui.toast("내일로 미뤘어요. 오늘 일정에서 빠져서 연속 달성은 지켜져요")
        }
        Text("하루 2개까지, 한 번 미룬 퀘스트는 다시 미룰 수 없어요", style = body(11.5.sp, color = C.faint), modifier = Modifier.padding(top = 4.dp))
    }
    if (today && s.isFailed(id)) {
        Spacer(Modifier.height(8.dp))
        GhostButton("실패 처리 취소", Modifier.fillMaxWidth()) {
            ui.store.update { it.unfailQuest(id) }
            p.haptic(Haptic.TICK)
            ui.close(); ui.toast("실패 처리를 취소했어요")
        }
    } else if (today && s.canFail(id)) {
        Spacer(Modifier.height(8.dp))
        GhostButton("오늘은 실패로 처리", Modifier.fillMaxWidth(), textColor = C.red) {
            ui.store.update { it.failQuest(id) }
            p.haptic(Haptic.TICK)
            ui.close(); ui.toast("실패로 기록했어요. 벌점은 없고, 나중에 해내면 완료를 눌러도 돼요")
        }
        Text("보상·벌점 없이 기록만 남아요. 오늘 다 깬 날로는 세지 않아서 연속 달성은 끊겨요(보호막은 적용). 연속을 지키려면 미루기를 써요", style = body(11.5.sp, color = C.faint), modifier = Modifier.padding(top = 4.dp))
    }
    Spacer(Modifier.height(12.dp))
    ListRow("퀘스트 수정") { ui.open(Sheet.QuestEdit(id)) }
}

@Composable
private fun ColumnScope.WeeklySheet(ui: UiState, s: AppState, k: Cat) {
    val w = s.weekly[k] ?: return
    var title by remember(k) { mutableStateOf(w.title) }
    var target by remember(k) { mutableIntStateOf(w.target) }
    var split by remember(k) { mutableStateOf(w.split) }
    val qs = s.quests.filter { it.cat == k && it.active }
    var each by remember(k) { mutableStateOf(qs.associate { it.id to (w.each[it.id] ?: it.days.size.coerceAtLeast(1)) }) }
    val n = s.catCount(k)
    Title("주간 퀘스트", "${k.abbr} · ${k.label}", k.col)
    FieldLabel("어떻게 셀까요?")
    ChipRow {
        Chip("한 번에 묶기", !split) { split = false }
        Chip("퀘스트마다 따로", split) { split = true }
    }
    Text(
        if (split) "일일 퀘스트마다 주간 목표가 따로 생겨요. 보상은 이 분류 주간 보상을 퀘스트의 요일 수만큼 나눠 가져요"
        else "이 분류 퀘스트(${qs.joinToString(", ") { it.title }})를 모두 합쳐서 세요",
        style = body(12.sp, color = C.faint), modifier = Modifier.padding(top = 4.dp),
    )
    if (!split) {
        FieldLabel("이름")
        Field(title, { title = it })
        FieldLabel("주 몇 회")
        ChipRow { for (v in 1..14) Chip("${v}회", target == v) { target = v } }
    } else {
        for (q in qs) {
            FieldLabel(q.title, trailing = "요일 ${q.days.size}개")
            ChipRow { for (v in 1..7) Chip("${v}회", each[q.id] == v) { each = each + (q.id to v) } }
        }
    }
    val preview = s.setWeekly(k, title, target, split, each)
    Preview {
        for (g in preview.weeklyGoals().filter { it.cat == k }) {
            Row {
                Text(g.title, style = body(13.5.sp, color = C.soft), modifier = Modifier.weight(1f))
                Text("+${won(preview.wgReward(g))}", style = hud(13.5.sp, FontWeight.Bold, C.gold))
            }
        }
        if (!split && target > n) Text("이 분류 퀘스트가 주 ${n}회뿐이에요", style = body(12.5.sp, color = C.red))
    }
    Spacer(Modifier.height(16.dp))
    PressButton("저장", Modifier.fillMaxWidth(), big = true) {
        ui.store.update { it.setWeekly(k, title.trim().ifEmpty { w.title }, target, split, each) }
        ui.close(); ui.toast("주간 퀘스트를 저장했어요")
    }
}

// ───────────────────────── 목표 ─────────────────────────

@Composable
private fun ColumnScope.GoalSheet(ui: UiState, s: AppState) {
    val p = LocalPlatform.current
    val g = s.goal
    var name by remember { mutableStateOf(g?.name ?: "") }
    var price by remember { mutableStateOf((g?.price ?: 100_000).toString()) }
    var saved by remember { mutableStateOf((g?.saved ?: 0).toString()) }
    var start by remember { mutableStateOf(g?.startDay ?: s.today) }
    var until by remember { mutableStateOf(g?.untilDay ?: (s.today + 44)) }
    Title("목표")
    FieldLabel("갖고 싶은 것")
    Field(name, { name = it }, placeholder = "예: 무선 이어폰")
    FieldLabel("가격(원)")
    Field(price, { price = it }, number = true)
    if (g != null) {
        FieldLabel("저금통에 모인 돈(원)", trailing = "잘못 들어간 돈은 여기서 고쳐요")
        Field(saved, { saved = it.filter { c -> c.isDigit() } }, number = true)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            FieldLabel("시작")
            PickerBox(ymd(start)) { p.pickDate(start) { start = it; if (until < it + 6) until = it + 6 } }
        }
        Column(Modifier.weight(1f)) {
            FieldLabel("목표일")
            PickerBox(ymd(until)) { p.pickDate(until) { until = maxOf(it, start + 6) } }
        }
    }

    val pr = price.toLongOrNull() ?: 0
    val d = maxOf(7, (until - start + 1).toInt())
    val base = Bal.K * pr / d
    Preview {
        Text(
            buildAnnotatedString {
                append("하루 보상 ")
                withStyle(SpanStyle(fontFamily = HudFamily, fontWeight = FontWeight.Bold, color = C.gold)) { append("${won(base.roundToInt().toLong())} → ${won((base * 2).roundToInt().toLong())}") }
                append(" (레벨이 오를수록)")
            },
            style = body(13.5.sp, color = C.soft),
        )
        Spacer(Modifier.height(6.dp))
        for ((rate, label) in listOf(0.92 to "거의 다", 0.8 to "80%", 0.65 to "3분의 2")) {
            Text(
                buildAnnotatedString {
                    append("$label 하면 ")
                    withStyle(SpanStyle(fontFamily = HudFamily, fontWeight = FontWeight.Bold, color = C.cy)) { append(md(start + estimateDays(d, rate) - 1)) }
                },
                style = body(13.sp, color = C.soft),
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    PressButton("저장", Modifier.fillMaxWidth(), big = true) {
        ui.store.update { it.setGoal(name.trim().ifEmpty { "새 목표" }, pr.coerceAtLeast(1000), start, until).let { st -> saved.toLongOrNull()?.let { v -> if (g != null && v != g.saved) st.setSaved(v) else st } ?: st } }
        p.haptic(Haptic.SUCCESS)
        ui.close(); ui.toast("목표를 정했어요")
    }
    if (g != null) {
        Spacer(Modifier.height(12.dp))
        ListRow("새 목표 시작") { ui.open(Sheet.NewGoal) }
    }
}

@Composable
private fun ColumnScope.NewGoalSheet(ui: UiState, s: AppState) {
    val p = LocalPlatform.current
    val g = s.goal
    val ok = g != null && g.saved >= g.price
    // 두 번 확인: 1단계에서 퀘스트를 남길지 고르고, 2단계에서 한 번 더 확인
    var step by remember { mutableIntStateOf(1) }
    var resetQuests by remember { mutableStateOf(false) }
    Title(if (ok) "목표 달성!" else "새 목표 시작")
    if (step == 1) {
        if (ok && g != null) Text("${g.name}을(를) 살 수 있어요. 산 다음 기록하면 트로피 선반에 올라가요.", style = body(14.sp, color = C.soft))
        Preview {
            Text("처음으로 돌아가는 것: 레벨, 스탯, 스킬, 연속 달성, 잔디", style = body(13.5.sp, color = C.soft))
            Spacer(Modifier.height(4.dp))
            Text("그대로 가는 것: 가계부(결제, 분류, 계좌, 월급 나누기), 알람, 서브 퀘스트", style = body(13.5.sp, color = C.soft))
            Spacer(Modifier.height(4.dp))
            Text("모은 돈은 " + if (ok) "물건값을 뺀 나머지가 이어져요." else "그대로 이어져요.", style = body(13.5.sp, color = C.soft))
        }
        FieldLabel("퀘스트는 어떻게 할까요?")
        ChipRow {
            Chip("지금 퀘스트 그대로", !resetQuests) { resetQuests = false }
            Chip("퀘스트도 비우기", resetQuests) { resetQuests = true }
        }
        Spacer(Modifier.height(16.dp))
        PressButton("다음", Modifier.fillMaxWidth(), big = true) { step = 2; p.haptic(Haptic.TICK) }
    } else {
        Preview {
            Text(
                "정말 새로 시작할까요? 되돌릴 수 없어요.\n" +
                    (if (resetQuests) "퀘스트 ${s.quests.size}개와 주간 퀘스트도 지워져요." else "퀘스트 ${s.quests.size}개는 그대로 남아요."),
                style = body(14.sp, FontWeight.Bold, C.ink),
            )
        }
        Spacer(Modifier.height(16.dp))
        PressButton(if (ok) "구매 기록하고 새로 시작" else "새로 시작하기", Modifier.fillMaxWidth(), big = true, color = if (ok) C.gold else C.amb, shadow = if (ok) C.goldD else C.ambD) {
            ui.store.update { it.startNewGoal(ok, it.today, resetQuests) }
            p.haptic(Haptic.LEVEL); p.sfx(if (ok) Sfx.VICTORY else Sfx.TAP)
            if (ok) ui.fx.banner = "TROPHY" to "${g?.name} 트로피를 얻었어요"
            ui.open(Sheet.Goal)
        }
        Spacer(Modifier.height(8.dp))
        GhostButton("돌아가기", Modifier.fillMaxWidth()) { step = 1 }
    }
}

@Composable
private fun ColumnScope.SaveGoalSheet(ui: UiState, s: AppState) {
    val p = LocalPlatform.current
    var budget by remember { mutableStateOf(s.budget.toString()) }
    var tgt by remember { mutableStateOf(s.saveGoal.toString()) }
    Title("생활비와 남길 돈")
    FieldLabel("한 달 생활비(원)")
    Field(budget, { budget = it }, number = true)
    FieldLabel("그중 남길 돈(원)")
    Field(tgt, { tgt = it }, number = true)
    val b = budget.toLongOrNull() ?: 0
    val t = tgt.toLongOrNull()?.coerceAtLeast(1) ?: 1
    val preview = s.copy(budget = b, saveGoal = t)
    val cap = (b - t).coerceAtLeast(0)
    Preview {
        Text("이번 달은 ${won(cap)} 안에서 쓰기", style = body(15.sp, FontWeight.Bold, C.ink))
        Text("하루 약 ${won(cap / 30)} · 가계부에서 오늘까지 적정 지출과 이 속도면 월말에 얼마 남는지 보여줘요", style = body(13.sp, color = C.soft), modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.height(10.dp))
        Text("월말에 남은 생활비는 절약 보너스로 저금통에 들어가요. 남길 돈에 가까울수록 더 후하게 쳐줘요.", style = body(13.sp, color = C.soft))
        Spacer(Modifier.height(8.dp))
        for (k in listOf(0.5, 1.0, 1.5)) {
            val left = (t * k).toLong()
            Row {
                Text("${won(left)} 남기면", style = body(13.sp, color = C.soft), modifier = Modifier.weight(1f))
                Text("+${won(preview.budgetBonus(left))}", style = hud(13.sp, FontWeight.Bold, C.gold))
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    PressButton("저장", Modifier.fillMaxWidth(), big = true) {
        ui.store.update { it.copy(budget = b.coerceAtLeast(0), saveGoal = t) }
        p.haptic(Haptic.SUCCESS)
        ui.close(); ui.toast("저장했어요")
    }
}

// ───────────────────────── 서브 퀘스트 ─────────────────────────

@Composable
private fun ColumnScope.SideSheet(ui: UiState, s: AppState, id: Int) {
    val x0 = s.side.firstOrNull { it.id == id }
    var st by remember(id) { mutableStateOf(x0 ?: SideQuest(0, "", Period.DAILY, SideKind.XP, 15)) }
    var v by remember(id) { mutableStateOf(st.value.toString()) }
    Title(if (x0 != null) "서브퀘스트 수정" else "서브퀘스트 추가")
    FieldLabel("조건")
    Field(st.title, { st = st.copy(title = it) }, placeholder = "예: 배달 음식 안 시키기", enabled = x0?.auto == null)
    if (x0?.auto != null) Text("앱이 자동으로 확인하는 서브퀘스트라 이름은 고정이에요", style = body(12.sp, color = C.faint), modifier = Modifier.padding(top = 4.dp))
    FieldLabel("주기")
    ChipRow { for (pd in Period.entries) Chip(pd.label, st.period == pd) { if (x0?.auto == null) st = st.copy(period = pd) } }
    FieldLabel("보상")
    ChipRow {
        Chip("EXP", st.kind == SideKind.XP) { st = st.copy(kind = SideKind.XP) }
        Chip("돈", st.kind == SideKind.WON) { st = st.copy(kind = SideKind.WON) }
        if (st.auto == SideAuto.BUDGET) Chip("남은 생활비 %", st.kind == SideKind.PCT) { st = st.copy(kind = SideKind.PCT) }
    }
    FieldLabel(when (st.kind) { SideKind.XP -> "EXP"; SideKind.WON -> "금액(원)"; SideKind.PCT -> "퍼센트(%)" })
    Field(v, { v = it; st = st.copy(value = it.toIntOrNull() ?: 0) }, number = true)
    if (st.kind == SideKind.PCT) Text("절약 보너스는 목표 금액의 5%를 넘지 않아요", style = body(12.sp, color = C.faint), modifier = Modifier.padding(top = 4.dp))
    Spacer(Modifier.height(16.dp))
    PressButton(if (x0 != null) "저장" else "추가하기", Modifier.fillMaxWidth(), big = true) {
        ui.store.update { it.upsertSide(st.copy(title = st.title.trim().ifEmpty { "새 서브퀘스트" })) }
        ui.close(); ui.toast("저장했어요")
    }
    if (x0 != null && x0.auto == null) {
        Spacer(Modifier.height(12.dp))
        ListRow("삭제", danger = true) { ui.store.update { it.deleteSide(id) }; ui.close(); ui.toast("삭제했어요") }
    }
}

// ───────────────────────── 가계부 ─────────────────────────

@Composable
private fun ColumnScope.PaySheet(ui: UiState, s: AppState, id: Long, fromNotice: Boolean) {
    val p = LocalPlatform.current
    val pay = s.pays.firstOrNull { it.id == id }
    if (pay == null) { Title("이미 처리된 결제예요"); return }
    var sel by remember(id) { mutableStateOf(pay.category) }
    var adding by remember(id) { mutableStateOf(s.cats.isEmpty()) }
    var nm by remember(id) { mutableStateOf("") }
    var col by remember(id) { mutableStateOf(LEDGER_COLORS[s.cats.size % LEDGER_COLORS.size]) }
    Title(pay.merchant, "${pay.source} · ${payTime(pay.timeMillis)}")
    Text(won(pay.amount), style = hud(26.sp, FontWeight.Bold, if (pay.kind == PayKind.TRANSFER) C.cy else C.ink))
    if (pay.kind == PayKind.TRANSFER) {
        Preview { Text("내 계좌끼리 옮긴 돈이에요: ${pay.account} → ${pay.toAccount}. 지출 통계에는 들어가지 않아요.", style = body(13.5.sp, color = C.soft)) }
        EditPayBox(ui, pay)
        Spacer(Modifier.height(12.dp))
        ListRow("이 기록 지우기", danger = true) { ui.store.update { it.deletePay(id) }; ui.close(); ui.toast("지웠어요") }
        return
    }
    EditPayBox(ui, pay)
    KindSwitch(ui, pay, fromNotice)
    AccountBlock(ui, s, pay, fromNotice)
    Spacer(Modifier.height(10.dp))
    if (s.cats.isNotEmpty()) {
        ChipRow {
            for (c in s.cats) Chip(c.name, sel == c.name && !adding, dot = Color(c.color)) { sel = c.name; adding = false }
            Chip("+ 새 분류", adding) { adding = true; sel = null }
        }
    }
    if (adding) {
        FieldLabel("새 분류 이름")
        Field(nm, { nm = it }, placeholder = "예: 카페, 점심, 데이트")
        Spacer(Modifier.height(8.dp))
        ChipRow {
            for (c in LEDGER_COLORS) {
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(if (col == c) C.amb else C.pn2).press { col = c },
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.size(16.dp).clip(CircleShape).background(Color(c))) }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    val acctOk = s.accounts.isEmpty() || pay.acctSure
    if (!acctOk) Text("나간 계좌를 먼저 골라 주세요", style = body(12.5.sp, FontWeight.Bold, C.red), modifier = Modifier.padding(bottom = 6.dp))
    PressButton("기록", Modifier.fillMaxWidth(), big = true, enabled = acctOk && ((sel != null && !adding) || (adding && nm.isNotBlank()))) {
        val cat = if (adding) nm.trim() else sel ?: return@PressButton
        ui.store.update { it.classify(id, cat, if (adding) col else null, fromNotice) }
        p.haptic(Haptic.TICK); p.sfx(Sfx.TAP)
        ui.close(); ui.toast("$cat(으)로 기록했어요. 다음부터 ${pay.merchant}은(는) 자동으로 적어요")
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GhostButton("보류", Modifier.weight(1f)) { ui.store.update { it.hold(id) }; ui.close(); ui.toast("보류했어요. 분류가 필요해요 목록에 남아요") }
        GhostButton("무시", Modifier.weight(1f)) { ui.store.update { it.ignore(id, fromNotice) }; ui.close(); ui.toast("무시했어요. 지출에서도 뺐어요") }
    }
    if (pay.category != null) {
        Spacer(Modifier.height(12.dp))
        ListRow("이 기록 지우기", danger = true) { ui.store.update { it.deletePay(id) }; ui.close(); ui.toast("지웠어요") }
    }
}

/** 거래 이름·금액 고치기 (접어 두었다가 펼쳐서 고친다) */
@Composable
private fun ColumnScope.EditPayBox(ui: UiState, pay: Payment) {
    var open by remember(pay.id) { mutableStateOf(false) }
    var name by remember(pay.id) { mutableStateOf(pay.merchant) }
    var amt by remember(pay.id) { mutableStateOf(pay.amount.toString()) }
    if (!open) {
        Text("이름·금액 고치기 ›", style = body(13.sp, FontWeight.Bold, C.cy), modifier = Modifier.padding(vertical = 6.dp).press { open = true })
        return
    }
    FieldLabel("거래 이름")
    Field(name, { name = it })
    FieldLabel("금액(원)")
    Field(amt, { amt = it.filter { c -> c.isDigit() } }, number = true)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GhostButton("취소", Modifier.weight(1f)) { open = false; name = pay.merchant; amt = pay.amount.toString() }
        PressButton("고치기", Modifier.weight(1f), enabled = (amt.toLongOrNull() ?: 0) > 0 && name.isNotBlank()) {
            ui.store.update { it.editPay(pay.id, name, amt.toLong()) }
            open = false; ui.toast("고쳤어요")
        }
    }
    Spacer(Modifier.height(8.dp))
}

/** 지출 ↔ 수입 바꾸기 (알림이 반대로 읽혔을 때) */
@Composable
private fun KindSwitch(ui: UiState, pay: Payment, fromNotice: Boolean) {
    val spend = pay.kind == PayKind.SPEND
    ChipRow {
        Chip("지출", spend) { if (!spend) { ui.store.update { it.switchKind(pay.id) }; ui.open(Sheet.Pay(pay.id, fromNotice)) } }
        Chip("수입", !spend) { if (spend) { ui.store.update { it.switchKind(pay.id) }; ui.open(Sheet.Income(pay.id, fromNotice)) } }
    }
    Spacer(Modifier.height(6.dp))
}

/** 어느 계좌에서 빠졌는지(들어왔는지) 고르고, 내 계좌끼리 옮긴 돈이면 이체로 바꾼다 */
@Composable
private fun ColumnScope.AccountBlock(ui: UiState, s: AppState, pay: Payment, fromNotice: Boolean) {
    if (s.accounts.isEmpty()) return
    val income = pay.kind == PayKind.INCOME
    var moving by remember(pay.id) { mutableStateOf(false) }
    FieldLabel(if (income) "들어온 계좌" else "나간 계좌")
    ChipRow {
        for (a in s.accounts) Chip(a.name, pay.acctSure && pay.account == a.name) { ui.store.update { it.setPayAccount(pay.id, a.name) } }
    }
    if (pay.balanceAfter != null) Text("알림 속 잔액 ${won(pay.balanceAfter)}", style = body(12.sp, color = C.aq), modifier = Modifier.padding(top = 6.dp))
    Spacer(Modifier.height(8.dp))
    if (!moving) {
        GhostButton(if (income) "내 다른 계좌에서 옮긴 돈이에요" else "내 다른 계좌로 옮긴 돈이에요", Modifier.fillMaxWidth()) { moving = true }
    } else {
        FieldLabel(if (income) "어느 계좌에서 왔나요" else "어느 계좌로 갔나요")
        ChipRow {
            for (a in s.accounts.filter { it.name != pay.account }) Chip(a.name, false) {
                val mine = pay.account?.takeIf { pay.acctSure } ?: run { ui.toast(if (income) "들어온 계좌를 먼저 골라 주세요" else "나간 계좌를 먼저 골라 주세요"); return@Chip }
                val (from, to) = if (income) a.name to mine else mine to a.name
                ui.store.update { it.makeTransfer(pay.id, from, to, fromNotice) }
                ui.close(); ui.toast("이체로 기록했어요: $from → $to")
            }
        }
    }
}

@Composable
private fun ColumnScope.IncomeSheet(ui: UiState, s: AppState, id: Long, fromNotice: Boolean) {
    val pay = s.pays.firstOrNull { it.id == id }
    if (pay == null) { Title("이미 처리된 입금이에요"); return }
    val salary = s.looksLikeSalary(pay)
    Title("${won(pay.amount)} 들어왔어요", "${pay.source} · 입금 · ${payTime(pay.timeMillis)}")
    Text(pay.merchant, style = body(14.sp, color = C.soft))
    EditPayBox(ui, pay)
    KindSwitch(ui, pay, fromNotice)
    AccountBlock(ui, s, pay, fromNotice)
    if (salary) Preview { Text("월급으로 보여요. 기록하면 생활비·주식·저축으로 나눠 담기를 시작해요.", style = body(13.5.sp, color = C.soft)) }
    Spacer(Modifier.height(16.dp))
    val acctOk = s.accounts.isEmpty() || pay.acctSure
    if (!acctOk) Text("들어온 계좌를 먼저 골라 주세요", style = body(12.5.sp, FontWeight.Bold, C.red), modifier = Modifier.padding(bottom = 6.dp))
    PressButton(if (salary) "기록하고 나눠 담기" else "기록", Modifier.fillMaxWidth(), big = true, enabled = acctOk) {
        ui.store.update { it.recordIncome(id, fromNotice) }
        if (salary) ui.open(Sheet.Split) else { ui.close(); ui.toast("입금으로 기록했어요") }
    }
    if (!salary) {
        Spacer(Modifier.height(8.dp))
        GhostButton("기록하고 어디에 얼마 넣었는지 적기", Modifier.fillMaxWidth(), color = C.pn2, textColor = C.aq) {
            if (!acctOk) { ui.toast("들어온 계좌를 먼저 골라 주세요"); return@GhostButton }
            ui.store.update { it.recordIncome(id, fromNotice) }
            ui.open(Sheet.Stash(0, id))
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GhostButton("보류", Modifier.weight(1f)) { ui.store.update { it.hold(id) }; ui.close(); ui.toast("보류했어요") }
        GhostButton("무시", Modifier.weight(1f)) { ui.store.update { it.ignore(id, fromNotice) }; ui.close(); ui.toast("무시했어요") }
    }
    if (pay.category != null) {
        Spacer(Modifier.height(12.dp))
        ListRow("이 기록 지우기", danger = true) { ui.store.update { it.deletePay(id) }; ui.close(); ui.toast("지웠어요") }
    }
}

@Composable
private fun ColumnScope.SplitSheet(ui: UiState, s: AppState) {
    val p = LocalPlatform.current
    val run = s.splitRun
    if (run == null) { Title("나눠 담을 월급이 없어요"); return }
    Title("월급 ${won(run.amount)}", "은행 앱에서 옮긴 다음 하나씩 눌러요")
    Spacer(Modifier.height(10.dp))
    s.split.forEachIndexed { i, r ->
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(Color(r.color)))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("${r.name}  ${won(r.amount)}", style = body(15.sp, FontWeight.Bold, C.ink))
                Text(r.account, style = body(12.sp, color = C.soft))
            }
            if (run.done.getOrNull(i) == true) Text("옮김 ✓", style = body(13.sp, FontWeight.Bold, C.aq))
            else GhostButton("옮겼어요") {
                val ups = ui.store.updateWith { it.splitMove(i) }
                p.haptic(Haptic.TICK); p.sfx(Sfx.COIN)
                if (ups >= 0) {
                    p.haptic(Haptic.SUCCESS)
                    ui.close()
                    ui.fx.banner = "SPLIT CLEAR" to "월급 나눠 담기 완료"
                    if (ups > 0) ui.fx.levelUp = ui.store.value.lv
                }
            }
        }
    }
    Text("생활비로 옮긴 금액이 이번 달 예산이 돼요", style = body(12.sp, color = C.faint), modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun ColumnScope.SplitRulesSheet(ui: UiState, s: AppState) {
    var inc by remember { mutableStateOf(s.income.toString()) }
    var rows by remember { mutableStateOf(s.split) }
    Title("월급 나눠 담기 규칙")
    FieldLabel("한 달 들어오는 돈(원)")
    Field(inc, { inc = it }, number = true)
    rows.forEachIndexed { i, r ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                FieldLabel(r.name)
                Field(r.amount.toString(), { v -> rows = rows.mapIndexed { j, x -> if (j == i) x.copy(amount = v.toLongOrNull() ?: 0) else x } }, number = true)
            }
            Column(Modifier.weight(1f)) {
                FieldLabel("계좌")
                Field(r.account, { v -> rows = rows.mapIndexed { j, x -> if (j == i) x.copy(account = v) else x } })
            }
        }
    }
    val total = rows.sumOf { it.amount }
    val income = inc.toLongOrNull() ?: 0
    Preview {
        Text(
            when {
                total == income -> "딱 맞게 나눴어요"
                total < income -> "${won(income - total)}이 남아요"
                else -> "${won(total - income)} 넘쳐요"
            },
            style = body(13.5.sp, color = if (total > income) C.red else C.soft),
        )
    }
    Spacer(Modifier.height(16.dp))
    PressButton("저장", Modifier.fillMaxWidth(), big = true) {
        ui.store.update { it.saveSplitRules(income, rows.map { r -> r.copy(account = r.account.trim().ifEmpty { r.name }) }) }
        ui.close(); ui.toast("규칙을 저장했어요")
    }
}

@Composable
private fun ColumnScope.ManualPaySheet(ui: UiState, s: AppState) {
    var income by remember { mutableStateOf(false) }
    var m by remember { mutableStateOf("") }
    var a by remember { mutableStateOf("") }
    var sel by remember { mutableStateOf<String?>(null) }
    var acct by remember { mutableStateOf(s.split.firstOrNull()?.account?.takeIf { n -> s.accounts.any { it.name == n } }) }
    Title("직접 적기", "알림이 안 오는 돈(현금 등)")
    ChipRow {
        Chip("지출", !income) { income = false }
        Chip("수입", income) { income = true }
    }
    FieldLabel(if (income) "누구에게서·어디서" else "어디서")
    Field(m, { m = it }, placeholder = if (income) "예: 용돈, 중고 판매" else "예: 시장 떡볶이")
    FieldLabel("금액(원)")
    Field(a, { a = it }, number = true)
    if (s.accounts.isNotEmpty()) {
        FieldLabel(if (income) "들어온 계좌" else "나간 계좌")
        ChipRow { for (x in s.accounts) Chip(x.name, acct == x.name) { acct = x.name } }
    }
    if (!income && s.cats.isNotEmpty()) {
        FieldLabel("분류", optional = true)
        ChipRow { for (c in s.cats) Chip(c.name, sel == c.name, dot = Color(c.color)) { sel = if (sel == c.name) null else c.name } }
    }
    Spacer(Modifier.height(16.dp))
    PressButton("기록", Modifier.fillMaxWidth(), big = true, enabled = (a.toLongOrNull() ?: 0) > 0 && (s.accounts.isEmpty() || acct != null)) {
        val now = System.currentTimeMillis()
        ui.store.update { if (income) it.addManualIncome(m.trim(), a.toLong(), now, acct) else it.addManualPay(m.trim(), a.toLong(), sel, now, acct) }
        ui.close(); ui.toast("기록했어요")
    }
}

@Composable
private fun ColumnScope.AccountsSheet(ui: UiState, s: AppState) {
    var rows by remember { mutableStateOf(s.accounts) }
    Title("계좌 잔액", "은행 앱과 맞춰 직접 고쳐요")
    rows.forEachIndexed { i, r ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                FieldLabel("이름")
                Field(r.name, { v -> rows = rows.mapIndexed { j, x -> if (j == i) x.copy(name = v) else x } })
            }
            Column(Modifier.weight(1f)) {
                FieldLabel("잔액(원)")
                Field(r.balance.toString(), { v -> rows = rows.mapIndexed { j, x -> if (j == i) x.copy(balance = v.toLongOrNull() ?: 0) else x } }, number = true)
            }
        }
        FieldLabel("알림에서 알아볼 단어", optional = true)
        Field(
            r.hints.joinToString(", "),
            { v -> rows = rows.mapIndexed { j, x -> if (j == i) x.copy(hints = v.split(",").map { h -> h.trim() }.filter { h -> h.isNotEmpty() }) else x } },
            placeholder = "예: 우리 1234, 토스",
        )
        r.syncedAt?.let { Text("알림 속 잔액으로 맞춤 · ${payTime(it)}", style = body(11.5.sp, color = C.aq), modifier = Modifier.padding(top = 4.dp)) }
        Spacer(Modifier.height(10.dp))
    }
    Text("결제·입금 알림에 이 단어가 들어 있으면 그 계좌로 기록하고, 알림에 잔액이 찍혀 있으면 잔액도 맞춰요. 결제 화면에서 계좌를 한 번 고르면 단어가 자동으로 추가돼요.", style = body(12.sp, color = C.faint))
    Spacer(Modifier.height(10.dp))
    Spacer(Modifier.height(10.dp))
    GhostButton("+ 계좌 추가", Modifier.fillMaxWidth()) { rows = rows + Account("새 계좌", "", 0) }
    Spacer(Modifier.height(16.dp))
    PressButton("저장", Modifier.fillMaxWidth(), big = true) {
        val before = s.accounts
        ui.store.update { it.saveAccounts(before, rows) }
        ui.close(); ui.toast("저장했어요")
    }
}

@Composable
private fun ColumnScope.CatsSheet(ui: UiState, s: AppState) {
    var confirm by remember { mutableStateOf(false) }
    Title("가계부 분류", "처음엔 비어 있어요. 결제를 분류하면서 만들어요")
    Spacer(Modifier.height(10.dp))
    if (s.cats.isEmpty()) Text("아직 없어요", style = body(13.sp, color = C.soft))
    ChipRow { for (c in s.cats) Chip(c.name, false, dot = Color(c.color)) {} }
    Text("기억한 가게 ${s.memory.size}곳", style = body(13.sp, color = C.soft), modifier = Modifier.padding(top = 14.dp))
    Spacer(Modifier.height(16.dp))
    PressButton(if (confirm) "정말 지울까요? 한 번 더 누르면 지워요" else "분류 모두 지우기", Modifier.fillMaxWidth(), color = if (confirm) C.red else C.pn2, shadow = C.bg, textColor = if (confirm) Color.White else C.ink) {
        if (!confirm) { confirm = true; return@PressButton }
        ui.store.update { st -> st.copy(cats = emptyList(), memory = emptyMap(), pays = st.pays.map { if (it.kind == PayKind.SPEND) it.copy(category = null, auto = false) else it }) }
        ui.close(); ui.toast("분류를 비웠어요")
    }
}

// ───────────────────────── 날씨·내 정보 ─────────────────────────

@Composable
private fun ColumnScope.WeatherSheet(ui: UiState, s: AppState) {
    val p = LocalPlatform.current
    val w = s.weather
    Title("오늘 날씨" + (w?.place?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""))
    if (w == null) {
        Text("위치 권한을 허용하면 최저·최고 기온과 비 확률을 보여 드려요.", style = body(14.sp, color = C.soft))
        Spacer(Modifier.height(14.dp))
        PressButton("위치 허용하고 불러오기", Modifier.fillMaxWidth()) { p.requestLocation() }
        return
    }
    Text("최저 ${w.lo}° · 최고 ${w.hi}° · 비 ${w.rain}%", style = body(14.sp, color = C.soft))
    if (w.rain >= 50) Text("우산 챙기기", style = body(14.sp, FontWeight.Bold, C.cy), modifier = Modifier.padding(top = 4.dp))
    Spacer(Modifier.height(14.dp))
    w.hours.chunked(6).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
            row.forEach { h ->
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(C.pn2).padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(h.label, style = body(12.sp, color = C.soft))
                    Text("${h.temp}°", style = hud(16.sp, FontWeight.Bold, C.ink))
                    Text("${h.rain}%", style = body(11.5.sp, color = C.cy))
                }
            }
            repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    Text("Open-Meteo 날씨 · 대략적인 위치만 써요", style = body(11.5.sp, color = C.faint), modifier = Modifier.padding(top = 8.dp))
    Spacer(Modifier.height(10.dp))
    GhostButton("새로 고침", Modifier.fillMaxWidth()) { p.refreshWeather(true) }
}

@Composable
private fun ColumnScope.MeSheet(ui: UiState, s: AppState) {
    val p = LocalPlatform.current
    @Suppress("UNUSED_VARIABLE") val tick = ui.resumeTick
    val h = p.health()
    var resetConfirm by remember { mutableStateOf(false) }
    Title("내 정보")
    Text("LV ${s.lv} · ${s.streak}일 연속", style = body(13.sp, color = C.soft))

    Text("목표", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
    val g = s.goal
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.pn2).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(g?.name ?: "아직 없어요", style = body(15.sp, FontWeight.Bold, C.ink))
            if (g != null) Text("${won(g.saved)} / ${won(g.price)} · D-${(g.untilDay - s.today).coerceAtLeast(0)}", style = body(13.sp, color = C.soft))
        }
        GhostButton("변경", color = C.pn) { ui.open(Sheet.Goal) }
    }
    ListRow("새 목표 시작") { ui.open(Sheet.NewGoal) }

    Text("지금까지 산 것", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
    if (s.trophies.isEmpty()) Text("목표를 이루면 여기에 트로피가 쌓여요", style = body(13.sp, color = C.faint))
    s.trophies.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            row.forEach { t ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(C.pn2).padding(12.dp)) {
                    Text(t.name, style = hud(14.sp, FontWeight.Bold, C.gold), maxLines = 1)
                    Text(won(t.price), style = body(12.sp, color = C.ink))
                    Text(LocalDate.ofEpochDay(t.day).let { "${it.year % 100}년 ${it.monthValue}월" }, style = body(12.sp, color = C.soft))
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }

    Text("보상", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(top = 18.dp, bottom = 4.dp))
    ListRow("생활비 · 남길 돈", "${s.budget / 10_000}만 중 ${s.saveGoal / 10_000}만") { ui.open(Sheet.SaveGoal) }
    ListRow("월급 나눠 담기 규칙", s.split.joinToString(" · ") { "${it.amount / 10_000}" }) { ui.open(Sheet.SplitRules) }

    Text("연결", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(top = 18.dp, bottom = 4.dp))
    ListRow("결제·입금 알림 읽기", if (h.notifListener) "켜짐" else "꺼짐") { p.openNotifListenerSettings() }
    FieldLabel("결제·입금이 오면")
    ChipRow {
        for ((k, label) in listOf(PayAlert.POPUP to "팝업 알림", PayAlert.FULL to "전체 화면", PayAlert.OFF to "알리지 않기")) {
            Chip(label, s.settings.payAlert == k) { ui.store.update { it.copy(settings = it.settings.copy(payAlert = k)) } }
        }
    }
    Text(
        when (s.settings.payAlert) {
            PayAlert.POPUP -> "알림창에 무시 · 보류 · 기록 버튼이 떠요"
            PayAlert.FULL -> "알람처럼 차곡이 전체 화면으로 켜지고, 기록하면 쓰던 앱으로 돌아가요"
            PayAlert.OFF -> "알림 없이 가계부의 '분류가 필요해요'에 쌓여요"
        },
        style = body(12.sp, color = C.faint), modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
    )
    if (s.settings.payAlert == PayAlert.FULL) {
        ListRow("다른 앱 위에 표시", if (h.overlay) "켜짐" else "꺼짐 · 눌러서 켜기") { p.openOverlaySettings() }
        ListRow("전체 화면으로 띄우기", if (h.fullScreen) "켜짐" else "꺼짐 · 눌러서 켜기") { p.openFullScreenSettings() }
    }
    ListRow("날씨 위치", if (h.location) "켜짐" else "꺼짐") { p.requestLocation() }

    Text("앱", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(top = 18.dp, bottom = 4.dp))
    SettingToggle("효과음", "기본은 꺼짐. 화면 연출과 진동이 중심이에요", s.settings.sfx) { ui.store.update { it.copy(settings = it.settings.copy(sfx = !it.settings.sfx)) }; p.sfx(Sfx.TAP) }
    SettingToggle("진동", "완료할 때 짧게 한 번", s.settings.haptics) { ui.store.update { it.copy(settings = it.settings.copy(haptics = !it.settings.haptics)) } }
    SettingToggle("퀘스트 시작 알림", "시작 10분 전에 알려 줘요", s.settings.questReminder) {
        ui.store.update { it.copy(settings = it.settings.copy(questReminder = !it.settings.questReminder)) }
        p.rescheduleAlarms()
    }
    ListRow("이번 주 리포트") { ui.open(Sheet.Report(s.wk())) }
    ListRow("지난주 리포트") { ui.open(Sheet.Report(s.wk() - 7)) }
    ListRow("이번 달 리포트") { ui.open(Sheet.MonthReport(LocalDate.ofEpochDay(s.today).withDayOfMonth(1).toEpochDay())) }
    ListRow("지난달 리포트") { ui.open(Sheet.MonthReport(LocalDate.ofEpochDay(s.today).withDayOfMonth(1).minusMonths(1).toEpochDay())) }
    ListRow("저금통 정산", "매달 ${s.settleDay}일 · ${won(s.toSettle())}") { ui.open(Sheet.Settle) }
    ListRow("자동 백업 (구글 드라이브)", "폰 설정에서 켜기") { p.toast("설정 → 계정 및 백업 → Google 드라이브 백업을 켜면 차곡 데이터도 함께 백업돼요") }
    ListRow("백업 파일로 내보내기") { p.exportBackup() }
    ListRow("백업 파일 불러오기") { p.importBackup() }
    ListRow("만든 사람·출처") { ui.open(Sheet.Credits) }
    ListRow(if (resetConfirm) "한 번 더 누르면 모두 지워요" else "전체 초기화", danger = true) {
        if (!resetConfirm) { resetConfirm = true; return@ListRow }
        ui.store.reset(); p.rescheduleAlarms(); ui.close(); ui.toast("처음 상태로 돌렸어요")
    }
}

@Composable
private fun SettingToggle(title: String, sub: String, on: Boolean, onClick: () -> Unit) {
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.ln))
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = body(15.sp, color = C.ink))
                Text(sub, style = body(12.5.sp, color = C.soft))
            }
            Toggle(on, onClick)
        }
    }
}

@Composable
private fun ColumnScope.CreditsSheet() {
    Title("만든 사람·출처")
    Text(
        "차곡 CHAGOK · 나 혼자 쓰는 자기관리 앱\n\n" +
            "글꼴: Chakra Petch (Copyright 2018 The Chakra Petch Project Authors, SIL Open Font License 1.1)\n\n" +
            "효과음: Oculus Audio Pack 01 (Meta, CC BY 4.0)\n\n" +
            "날씨: Open-Meteo.com (CC BY 4.0)",
        style = body(13.5.sp, color = C.soft),
    )
}

// ───────────────────────── 알람 ─────────────────────────

@Composable
private fun ColumnScope.AlarmSheet(ui: UiState, s: AppState, id: Int) {
    val p = LocalPlatform.current
    val a0 = s.alarms.firstOrNull { it.id == id }
    var st by remember(id) { mutableStateOf(a0 ?: Alarm(0, 7, 30, WEEKDAYS, "알람")) }
    var confirmDel by remember(id) { mutableStateOf(false) }
    Title(if (a0 != null) "알람 수정" else "알람 추가")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            FieldLabel("시간")
            PickerBox("%d:%02d".format(st.hour, st.minute)) { p.pickTime(st.hour * 60 + st.minute) { m -> st = st.copy(hour = m / 60, minute = m % 60) } }
        }
        Column(Modifier.weight(1f)) {
            FieldLabel("이름")
            Field(st.name, { st = st.copy(name = it) })
        }
    }
    FieldLabel("반복")
    DaysPicker(st.days, allowEmpty = true) { st = st.copy(days = it) }

    FieldLabel("소리")
    SoundOption(Ic.bell, "기본 소리", if (st.sound == SoundKind.DEFAULT) st.soundName else "폰의 알람음", st.sound == SoundKind.DEFAULT) {
        p.pickSystemTone(st.soundUri.takeIf { st.sound == SoundKind.DEFAULT }) { uri, name -> st = st.copy(sound = SoundKind.DEFAULT, soundUri = uri, soundName = name) }
    }
    SoundOption(Ic.music, "내 음악 파일", if (st.sound == SoundKind.FILE) st.soundName else "mp3 고르기 · 알람 음량으로 울려요", st.sound == SoundKind.FILE) {
        p.pickAudioFile { uri, name -> st = st.copy(sound = SoundKind.FILE, soundUri = uri, soundName = name) }
    }
    FieldLabel("기상 음악 (Spotify)", optional = true)
    Field(st.spotifyUri.orEmpty(), { st = st.copy(spotifyUri = it.trim().ifEmpty { null }) }, placeholder = "재생목록·곡 링크 붙여넣기")
    Text("알람은 위 소리로 확실하게 울리고, 끄면 Spotify에서 이 재생목록을 열어요. Spotify 앱에서 공유 → 링크 복사로 넣어요.", style = body(11.5.sp, color = C.faint), modifier = Modifier.padding(top = 4.dp))

    FieldLabel("음량", trailing = "${st.volume}%")
    Slider(
        value = st.volume.toFloat(), onValueChange = { st = st.copy(volume = (it / 5).roundToInt() * 5) },
        valueRange = 10f..100f,
        colors = SliderDefaults.colors(thumbColor = C.amb, activeTrackColor = C.amb, inactiveTrackColor = C.pn2),
    )
    SettingToggle("점점 크게", "30초 동안 작게 시작해서 커져요", st.ramp) { st = st.copy(ramp = !st.ramp) }
    SettingToggle("진동", "소리와 함께 진동", st.vibrate) { st = st.copy(vibrate = !st.vibrate) }
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.ln))
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("다시 울림", style = body(15.sp, color = C.ink), modifier = Modifier.weight(1f))
            ChipRow { for (v in listOf(0, 5, 10)) Chip(if (v == 0) "끔" else "${v}분", st.snoozeMin == v) { st = st.copy(snoozeMin = v) } }
        }
    }
    SettingToggle("기상 퀘스트 연결", "끄면 기상 퀘스트가 자동 완료 (다시 울림마다 보상 감소)", st.wakeQuest) { st = st.copy(wakeQuest = !st.wakeQuest) }

    Spacer(Modifier.height(16.dp))
    PressButton("저장", Modifier.fillMaxWidth(), big = true) {
        ui.store.update { it.upsertAlarm(st.copy(name = st.name.trim().ifEmpty { "알람" }, enabled = true)) }
        p.rescheduleAlarms()
        p.haptic(Haptic.SUCCESS)
        ui.close(); ui.toast("알람을 저장했어요 · ${nextAlarmLabel(ui.store.value)}")
    }
    Spacer(Modifier.height(12.dp))
    ListRow("울리는 화면 미리보기") { p.previewAlarm(st) }
    if (a0 != null) ListRow(if (confirmDel) "한 번 더 누르면 삭제해요" else "삭제", danger = true) {
        if (!confirmDel) { confirmDel = true; return@ListRow }
        ui.store.update { it.deleteAlarm(id) }; p.rescheduleAlarms(); ui.close(); ui.toast("삭제했어요")
    }
}

@Composable
private fun SoundOption(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, on: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier
            .padding(bottom = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(C.pn2)
            .border(2.dp, if (on) C.amb else Color.Transparent, RoundedCornerShape(14.dp))
            .press(enabled = enabled, scaleTo = 0.98f, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(C.bg), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (enabled) C.ink else C.faint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = body(14.sp, FontWeight.Bold, if (enabled) C.ink else C.faint))
            Text(sub, style = body(12.sp, color = C.soft), maxLines = 1)
        }
        Box(
            Modifier.size(18.dp).clip(CircleShape).border(if (on) 5.dp else 2.dp, if (on) C.amb else C.faint, CircleShape),
        )
    }
}


// ───────────────────────── 리포트 ─────────────────────────

@Composable
private fun ColumnScope.ReportSheet(ui: UiState, s: AppState, ws: Long) {
    val r = s.weekReport(ws)
    Title("주간 리포트", "${md(r.start)} ~ ${md(r.start + 6)}")
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReportTile("완료율", "${(r.rate * 100).roundToInt()}%", C.amb, Modifier.weight(1f))
        ReportTile("모은 돈", won(r.earned), C.gold, Modifier.weight(1f))
        ReportTile("다 깬 날", "${r.perfectDays}일", C.cy, Modifier.weight(1f))
    }
    if (r.failed > 0) Text("실패로 처리 ${r.failed}번 · 벌점 없이 완료율에만 반영돼요", style = body(12.5.sp, color = C.soft), modifier = Modifier.padding(top = 8.dp))
    Text("분류별 완료", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
    val max = (r.byCat.values.maxOrNull() ?: 1).coerceAtLeast(1)
    for (c in Cat.entries) {
        val n = r.byCat[c] ?: 0
        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(c.abbr, style = hud(13.sp, FontWeight.Bold, c.col), modifier = Modifier.width(44.dp))
            Box(Modifier.weight(1f)) { HudBar(n.toFloat() / max, c.col, height = 8.dp, sweep = false) }
            Text("${n}회", style = hud(13.sp, FontWeight.SemiBold, C.ink), modifier = Modifier.padding(start = 10.dp).width(40.dp))
        }
    }
    if (r.weeklyCleared.isNotEmpty()) {
        Text("주간 퀘스트 달성: " + r.weeklyCleared.joinToString(" · ") { it.abbr }, style = body(13.5.sp, color = C.aq), modifier = Modifier.padding(top = 12.dp))
    }
    Text("가장 자주 놓친 퀘스트", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
    if (r.missed.isEmpty()) Text("놓친 퀘스트가 없어요", style = body(13.5.sp, color = C.ink))
    for ((q, n) in r.missed) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(q.title, style = body(14.sp, color = C.ink), modifier = Modifier.weight(1f))
            Text("${n}번", style = hud(13.sp, FontWeight.SemiBold, C.red))
        }
    }
    val tip = when {
        r.scheduled == 0 -> "이번 주엔 잡힌 퀘스트가 없었어요"
        r.rate >= 0.9 -> "거의 다 깼어요. 목표일 안에 모일 페이스예요"
        r.rate >= 0.65 -> "3분의 2 넘게 했어요. 놓친 퀘스트의 요일이나 시간을 바꿔 보면 좋아요"
        else -> "목표를 조금 줄여 보는 건 어때요? 자주 놓친 퀘스트부터 요일을 줄여 보세요"
    }
    Preview { Text(tip, style = body(13.5.sp, color = C.soft)) }
    Tips(s.difficultyTips())
}

@Composable
private fun ColumnScope.Tips(tips: List<String>) {
    if (tips.isEmpty()) return
    Text("난이도 제안", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
    for (t in tips) Text("· $t", style = body(13.5.sp, color = C.ink), modifier = Modifier.padding(vertical = 3.dp))
}

@Composable
private fun ColumnScope.MonthReportSheet(ui: UiState, s: AppState, ms: Long) {
    val r = s.monthReport(ms)
    val d = LocalDate.ofEpochDay(r.start)
    Title("월간 리포트", "${d.year}년 ${d.monthValue}월")
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReportTile("완료율", "${(r.rate * 100).roundToInt()}%", C.amb, Modifier.weight(1f))
        ReportTile("모은 돈", won(r.earned), C.gold, Modifier.weight(1f))
        ReportTile("다 깬 날", "${r.perfectDays}일", C.cy, Modifier.weight(1f))
    }
    if (r.failed > 0) Text("실패로 처리 ${r.failed}번 · 벌점 없이 완료율에만 반영돼요", style = body(12.5.sp, color = C.soft), modifier = Modifier.padding(top = 8.dp))
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReportTile("쓴 돈", won(r.spent), C.ink, Modifier.weight(1f))
        ReportTile("깬 퀘스트", "${r.done}/${r.scheduled}", C.aq, Modifier.weight(1f))
    }
    Text("분류별 완료율", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
    for (c in Cat.entries) {
        val (a, b) = r.catRate[c] ?: continue
        if (b == 0) continue
        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(c.abbr, style = hud(13.sp, FontWeight.Bold, c.col), modifier = Modifier.width(44.dp))
            Box(Modifier.weight(1f)) { HudBar(a.toFloat() / b, c.col, height = 8.dp, sweep = false) }
            Text("${(a * 100 / b)}%", style = hud(13.sp, FontWeight.SemiBold, C.ink), modifier = Modifier.padding(start = 10.dp).width(44.dp))
        }
    }
    Text("가장 자주 놓친 퀘스트", style = body(13.sp, FontWeight.Bold, C.soft), modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
    if (r.missed.isEmpty()) Text("놓친 퀘스트가 없어요", style = body(13.5.sp, color = C.ink))
    for ((q, n) in r.missed) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(q.title, style = body(14.sp, color = C.ink), modifier = Modifier.weight(1f))
            Text("${n}번", style = hud(13.sp, FontWeight.SemiBold, C.red))
        }
    }
    Tips(r.tips)
    Spacer(Modifier.height(12.dp))
    ListRow("이 달 소비 분석 보기") {
        val a = LocalDate.ofEpochDay(s.today).withDayOfMonth(1)
        ui.open(Sheet.Spend(true, (d.year - a.year) * 12 + (d.monthValue - a.monthValue)))
    }
}

@Composable
private fun ColumnScope.SettleSheet(ui: UiState, s: AppState) {
    val p = LocalPlatform.current
    var day by remember { mutableIntStateOf(s.settleDay) }
    Title("저금통 정산", "앱 속 저금통 금액을 실제 계좌로 옮기는 날")
    Text(won(s.toSettle()), style = hud(28.sp, FontWeight.Bold, C.gold))
    Text("아직 옮기지 않은 금액 · 지금까지 ${won(s.goal?.moved ?: 0)} 옮김", style = body(13.sp, color = C.soft))
    FieldLabel("매달 정산일")
    ChipRow { for (k in listOf(1, 5, 10, 15, 20, 25, 28)) Chip("${k}일", day == k) { day = k } }
    Text("정산일 저녁 8시에 알림을 보내요", style = body(12.sp, color = C.faint), modifier = Modifier.padding(top = 4.dp))
    Spacer(Modifier.height(16.dp))
    PressButton("옮겼어요", Modifier.fillMaxWidth(), big = true, enabled = s.toSettle() > 0, color = C.gold, shadow = C.goldD) {
        ui.store.update { it.settle().copy(settleDay = day) }
        p.rescheduleAlarms(); p.haptic(Haptic.SUCCESS)
        ui.close(); ui.toast("정산했어요")
    }
    Spacer(Modifier.height(8.dp))
    GhostButton("정산일만 저장", Modifier.fillMaxWidth()) {
        ui.store.update { it.copy(settleDay = day) }
        p.rescheduleAlarms(); ui.close(); ui.toast("매달 ${day}일로 정했어요")
    }
}

@Composable
private fun ReportTile(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(C.pn2).padding(12.dp)) {
        Text(label, style = body(12.sp, color = C.soft))
        Text(value, style = hud(18.sp, FontWeight.Bold, color), maxLines = 1)
    }
}

@Composable
private fun ColumnScope.LedgerResetSheet(ui: UiState, s: AppState) {
    var ask by remember { mutableStateOf<Int?>(null) }
    Title("가계부 정리", "하나씩 골라서 초기화해요. 퀘스트와 저금통은 그대로예요")
    @Composable
    fun Item(i: Int, title: String, sub: String, run: (AppState) -> AppState, done: String) {
        Text(title, style = body(14.5.sp, FontWeight.Bold, C.ink), modifier = Modifier.padding(top = 14.dp))
        Text(sub, style = body(12.5.sp, color = C.soft), modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
        val on = ask == i
        PressButton(if (on) "정말요? 한 번 더 누르면 지워요" else "초기화", Modifier.fillMaxWidth(), color = if (on) C.red else C.pn2, shadow = C.bg, textColor = if (on) Color.White else C.ink) {
            if (!on) { ask = i; return@PressButton }
            ui.store.update(run); ask = null; ui.toast(done)
        }
    }
    Item(0, "결제·입금·이체 기록 모두 지우기", "기록 ${s.pays.size}개. 계좌 잔액은 기록 전으로 돌아가요", { it.clearPays() }, "기록을 모두 지웠어요")
    Item(1, "분류와 가게 기억 지우기", "분류 ${s.cats.size}개, 기억한 가게 ${s.memory.size}곳. 기록은 남고 '분류 필요'로 돌아가요", { it.clearCats() }, "분류를 비웠어요")
    Item(2, "계좌 잔액 0으로", "계좌 ${s.accounts.size}개의 잔액만 0원으로 (계좌와 알림 단어는 남아요)", { st -> st.copy(accounts = st.accounts.map { a -> a.copy(balance = 0, syncedAt = null) }) }, "잔액을 0원으로 맞췄어요")
    Item(3, "이번 달 월급 나눠 담기 다시 하기", "나눠 담기 진행 상황만 처음으로", { st -> st.copy(splitRun = null) }, "나눠 담기를 처음으로 돌렸어요")
    Spacer(Modifier.height(12.dp))
    Text("기록 하나만 고치거나 지울 때는 그 기록을 눌러요 (이름·금액, 지출↔수입, 계좌, 분류, 지우기)", style = body(12.sp, color = C.faint))
}


// ───────────────────────── 용돈·추가 입금 나눠 담기 ─────────────────────────

@Composable
private fun ColumnScope.StashSheet(ui: UiState, s: AppState, id: Long, payId: Long) {
    val old = s.stashes.firstOrNull { it.id == id }
    val pay = s.pays.firstOrNull { it.id == payId }
    var title by remember(id) { mutableStateOf(old?.title ?: "용돈") }
    var total by remember(id) { mutableStateOf((old?.total ?: pay?.amount ?: 0L).takeIf { it > 0 }?.toString() ?: "") }
    var from by remember(id) { mutableStateOf(old?.from ?: pay?.account) }
    val parts = remember(id) { androidx.compose.runtime.mutableStateListOf<StashPart>().apply { addAll(old?.parts ?: emptyList()) } }
    val amts = remember(id) { androidx.compose.runtime.mutableStateListOf<String>().apply { addAll(old?.parts?.map { it.amount.toString() } ?: emptyList()) } }
    var delArm by remember(id) { mutableStateOf(false) }
    Title(if (old == null) "어디에 얼마 넣었나요" else "나눠 담기 고치기", "용돈·추가 입금")
    FieldLabel("이름")
    Field(title, { title = it }, placeholder = "용돈")
    FieldLabel("받은 돈(원)")
    Field(total, { total = it }, number = true, placeholder = "100000")
    if (s.accounts.isNotEmpty()) {
        FieldLabel("들어온 곳", trailing = "체크하면 여기서 빠져요")
        ChipRow {
            Chip("현금·모름", from == null) { from = null }
            for (a in s.accounts) Chip(a.name, from == a.name) { from = a.name }
        }
    }
    FieldLabel("넣은 곳")
    parts.forEachIndexed { i, p ->
        Column(Modifier.padding(bottom = 10.dp)) {
            ChipRow {
                for (a in s.accounts) Chip(a.name, p.account == a.name) { parts[i] = p.copy(account = a.name) }
            }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Field(amts[i], { amts[i] = it }, Modifier.weight(1f), placeholder = "금액", number = true)
                Spacer(Modifier.width(8.dp))
                GhostButton("빼기") { parts.removeAt(i); amts.removeAt(i) }
            }
        }
    }
    GhostButton("+ 넣은 곳 추가", Modifier.fillMaxWidth()) {
        val used = parts.map { it.account }.toSet()
        parts.add(StashPart(s.accounts.firstOrNull { it.name !in used && it.name != from }?.name ?: s.accounts.firstOrNull()?.name ?: "", 0))
        amts.add("")
    }
    val tot = total.toLongOrNull() ?: 0L
    val placed = amts.sumOf { it.toLongOrNull() ?: 0L }
    Preview {
        Row {
            Text("넣은 돈", style = body(13.sp, color = C.soft), modifier = Modifier.weight(1f))
            Text("${won(placed)} / ${won(tot)}", style = hud(13.sp, FontWeight.Bold, C.ink))
        }
        Text(
            when {
                tot == 0L -> "받은 돈을 적어 주세요"
                placed < tot -> "아직 ${won(tot - placed)} 남았어요 (그냥 두면 들어온 곳에 남아요)"
                placed > tot -> "받은 돈보다 ${won(placed - tot)} 더 넣었어요"
                else -> "딱 맞게 나눴어요"
            },
            style = body(12.5.sp, color = if (placed > tot) C.red else C.soft), modifier = Modifier.padding(top = 4.dp),
        )
        Text("저장한 뒤 카드에서 하나씩 체크하면 그 계좌 잔액에 반영돼요", style = body(12.sp, color = C.faint), modifier = Modifier.padding(top = 4.dp))
    }
    Spacer(Modifier.height(16.dp))
    PressButton("저장", Modifier.fillMaxWidth(), big = true, enabled = tot > 0) {
        val ps = parts.mapIndexed { i, p -> p.copy(amount = amts.getOrNull(i)?.toLongOrNull() ?: 0L) }.filter { it.amount > 0 && it.account.isNotBlank() }
        val day = pay?.timeMillis?.let { millisToDay(it) } ?: old?.day ?: s.today
        ui.store.update { it.saveStash(Stash(old?.id ?: 0L, day, title.trim().ifEmpty { "용돈" }, tot, from, ps)) }
        ui.close(); ui.toast("저장했어요")
    }
    if (old != null) {
        Spacer(Modifier.height(12.dp))
        ListRow(if (delArm) "한 번 더 누르면 지워요 (체크한 이동도 되돌려요)" else "이 기록 지우기", danger = true) {
            if (!delArm) delArm = true else { ui.store.update { it.deleteStash(old.id) }; ui.close(); ui.toast("지웠어요") }
        }
    }
}
