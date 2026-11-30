package com.zong.lifequest

import android.app.Application
import android.content.Context
import com.zong.lifequest.alarm.AlarmScheduler
import com.zong.lifequest.data.Store
import com.zong.lifequest.notify.Notifier
import com.zong.lifequest.widget.QuestWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File

class LifeQuestApp : Application() {
    lateinit var store: Store
        private set

    override fun onCreate() {
        super.onCreate()
        store = Store(File(filesDir, "state.json"))
        Notifier.createChannels(this)
        AlarmScheduler.scheduleAll(this)
        watchWidget()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** 퀘스트·저금통·날씨가 바뀌면 홈 화면 위젯도 다시 그린다 */
    @OptIn(FlowPreview::class)
    private fun watchWidget() {
        scope.launch {
            store.state
                .map { listOf(it.today, it.doneToday, it.quests, it.goal, it.weather?.fetchedAt) }
                .distinctUntilChanged()
                .debounce(400)
                .collect { runCatching { QuestWidget.refresh(this@LifeQuestApp) } }
        }
    }

    companion object {
        fun store(ctx: Context): Store = (ctx.applicationContext as LifeQuestApp).store
    }
}
