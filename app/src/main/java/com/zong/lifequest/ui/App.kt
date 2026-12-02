package com.zong.lifequest.ui

import androidx.compose.foundation.border
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zong.lifequest.data.Store
import com.zong.lifequest.domain.AppState
import com.zong.lifequest.domain.openSlots
import com.zong.lifequest.domain.Cat
import com.zong.lifequest.domain.dayName
import com.zong.lifequest.domain.dayOf
import com.zong.lifequest.domain.pending
import com.zong.lifequest.ui.theme.C
import com.zong.lifequest.ui.theme.body
import com.zong.lifequest.ui.theme.hud
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalDateTime

enum class Tab(val label: String) { STAT("스탯"), QUEST("퀘스트"), HOME("홈"), BOOK("가계부"), ALARM("알람") }

/** 아래에서 올라오는 시트 종류 */
sealed interface Sheet {
    data class QuestEdit(val id: Int) : Sheet
    data class QuestDetail(val id: Int) : Sheet
    data class Weekly(val cat: Cat) : Sheet
    data object Goal : Sheet
    data object NewGoal : Sheet
    data class SideEdit(val id: Int) : Sheet
    data class Pay(val id: Long, val fromNotice: Boolean) : Sheet
    data class Income(val id: Long, val fromNotice: Boolean) : Sheet
    data object Split : Sheet
    data object SplitRules : Sheet
    data class Stash(val id: Long = 0, val payId: Long = 0) : Sheet
    data object Weather : Sheet
    data object Me : Sheet
    data object Cats : Sheet
    data class AlarmEdit(val id: Int) : Sheet
    data object ManualPay : Sheet
    data object Accounts : Sheet
    data object Credits : Sheet
    data class Report(val weekStart: Long) : Sheet
    data object SaveGoal : Sheet
    data class MonthReport(val monthStart: Long) : Sheet
    data object Settle : Sheet
    data object LedgerReset : Sheet
    data class Spend(val month: Boolean, val offset: Int) : Sheet
}

class UiState(val store: Store) {
    var tab by mutableStateOf(Tab.HOME)
    var questSeg by mutableStateOf(0)
    var selStat by mutableStateOf(Cat.INT)
    var sheet by mutableStateOf<Sheet?>(null)
    var toast by mutableStateOf<String?>(null)
    var toastAt by mutableLongStateOf(0L)
    /** 설정 화면에서 돌아왔을 때 권한 상태를 다시 읽으려고 올리는 숫자 */
    var resumeTick by mutableLongStateOf(0L)
    /** GitHub 에 올라온 새 버전 (없으면 null) */
    var update by mutableStateOf<com.zong.lifequest.update.UpdateInfo?>(null)
    val fx = FxState()
    lateinit var scope: CoroutineScope

    fun toast(msg: String) {
        toast = msg
        toastAt = System.currentTimeMillis()
    }

    fun open(s: Sheet) { sheet = s }
    fun close() { sheet = null }
}

@Composable
fun LifeQuestRoot(ui: UiState) {
    val s by ui.store.state.collectAsState()
    val p = LocalPlatform.current
    ui.scope = rememberCoroutineScope()

    // 하루가 넘어가며 쌓인 소식 (보상, 연속 달성 끊김 등)
    LaunchedEffect(Unit) {
        ui.store.state.map { it.inbox }.filter { it.isNotEmpty() }.collect { msgs ->
            ui.store.update { st -> st.copy(inbox = st.inbox.drop(msgs.size)) }
            for (m in msgs) { ui.toast(m); delay(2600) }
        }
    }
    LaunchedEffect(Unit) { p.refreshWeather(false) }

    PlatformBack(enabled = ui.sheet != null || ui.fx.levelUp != null) {
        if (ui.fx.levelUp != null) ui.fx.levelUp = null else ui.close()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(C.bg),
    ) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.statusBarsPadding()) { TopBar(ui, s) }
            Box(Modifier.weight(1f).fxAnchor(ui.fx, "view")) {
                when (ui.tab) {
                    Tab.HOME -> HomeScreen(ui, s)
                    Tab.QUEST -> QuestScreen(ui, s)
                    Tab.STAT -> StatScreen(ui, s)
                    Tab.BOOK -> BookScreen(ui, s)
                    Tab.ALARM -> AlarmScreen(ui, s)
                }
            }
            TabBar(ui, s)
        }
        FxLayer(ui.fx)
        SheetHost(ui, s)
        LevelUpModal(ui.fx) { ui.fx.levelUp = null }
        BannerModal(ui.fx) { ui.fx.banner = null }
        ToastHost(ui)
    }
}

@Composable
private fun TopBar(ui: UiState, s: AppState) {
    val p = LocalPlatform.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.weight(1f)) {
            @Suppress("UNUSED_VARIABLE") val tick = ui.resumeTick
            if (ui.tab == Tab.HOME) WeatherChip(s, p.health().location) { p.refreshWeather(false); ui.open(Sheet.Weather) }
            else Text(ui.tab.label, style = body(20.sp, FontWeight.Bold, C.ink))
        }
        // 다음 알람 칩 (누르면 알람 탭)
        Row(
            Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(C.pn)
                .press { ui.tab = Tab.ALARM }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Ic.alarm, null, tint = C.amb, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(nextAlarmLabel(s), style = body(13.sp, FontWeight.Bold, C.ink))
        }
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(C.pn2)
                .press { ui.open(Sheet.Me) },
            contentAlignment = Alignment.Center,
        ) { Icon(Ic.me, "내 정보", tint = C.ink, modifier = Modifier.size(20.dp)) }
    }
}

fun nextAlarmLabel(s: AppState): String {
    val now = LocalDateTime.now()
    val nowMin = now.hour * 60 + now.minute
    val today = now.toLocalDate()
    var best: Pair<Int, Int>? = null // (며칠 뒤, 분)
    for (a in s.alarms.filter { it.enabled }) {
        val m = a.hour * 60 + a.minute
        for (k in 0..7) {
            val d = today.plusDays(k.toLong())
            val ok = if (a.days.isEmpty()) k <= 1 else d.dayOfWeek.value in a.days
            if (!ok || (k == 0 && m <= nowMin)) continue
            if (best == null || k < best.first || (k == best.first && m < best.second)) best = k to m
            break
        }
    }
    val b = best ?: return "알람 없음"
    val t = "${b.second / 60}:%02d".format(b.second % 60)
    return when (b.first) {
        0 -> "오늘 $t"
        1 -> "내일 $t"
        else -> "${dayName(dayOf(today.plusDays(b.first.toLong()).toEpochDay()))} $t"
    }
}

@Composable
private fun TabBar(ui: UiState, s: AppState) {
    val p = LocalPlatform.current
    Box(
        Modifier
            .fillMaxWidth()
            .background(C.pn),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.ln))
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            for (t in listOf(Tab.STAT, Tab.QUEST, Tab.HOME, Tab.BOOK, Tab.ALARM)) {
                val on = ui.tab == t
                val go = {
                    if (ui.tab != t) {
                        p.haptic(Haptic.TICK); p.sfx(Sfx.TAB)
                        ui.fx.anchors.clear()
                        ui.tab = t
                    }
                }
                if (t == Tab.HOME) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        val glow by animateFloatAsState(if (on) 1f else 0f, tween(200), label = "home")
                        // 그림자(shadow)는 기종마다 아래로 번져 보여서, 고르게 퍼지는 빛을 직접 그린다
                        Box(
                            Modifier
                                .offset(y = (-14).dp)
                                .size(60.dp)
                                .drawBehind {
                                    if (glow > 0f) drawCircle(
                                        Brush.radialGradient(
                                            listOf(C.amb.copy(alpha = 0.45f * glow), Color.Transparent),
                                            center = center, radius = size.minDimension * 0.62f,
                                        ),
                                        radius = size.minDimension * 0.62f,
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(C.pn)
                                    .padding(4.dp)
                                    .clip(CircleShape)
                                    .background(lerp(C.pn2, C.amb, glow))
                                    .border(1.5.dp, if (on) Color.Transparent else C.ln, CircleShape)
                                    .press(onClick = go),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Ic.home, "홈", tint = lerp(C.soft, C.onAmb, glow), modifier = Modifier.size(26.dp)) }
                        }
                    }
                } else {
                    Box(Modifier.weight(1f).press(onClick = go), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 6.dp)) {
                            Icon(
                                when (t) { Tab.STAT -> Ic.stat; Tab.QUEST -> Ic.quest; Tab.BOOK -> Ic.book; else -> Ic.alarm },
                                t.label, tint = if (on) C.ink else C.faint, modifier = Modifier.size(24.dp),
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(t.label, style = body(11.sp, FontWeight.Bold, if (on) C.ink else C.faint))
                        }
                        when (t) {
                            Tab.STAT -> Badge(s.pts + s.openSlots())
                            Tab.BOOK -> Badge(s.pending().size)
                            else -> {}
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetHost(ui: UiState, s: AppState) {
    var last by remember { mutableStateOf<Sheet?>(null) }
    val cur = ui.sheet
    if (cur != null) last = cur
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(cur != null, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .press(scaleTo = 1f) { ui.close() },
            )
        }
        AnimatedVisibility(
            cur != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(320)) { it },
            exit = slideOutVertically(tween(260)) { it },
        ) {
            val sc = rememberScrollState()
            LaunchedEffect(last) { sc.scrollTo(0) }
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 760.dp)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(C.pn)
                    .press(scaleTo = 1f) { }
                    .imePadding()
                    .navigationBarsPadding()
                    .verticalScroll(sc)
                    .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 26.dp),
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(42.dp, 5.dp).clip(RoundedCornerShape(9.dp)).background(C.ln))
                }
                Spacer(Modifier.height(14.dp))
                last?.let { SheetContent(ui, s, it) }
            }
        }
    }
}

@Composable
private fun ToastHost(ui: UiState) {
    val msg = ui.toast
    val at = ui.toastAt
    LaunchedEffect(at) {
        if (msg != null) { delay(2300); if (ui.toastAt == at) ui.toast = null }
    }
    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 110.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(msg != null, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
            var shown by remember { mutableStateOf("") }
            if (msg != null) shown = msg
            Text(
                shown,
                style = body(13.5.sp, FontWeight.Bold, C.bg),
                modifier = Modifier
                    .widthIn(max = 340.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(C.ink)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
            )
        }
    }
}

fun todayLabel(): String {
    val d = LocalDate.now()
    return "${d.monthValue}/${d.dayOfMonth} ${dayName(d.dayOfWeek.value)}"
}
