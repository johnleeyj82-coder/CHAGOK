package com.zong.lifequest.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.zong.lifequest.LifeQuestApp
import com.zong.lifequest.MainActivity
import com.zong.lifequest.R
import com.zong.lifequest.domain.complete
import com.zong.lifequest.domain.isDone
import com.zong.lifequest.domain.widgetInfo
import java.time.LocalTime

/** 홈 화면 위젯: 다음 퀘스트, 오늘 진행, 저금통, 날씨. [완료] 버튼으로 바로 깨기 */
class QuestWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        LifeQuestApp.store(ctx).tick()
        ids.forEach { mgr.updateAppWidget(it, views(ctx)) }
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == ACTION_DONE) {
            val id = intent.getIntExtra(EXTRA_QUEST, -1)
            val store = LifeQuestApp.store(ctx)
            if (id >= 0 && !store.value.isDone(id)) {
                store.updateWith { it.complete(id, nowMin = LocalTime.now().let { t -> t.hour * 60 + t.minute }) }
                store.flush()
            }
            refresh(ctx)
            return
        }
        super.onReceive(ctx, intent)
    }

    companion object {
        const val ACTION_DONE = "com.zong.lifequest.widget.DONE"
        const val EXTRA_QUEST = "quest"

        /** 상태가 바뀌었을 때 모든 위젯을 다시 그린다 */
        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx) ?: return
            val ids = runCatching { mgr.getAppWidgetIds(ComponentName(ctx, QuestWidget::class.java)) }.getOrNull() ?: return
            if (ids.isEmpty()) return
            val v = views(ctx)
            ids.forEach { mgr.updateAppWidget(it, v) }
        }

        private fun views(ctx: Context): RemoteViews {
            val s = LifeQuestApp.store(ctx).value
            val now = LocalTime.now().let { it.hour * 60 + it.minute }
            val w = s.widgetInfo(now)
            val v = RemoteViews(ctx.packageName, R.layout.widget_quest)
            v.setTextViewText(R.id.w_label, w.label)
            v.setTextViewText(R.id.w_title, w.title)
            v.setTextViewText(R.id.w_meta, w.meta)
            v.setViewVisibility(R.id.w_meta, if (w.meta.isEmpty()) View.GONE else View.VISIBLE)
            v.setTextViewText(R.id.w_weather, w.weather)
            v.setTextViewText(R.id.w_today, "오늘 ${w.done}/${w.total}")
            v.setTextViewText(R.id.w_goal, "${w.goalName} ${w.goalPct}% · ${w.savedText}")
            v.setProgressBar(R.id.w_bar, 100, w.goalPct, false)

            val open = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            v.setOnClickPendingIntent(
                R.id.w_root,
                PendingIntent.getActivity(ctx, 900, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            )
            if (w.questId != null) {
                val done = Intent(ctx, QuestWidget::class.java).setAction(ACTION_DONE).putExtra(EXTRA_QUEST, w.questId)
                v.setOnClickPendingIntent(
                    R.id.w_done,
                    PendingIntent.getBroadcast(ctx, 901, done, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                )
                v.setViewVisibility(R.id.w_done, View.VISIBLE)
            } else {
                v.setViewVisibility(R.id.w_done, View.GONE)
            }
            return v
        }
    }
}
