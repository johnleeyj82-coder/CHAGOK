package com.zong.lifequest.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.zong.lifequest.domain.Alarm

enum class Haptic { TICK, PRESS, SUCCESS, LEVEL }

enum class Sfx { TAP, TAB, COMPLETE, COIN, LEVEL, STAT, TREE, STREAK, CREATE, REMOVE, ERROR, PERFECT, VICTORY }

/** 폰 상태 점검 (알람 탭) */
data class Health(
    val notifPermission: Boolean = true,
    val exactAlarm: Boolean = true,
    val fullScreen: Boolean = true,
    val batteryExempt: Boolean = true,
    val alarmVolumeZero: Boolean = false,
    val notifListener: Boolean = false,
    val location: Boolean = false,
    /** 다른 앱 위에 표시 (결제 전체 화면을 쓰던 앱 위로 바로 띄울 때) */
    val overlay: Boolean = false,
)

/**
 * 화면 코드가 안드로이드 기능을 쓸 때 거치는 창구.
 * 실제 구현은 MainActivity 에 있다.
 */
interface Platform {
    fun haptic(kind: Haptic)
    fun sfx(s: Sfx)
    fun health(): Health

    fun requestNotifPermission()
    fun openNotifListenerSettings()
    fun openExactAlarmSettings()
    fun openFullScreenSettings()
    fun requestBatteryExempt()
    fun openVolumeSettings()
    fun requestLocation()

    fun rescheduleAlarms()
    fun previewAlarm(a: Alarm)
    /** 내 음악 파일 고르기 → (uri, 이름) */
    fun pickAudioFile(cb: (String, String) -> Unit)
    /** 폰의 알람음 고르기 → (uri, 이름) */
    fun pickSystemTone(current: String?, cb: (String, String) -> Unit)

    fun pickTime(initialMin: Int, cb: (Int) -> Unit)
    fun pickDate(initialDay: Long, cb: (Long) -> Unit)

    fun refreshWeather(force: Boolean)
    fun exportBackup()
    fun importBackup()
    fun toast(msg: String)
    /** Obtainium 이 있으면 열고, 없으면 릴리스 페이지를 연다 */
    fun openUpdate(url: String)
    fun openOverlaySettings() {}
}

val LocalPlatform = staticCompositionLocalOf<Platform> { error("Platform not provided") }
