package com.zong.lifequest.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zong.lifequest.domain.AppState
import com.zong.lifequest.domain.PayKind
import com.zong.lifequest.domain.Payment
import com.zong.lifequest.domain.SideAuto
import com.zong.lifequest.domain.budgetBonus
import com.zong.lifequest.domain.flows
import com.zong.lifequest.domain.savePlan
import com.zong.lifequest.domain.millisToDay
import com.zong.lifequest.domain.monthKey
import com.zong.lifequest.domain.pending
import com.zong.lifequest.domain.pendingIncome
import com.zong.lifequest.domain.spentIn
import com.zong.lifequest.domain.won
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.zong.lifequest.domain.toggleStashPart
import com.zong.lifequest.ui.theme.C
import com.zong.lifequest.ui.theme.body
import com.zong.lifequest.ui.theme.hud
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun payTime(ms: Long): String {
    val t = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    return "%d/%d %02d:%02d".format(t.monthValue, t.dayOfMonth, t.hour, t.minute)
}

@Composable
fun BookScreen(ui: UiState, s: AppState) {
    val month = monthKey(s.today)
    val d = LocalDate.ofEpochDay(s.today)
    val spent = s.spentIn(month)
    val left = (s.budget - spent).coerceAtLeast(0)
    val pend = s.pending()
    val pendInc = s.pendingIncome()
    val p = LocalPlatform.current
    @Suppress("UNUSED_VARIABLE") val tick = ui.resumeTick
    val listenerOn = p.health().notifListener
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 100.dp),
        ) {
            if (!listenerOn) {
                Panel(color = C.pn2) {
                    Text("결제·입금 알림 읽기가 꺼져 있어요", style = body(14.sp, FontWeight.Bold, C.ink))
                    Text("켜 두면 카드·은행 알림이 올 때 금액과 가게가 자동으로 채워지고, 무시·보류·기록 버튼이 떠요. 읽은 내용은 폰 밖으로 나가지 않아요.", style = body(13.sp, color = C.soft), modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                    PressButton("알림 읽기 켜기", Modifier.fillMaxWidth()) { p.openNotifListenerSettings() }
                }
                Spacer(Modifier.height(12.dp))
            }
            Panel {
                val dLeft = d.lengthOfMonth() - d.dayOfMonth
                Text("${d.monthValue}월 생활비 · 결산 D-$dLeft", style = body(13.sp, color = C.soft))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(won(left), style = hud(30.sp, FontWeight.Bold, if (spent > s.budget) C.red else C.ink))
                    Text(" 남음", style = body(13.sp, color = C.soft), modifier = Modifier.padding(bottom = 4.dp))
                }
                Spacer(Modifier.height(10.dp))
                HudBar((spent.toFloat() / s.budget.coerceAtLeast(1)), if (spent > s.budget) C.red else C.amb)
                Text("${won(s.budget)} 중 ${won(spent)} 씀", style = body(13.sp, color = C.soft), modifier = Modifier.padding(top = 6.dp))
                val b = s.side.firstOrNull { it.auto == SideAuto.BUDGET && it.active }
                if (b != null && s.goal != null) {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(C.gold.copy(alpha = 0.12f))
                            .press(scaleTo = 0.99f) { ui.open(Sheet.SaveGoal) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Column {
                            val pl = s.savePlan(spent)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${manOf(s.budget)} 중 ${manOf(s.saveGoal)} 남기기 · 쓸 돈 ${manOf(pl.cap)}", style = body(12.5.sp, color = C.soft), modifier = Modifier.weight(1f))
                                Text(if (pl.onTrack) "순항 중" else "조금 빠듯", style = hud(13.sp, FontWeight.Bold, if (pl.onTrack) C.gold else C.red))
                            }
                            Spacer(Modifier.height(6.dp))
                            HudBar((pl.spent.toFloat() / pl.cap.coerceAtLeast(1)).coerceIn(0f, 1f), if (pl.onTrack) C.gold else C.red, height = 6.dp)
                            Spacer(Modifier.height(6.dp))
                            Text("쓸 돈 ${won(pl.cap)} 중 ${won(pl.spent)} 씀 · 오늘까지 적정 ${won(pl.paceNow)}", style = body(12.5.sp, color = C.soft))
                            val proj = pl.projLeft
                            Text(
                                when {
                                    proj < 0 -> "이 속도면 월말에 생활비를 ${won(-proj)} 넘겨요"
                                    proj >= s.saveGoal -> "이 속도면 월말에 약 ${won(proj)} 남아요 · 목표 달성"
                                    else -> "이 속도면 월말에 약 ${won(proj)} 남아요 · 목표까지 ${won(s.saveGoal - proj)}"
                                },
                                style = body(13.sp, FontWeight.SemiBold, C.ink), modifier = Modifier.padding(top = 2.dp),
                            )
                            if (pl.day < pl.days) Text("남은 ${pl.days - pl.day + 1}일 동안 하루 ${won(pl.perDayLeft)}씩 쓰면 딱 맞아요", style = body(12.5.sp, color = C.soft))
                            if (proj > 0) Text("그만큼 남기면 절약 보너스 +${won(s.budgetBonus(proj, b))} (월말에 저금통으로)", style = body(13.sp, color = C.gold), modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }

            SecHeader("월급 나눠 담기", "규칙 수정") { ui.open(Sheet.SplitRules) }
            SplitCard(ui, s, month)

            SecHeader("용돈·추가 입금", "+ 기록") { ui.open(Sheet.Stash()) }
            StashCard(ui, s)

            if (pendInc.isNotEmpty()) {
                SecHeader("확인할 입금", trailing = "${pendInc.size}")
                Panel(pad = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                    pendInc.forEachIndexed { i, x ->
                        if (i > 0) Divider()
                        PayRow(s, x) { ui.open(Sheet.Income(x.id, false)) }
                    }
                }
            }

            if (pend.isNotEmpty()) {
                SecHeader("분류가 필요해요", trailing = "${pend.size}")
                Panel(pad = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                    pend.forEachIndexed { i, x ->
                        if (i > 0) Divider()
                        PayRow(s, x) { ui.open(Sheet.Pay(x.id, false)) }
                    }
                }
            }

            SecHeader("소비 분석")
            SpendCard(ui, s)

            SecHeader("분류별 지출", "분류 관리") { ui.open(Sheet.Cats) }
            Donut(s, month)

            SecHeader("계좌", "잔액 고치기") { ui.open(Sheet.Accounts) }
            val fl = s.flows(month).associateBy { it.name }
            val accts = s.accounts.map { it.name to it.balance } + listOfNotNull(s.goal?.let { "보상 저금통" to it.saved })
            accts.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    row.forEach { (n, b) ->
                        val f = fl[n]
                        val synced = s.accounts.firstOrNull { it.name == n }?.syncedAt
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(C.pn2)
                                .padding(12.dp),
                        ) {
                            Text(n, style = body(12.sp, color = C.soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(won(b), style = hud(18.sp, FontWeight.Bold, if (n == "보상 저금통") C.gold else C.ink))
                            if (f != null && (f.inn > 0 || f.out > 0)) {
                                Text("이번 달 +${won(f.inn)} / -${won(f.out)}", style = body(11.sp, color = C.soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (synced != null) Text("알림 잔액 ${payTime(synced)}", style = body(10.5.sp, color = C.aq), maxLines = 1)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            val recent = s.pays.filter { it.category != null && !it.ignored && monthKey(millisToDay(it.timeMillis)) == month }
            if (recent.isNotEmpty()) {
                SecHeader("최근 거래", trailing = "결제 · 입금 · 이체")
                Panel(pad = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                    recent.take(40).forEachIndexed { i, x ->
                        if (i > 0) Divider()
                        PayRow(s, x) { ui.open(if (x.kind == PayKind.INCOME) Sheet.Income(x.id, false) else Sheet.Pay(x.id, false)) }
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
            GhostButton("정리·초기화") { ui.open(Sheet.LedgerReset) }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(18.dp)) {
            PressButton("직접 적기", icon = Ic.plus) { ui.open(Sheet.ManualPay) }
        }
    }
}

@Composable
private fun SplitCard(ui: UiState, s: AppState, month: String) {
    val run = s.splitRun?.takeIf { it.month == month }
    val total = s.split.sumOf { it.amount }
    val inc = run?.amount ?: s.income
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    run == null -> "다음 월급 · 입금 알림이 오면 알려 드려요"
                    run.done.all { it } -> "이번 달 · 나눠 담기 완료"
                    run.held -> "월급 · 보류 중"
                    else -> "이번 달 · 들어온 돈"
                },
                style = body(13.sp, color = C.soft), modifier = Modifier.weight(1f),
            )
            Text(won(inc), style = hud(15.sp, FontWeight.SemiBold, C.ink))
        }
        Row(
            Modifier.padding(top = 12.dp, bottom = 10.dp).fillMaxWidth().height(12.dp).clip(RoundedCornerShape(99.dp)),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            s.split.forEach { r -> if (r.amount > 0) Box(Modifier.weight(r.amount.toFloat()).height(12.dp).background(Color(r.color))) }
            if (inc > total) Box(Modifier.weight((inc - total).toFloat()).height(12.dp).background(C.ln))
        }
        s.split.forEachIndexed { i, r ->
            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(Color(r.color)))
                Spacer(Modifier.width(10.dp))
                Text(r.name, style = body(14.sp, color = C.ink))
                Text("  ${r.account}", style = body(12.sp, color = C.soft), modifier = Modifier.weight(1f))
                if (run?.done?.getOrNull(i) == true) Text("옮김 ✓", style = body(12.sp, FontWeight.Bold, C.aq))
                else Text(won(r.amount), style = hud(15.sp, FontWeight.SemiBold, C.ink))
            }
        }
        if (inc > total) {
            Row(Modifier.padding(top = 6.dp)) {
                Text("남는 돈", style = body(13.sp, color = C.soft), modifier = Modifier.weight(1f))
                Text(won(inc - total), style = hud(14.sp, FontWeight.SemiBold, C.ink))
            }
        }
        if (run != null && !run.done.all { it }) {
            Spacer(Modifier.height(12.dp))
            PressButton("나눠 담기", Modifier.fillMaxWidth()) { ui.open(Sheet.Split) }
        }
    }
}

@Composable
fun PayRow(s: AppState, p: Payment, onClick: () -> Unit) {
    val cat = s.cats.firstOrNull { it.name == p.category }
    Row(
        Modifier
            .fillMaxWidth()
            .press(scaleTo = 0.99f, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(
                when {
                    p.kind == PayKind.TRANSFER -> C.cy
                    cat != null -> Color(cat.color)
                    p.kind == PayKind.INCOME -> C.aq
                    else -> C.pn2
                },
            ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                when (p.kind) { PayKind.INCOME -> "+"; PayKind.TRANSFER -> "⇄"; else -> cat?.name?.take(1) ?: "?" },
                style = body(14.sp, FontWeight.Bold, if (cat != null || p.kind != PayKind.SPEND) C.bg else C.soft),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.merchant, style = body(14.5.sp, FontWeight.Medium, C.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val state = when {
                p.kind == PayKind.TRANSFER -> "이체 · ${p.account ?: "?"} → ${p.toAccount ?: "?"}"
                p.category != null -> p.category + if (p.auto) " · 자동" else ""
                p.held -> "보류"
                p.kind == PayKind.INCOME -> "눌러서 확인"
                else -> "눌러서 분류"
            }
            Text(
                listOfNotNull(state, p.account?.takeIf { p.kind != PayKind.TRANSFER }, payTime(p.timeMillis)).joinToString(" · "),
                style = body(12.sp, color = if (p.category == null) C.red else C.soft),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            when (p.kind) { PayKind.INCOME -> "+"; PayKind.TRANSFER -> ""; else -> "-" } + won(p.amount),
            style = hud(15.sp, FontWeight.SemiBold, when (p.kind) { PayKind.INCOME -> C.aq; PayKind.TRANSFER -> C.cy; else -> C.ink }),
        )
    }
}

@Composable
private fun Donut(s: AppState, month: String) {
    val by = s.pays.filter { it.kind == PayKind.SPEND && !it.ignored && it.category != null && monthKey(millisToDay(it.timeMillis)) == month }
        .groupBy { it.category!! }.mapValues { (_, v) -> v.sumOf { it.amount } }
        .entries.sortedByDescending { it.value }
    val tot = by.sumOf { it.value }
    Panel {
        if (tot == 0L) {
            CenterText("결제 알림을 분류하면 여기에 모여요.\n분류는 처음에 비어 있고, 첫 결제 때 직접 만들어요.")
            return@Panel
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(124.dp)) {
                var a0 = -90f
                val sw = 18.dp.toPx()
                val r = size.minDimension / 2 - sw / 2
                for ((c, v) in by) {
                    val sweep = v.toFloat() / tot * 360f
                    val col = s.cats.firstOrNull { it.name == c }?.let { Color(it.color) } ?: C.soft
                    drawArc(col, a0, sweep - 1f, false, Offset(center.x - r, center.y - r), Size(2 * r, 2 * r), style = Stroke(sw))
                    a0 += sweep
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                for ((c, v) in by.take(7)) {
                    val col = s.cats.firstOrNull { it.name == c }?.let { Color(it.color) } ?: C.soft
                    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(col))
                        Spacer(Modifier.width(8.dp))
                        Text(c, style = body(13.5.sp, color = C.ink), modifier = Modifier.weight(1f), maxLines = 1)
                        Text("${(v * 100 / tot)}%", style = hud(13.sp, FontWeight.SemiBold, C.ink))
                    }
                }
                Text("합계 ${won(tot)}", style = body(12.sp, color = C.soft), modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

private fun manOf(n: Long): String = if (n % 10_000 == 0L) "${n / 10_000}만" else "%,.1f만".format(n / 10_000.0)

/** 용돈 등 추가 입금을 어디에 얼마 넣었는지. 다 체크 안 된 것과 최근 것 위주로 */
@Composable
private fun StashCard(ui: UiState, s: AppState) {
    var all by remember { mutableStateOf(false) }
    val list = s.stashes.sortedByDescending { it.day }
    val shown = if (all) list else list.filter { !it.allDone }.ifEmpty { list.take(2) }.let { l -> (l + list.take(3)).distinct().take(4) }
    Panel {
        if (list.isEmpty()) {
            Text("용돈을 받으면 어느 계좌에 얼마 넣었는지 적어 두세요. 하나씩 체크하면 잔액에도 반영돼요.", style = body(13.sp, color = C.soft))
            return@Panel
        }
        shown.forEachIndexed { k, st ->
            if (k > 0) Divider()
            val d = java.time.LocalDate.ofEpochDay(st.day)
            Row(Modifier.fillMaxWidth().press(scaleTo = 0.99f) { ui.open(Sheet.Stash(st.id)) }.padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(st.title, style = body(14.5.sp, FontWeight.Bold, C.ink))
                Text("  ${d.monthValue}/${d.dayOfMonth}" + (st.from?.let { " · $it" } ?: ""), style = body(12.sp, color = C.soft), modifier = Modifier.weight(1f))
                Text(won(st.total), style = hud(14.sp, FontWeight.SemiBold, C.ink))
                Text(" ›", style = body(13.sp, color = C.faint))
            }
            st.parts.forEachIndexed { i, p ->
                Row(
                    Modifier.fillMaxWidth().press(scaleTo = 0.98f) { ui.store.update { it.toggleStashPart(st.id, i) } }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(if (p.done) C.aq else C.pn2),
                        contentAlignment = Alignment.Center,
                    ) { if (p.done) Text("✓", style = body(12.sp, FontWeight.Bold, C.bg)) }
                    Spacer(Modifier.width(10.dp))
                    Text(p.account, style = body(13.5.sp, color = if (p.done) C.soft else C.ink), modifier = Modifier.weight(1f))
                    Text(won(p.amount), style = hud(13.5.sp, FontWeight.SemiBold, if (p.done) C.soft else C.ink))
                }
            }
            if (st.parts.isEmpty()) Text("아직 넣은 곳을 안 적었어요. 눌러서 적어 주세요", style = body(12.5.sp, color = C.amb), modifier = Modifier.padding(bottom = 6.dp))
            else if (st.left > 0) Text("남은 ${won(st.left)}" + (st.from?.let { "은 $it 에 있어요" } ?: ""), style = body(12.sp, color = C.faint), modifier = Modifier.padding(bottom = 6.dp))
            else if (st.left < 0) Text("받은 돈보다 ${won(-st.left)} 더 넣었어요", style = body(12.sp, color = C.red), modifier = Modifier.padding(bottom = 6.dp))
        }
        if (list.size > shown.size || all) {
            Text(if (all) "접기" else "지난 기록 모두 보기 (${list.size})", style = body(12.5.sp, color = C.cy), modifier = Modifier.padding(top = 8.dp).press { all = !all })
        }
    }
}
