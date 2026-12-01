package com.zong.lifequest.domain

/** 홈 화면 위젯에 보여 줄 내용 (화면과 같은 규칙으로 계산) */
data class WidgetInfo(
    val label: String,
    val title: String,
    val meta: String,
    val questId: Int?,
    val done: Int,
    val total: Int,
    val goalName: String,
    val goalPct: Int,
    val savedText: String,
    val weather: String,
)

fun AppState.widgetInfo(nowMin: Int): WidgetInfo {
    val list = questsOn(today)
    val q = list.firstOrNull { !isDone(it.id) && !isFailed(it.id) }
    val done = list.count { isDone(it.id) }
    val g = goal
    val pct = if (g != null && g.price > 0) ((g.saved * 100) / g.price).toInt().coerceIn(0, 100) else 0
    val gName = g?.name ?: "목표 없음"
    val saved = won(g?.saved ?: 0)
    val wx = weather?.let { "${it.lo}° / ${it.hi}° · 비 ${it.rain}%" } ?: ""
    if (q == null) {
        return WidgetInfo(
            label = if (list.isEmpty()) "REST DAY" else "ALL CLEAR",
            title = if (list.isEmpty()) "오늘은 쉬어 가는 날" else "오늘 퀘스트 모두 완료",
            meta = "", questId = null, done = done, total = list.size,
            goalName = gName, goalPct = pct, savedText = saved, weather = wx,
        )
    }
    val whenText = when {
        q.startMin == null -> "오늘 안에"
        q.startMin - nowMin > 0 -> "${fmtMin(q.startMin - nowMin)} 뒤"
        nowMin - q.startMin > 30 -> "${fmtMin(nowMin - q.startMin)} 지남"
        else -> "지금"
    }
    val meta = listOfNotNull(q.startMin?.let { fmtTime(it) }, whenText, "+" + won(reward(q).won)).joinToString(" · ")
    return WidgetInfo(
        label = "NEXT QUEST · ${q.cat.abbr}", title = q.title, meta = meta, questId = q.id,
        done = done, total = list.size, goalName = gName, goalPct = pct, savedText = saved, weather = wx,
    )
}
