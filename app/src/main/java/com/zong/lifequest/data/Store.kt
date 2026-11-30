package com.zong.lifequest.data

import com.zong.lifequest.domain.AppState
import com.zong.lifequest.domain.firstRunState
import com.zong.lifequest.domain.rollover
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors

/**
 * 앱의 모든 데이터를 들고 있는 한 곳. 폰 안의 JSON 파일 하나에 저장한다.
 * 화면, 알람, 알림 읽기 서비스가 모두 같은 Store 를 쓴다.
 */
class Store(
    private val file: File,
    private val todayFn: () -> Long = { LocalDate.now().toEpochDay() },
) {
    private val lock = Any()
    private val io = Executors.newSingleThreadExecutor()
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppState> = _state.asStateFlow()
    val value: AppState get() = _state.value

    private fun load(): AppState {
        val t = todayFn()
        val txt = listOf(file, backupFile()).firstNotNullOfOrNull { f -> runCatching { if (f.exists()) f.readText() else null }.getOrNull() }
        val s = txt?.let { runCatching { JSON.decodeFromString(AppState.serializer(), it) }.getOrNull() } ?: firstRunState(t)
        return s.rollover(t)
    }

    /**
     * 백그라운드(알람, 알림 읽기)에서 바꿀 때는 프로세스가 곧 끝날 수 있으니 바로 파일에 쓴다.
     * 화면에서 바꿀 때는 버벅이지 않게 따로 쓰는 스레드에서 쓴다.
     */
    @Volatile var syncWrites: Boolean = false

    /** 상태를 바꾸고 저장한다. 바꾸기 전에 날짜가 넘어갔으면 먼저 하루를 넘긴다 */
    fun update(f: (AppState) -> AppState): AppState = synchronized(lock) {
        val n = f(_state.value.rollover(todayFn()))
        _state.value = n
        persist(n)
        n
    }

    /** 상태를 바꾸면서 결과값(보상 등)도 함께 받는다 */
    fun <R> updateWith(f: (AppState) -> Pair<AppState, R>): R = synchronized(lock) {
        val (n, r) = f(_state.value.rollover(todayFn()))
        _state.value = n
        persist(n)
        r
    }

    /** 지금까지 바꾼 내용을 바로 파일에 쓴다 */
    fun flush() {
        val n = synchronized(lock) { _state.value }
        write(JSON.encodeToString(AppState.serializer(), n))
    }

    /** 날짜가 바뀌었는지 확인 (앱을 다시 열 때) */
    fun tick() {
        if (_state.value.today != todayFn()) update { it }
    }

    fun exportJson(): String = JSON.encodeToString(AppState.serializer(), value)

    fun importJson(txt: String): Boolean {
        val s = runCatching { JSON.decodeFromString(AppState.serializer(), txt) }.getOrNull() ?: return false
        update { s }
        return true
    }

    fun reset() {
        update { firstRunState(todayFn()) }
    }

    private fun backupFile() = File(file.parentFile, file.name + ".bak")

    private fun persist(s: AppState) {
        val txt = JSON.encodeToString(AppState.serializer(), s)
        if (syncWrites) write(txt) else io.execute { write(txt) }
    }

    private val writeLock = Any()

    private fun write(txt: String) = synchronized(writeLock) {
        runCatching {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(txt)
            if (file.exists()) file.copyTo(backupFile(), overwrite = true)
            if (!tmp.renameTo(file)) {
                file.writeText(txt)
                tmp.delete()
            }
        }
    }

    companion object {
        val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true; allowStructuredMapKeys = true }
    }
}
