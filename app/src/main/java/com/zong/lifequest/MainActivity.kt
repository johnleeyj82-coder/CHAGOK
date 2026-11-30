package com.zong.lifequest

import android.Manifest
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.SoundPool
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import com.zong.lifequest.alarm.AlarmActivity
import com.zong.lifequest.alarm.AlarmScheduler
import com.zong.lifequest.domain.Alarm
import com.zong.lifequest.notify.PayListenerService
import com.zong.lifequest.ui.Haptic
import com.zong.lifequest.ui.Health
import com.zong.lifequest.ui.LifeQuestRoot
import com.zong.lifequest.ui.LocalPlatform
import com.zong.lifequest.ui.Platform
import com.zong.lifequest.ui.Sfx
import com.zong.lifequest.ui.Sheet
import com.zong.lifequest.ui.Tab
import com.zong.lifequest.ui.UiState
import com.zong.lifequest.ui.theme.LifeQuestTheme
import com.zong.lifequest.weather.WeatherRepo
import java.time.LocalDate
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private lateinit var ui: UiState
    private val store get() = LifeQuestApp.store(this)
    private val io = Executors.newSingleThreadExecutor()

    private var audioCb: ((String, String) -> Unit)? = null
    private var toneCb: ((String, String) -> Unit)? = null

    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        ui.resumeTick++
        platform.refreshWeather(true)
    }
    private val audioLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            audioCb?.invoke(uri.toString(), displayName(uri))
        }
    }
    private val toneLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        @Suppress("DEPRECATION")
        val uri: Uri? = r.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        if (uri != null) {
            val name = runCatching { RingtoneManager.getRingtone(this, uri).getTitle(this) }.getOrDefault("알람음")
            toneCb?.invoke(uri.toString(), name)
        }
    }
    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            contentResolver.openOutputStream(uri)?.use { it.write(store.exportJson().toByteArray()) }
            ui.toast("백업 파일을 저장했어요")
        }.onFailure { ui.toast("저장하지 못했어요") }
    }
    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val txt = runCatching { contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
            if (txt != null && store.importJson(txt)) {
                AlarmScheduler.scheduleAll(this)
                ui.toast("백업을 불러왔어요")
            } else ui.toast("이 파일은 불러올 수 없어요")
        }
    }

    private val soundPool by lazy {
        SoundPool.Builder().setMaxStreams(4)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .build()
    }
    private val sfxIds = HashMap<Sfx, Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ui = UiState(store)
        handleIntent(intent)
        setContent {
            LifeQuestTheme {
                CompositionLocalProvider(LocalPlatform provides platform) {
                    LifeQuestRoot(ui)
                }
            }
        }
        firstRun()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        store.tick()
        ui.resumeTick++
        AlarmScheduler.scheduleReminder(this)
        checkUpdate()
    }

    private var lastUpdateCheck = 0L

    /**
     * 앱을 열 때마다 새 버전이 있는지 본다.
     * 화면을 잠깐 껐다 켜는 것까지 매번 묻지 않게 1분 안의 재확인은 건너뛴다 (GitHub 무료 한도: 시간당 60번).
     * 실패하면 조용히 넘어간다.
     */
    private fun checkUpdate() {
        val now = System.currentTimeMillis()
        if (now - lastUpdateCheck < 60_000L) return
        lastUpdateCheck = now
        val mine = runCatching {
            val pi = packageManager.getPackageInfo(packageName, 0)
            if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt() else @Suppress("DEPRECATION") pi.versionCode
        }.getOrDefault(Int.MAX_VALUE)
        io.execute {
            val u = com.zong.lifequest.update.Updater.latest()
            if (u != null && u.code > mine) runOnUiThread { ui.update = u }
        }
    }

    private fun handleIntent(i: Intent?) {
        i ?: return
        when (i.getStringExtra(EXTRA_TAB)) {
            "home" -> ui.tab = Tab.HOME
            "alarm" -> ui.tab = Tab.ALARM
            "book" -> ui.tab = Tab.BOOK
            "settle" -> { ui.tab = Tab.HOME; ui.sheet = Sheet.Settle }
        }
        val from = i.getBooleanExtra(EXTRA_FROM_NOTICE, false)
        val pay = i.getLongExtra(EXTRA_PAY, -1)
        if (pay >= 0) {
            ui.tab = Tab.BOOK
            ui.open(Sheet.Pay(pay, from))
            getSystemService(NotificationManager::class.java).cancel(com.zong.lifequest.notify.Notifier.payNotifId(pay))
        }
        val inc = i.getLongExtra(EXTRA_INCOME, -1)
        if (inc >= 0) {
            ui.tab = Tab.BOOK
            ui.open(Sheet.Income(inc, from))
            getSystemService(NotificationManager::class.java).cancel(com.zong.lifequest.notify.Notifier.payNotifId(inc))
        }
        i.removeExtra(EXTRA_PAY); i.removeExtra(EXTRA_INCOME); i.removeExtra(EXTRA_TAB)
    }

    private fun firstRun() {
        if (store.value.settings.onboarded) return
        store.update { it.copy(settings = it.settings.copy(onboarded = true), inbox = it.inbox + listOf(
            "차곡에 오신 걸 환영해요. 예시 퀘스트와 목표가 들어 있어요",
            "알람 탭 아래 점검 목록에서 권한을 켜 두면 알람이 꼭 울려요",
        )) }
        if (Build.VERSION.SDK_INT >= 33) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun displayName(uri: Uri): String = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: "내 음악"

    private fun vibrator(): Vibrator =
        if (Build.VERSION.SDK_INT >= 31) (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        else @Suppress("DEPRECATION") (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)

    private fun notifListenerOn(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        val me = ComponentName(this, PayListenerService::class.java).flattenToString()
        return flat.split(":").any { it == me }
    }

    val platform: Platform = object : Platform {
        override fun haptic(kind: Haptic) {
            if (!store.value.settings.haptics) return
            val v = vibrator()
            runCatching {
                val e = if (Build.VERSION.SDK_INT >= 29) when (kind) {
                    Haptic.TICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                    Haptic.PRESS -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                    Haptic.SUCCESS -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
                    Haptic.LEVEL -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                } else VibrationEffect.createOneShot(if (kind == Haptic.TICK) 10 else 30, VibrationEffect.DEFAULT_AMPLITUDE)
                v.vibrate(e)
            }
        }

        override fun sfx(s: Sfx) {
            if (!store.value.settings.sfx) return
            val res = when (s) {
                Sfx.TAP -> R.raw.sfx_tap
                Sfx.TAB -> R.raw.sfx_tab
                Sfx.COMPLETE -> R.raw.sfx_complete
                Sfx.COIN -> R.raw.sfx_coin
                Sfx.LEVEL -> R.raw.sfx_level
                Sfx.STAT -> R.raw.sfx_stat
                Sfx.TREE -> R.raw.sfx_tree
                Sfx.STREAK -> R.raw.sfx_streak
                Sfx.CREATE -> R.raw.sfx_create
                Sfx.REMOVE -> R.raw.sfx_remove
                Sfx.ERROR -> R.raw.sfx_error
                Sfx.PERFECT -> R.raw.sfx_perfect
                Sfx.VICTORY -> R.raw.sfx_victory
            }
            val id = sfxIds[s]
            if (id == null) {
                val nid = soundPool.load(this@MainActivity, res, 1)
                sfxIds[s] = nid
                soundPool.setOnLoadCompleteListener { sp, sid, ok -> if (ok == 0 && sid == nid) sp.play(sid, 0.8f, 0.8f, 1, 0, 1f) }
            } else soundPool.play(id, 0.8f, 0.8f, 1, 0, 1f)
        }

        override fun health(): Health {
            val nm = getSystemService(NotificationManager::class.java)
            val am = getSystemService(AudioManager::class.java)
            val pm = getSystemService(PowerManager::class.java)
            return Health(
                notifPermission = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
                exactAlarm = AlarmScheduler.canExact(this@MainActivity),
                fullScreen = Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent(),
                batteryExempt = pm.isIgnoringBatteryOptimizations(packageName),
                alarmVolumeZero = am.getStreamVolume(AudioManager.STREAM_ALARM) == 0,
                notifListener = notifListenerOn(),
                location = WeatherRepo.hasPermission(this@MainActivity),
                overlay = Settings.canDrawOverlays(this@MainActivity),
            )
        }

        override fun requestNotifPermission() {
            if (Build.VERSION.SDK_INT >= 33) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        }

        override fun openNotifListenerSettings() {
            runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            Toast.makeText(this@MainActivity, "목록에서 차곡을 켜 주세요", Toast.LENGTH_LONG).show()
        }

        override fun openExactAlarmSettings() {
            if (Build.VERSION.SDK_INT >= 31) runCatching {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            }
        }

        override fun openOverlaySettings() {
            runCatching { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }
        }

        override fun openFullScreenSettings() {
            if (Build.VERSION.SDK_INT >= 34) runCatching {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
            }
        }

        @android.annotation.SuppressLint("BatteryLife")
        override fun requestBatteryExempt() {
            runCatching {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            }.onFailure { runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
        }

        override fun openVolumeSettings() {
            val am = getSystemService(AudioManager::class.java)
            runCatching { am.adjustStreamVolume(AudioManager.STREAM_ALARM, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI) }
            if (am.getStreamVolume(AudioManager.STREAM_ALARM) == 0) runCatching { startActivity(Intent(Settings.ACTION_SOUND_SETTINGS)) }
        }

        override fun requestLocation() {
            if (WeatherRepo.hasPermission(this@MainActivity)) refreshWeather(true)
            else permLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        override fun rescheduleAlarms() {
            AlarmScheduler.scheduleAll(this@MainActivity)
        }

        override fun previewAlarm(a: Alarm) {
            AlarmActivity.previewAlarm = a
            startActivity(Intent(this@MainActivity, AlarmActivity::class.java).putExtra(AlarmActivity.EXTRA_PREVIEW, true))
        }

        override fun pickAudioFile(cb: (String, String) -> Unit) {
            audioCb = cb
            audioLauncher.launch(arrayOf("audio/*"))
        }

        override fun pickSystemTone(current: String?, cb: (String, String) -> Unit) {
            toneCb = cb
            val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "알람음")
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            current?.let { i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it)) }
            runCatching { toneLauncher.launch(i) }
        }

        override fun pickTime(initialMin: Int, cb: (Int) -> Unit) {
            TimePickerDialog(this@MainActivity, android.R.style.Theme_DeviceDefault_Dialog, { _, h, m -> cb(h * 60 + m) }, initialMin / 60, initialMin % 60, true).show()
        }

        override fun pickDate(initialDay: Long, cb: (Long) -> Unit) {
            val d = LocalDate.ofEpochDay(initialDay)
            DatePickerDialog(this@MainActivity, android.R.style.Theme_DeviceDefault_Dialog, { _, y, mo, dd -> cb(LocalDate.of(y, mo + 1, dd).toEpochDay()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
        }

        override fun refreshWeather(force: Boolean) {
            val w = store.value.weather
            if (!force && w != null && System.currentTimeMillis() - w.fetchedAt < 60 * 60_000L && LocalDate.now().toEpochDay() == com.zong.lifequest.domain.millisToDay(w.fetchedAt)) return
            if (!WeatherRepo.hasPermission(this@MainActivity)) return
            WeatherRepo.location(this@MainActivity) { loc ->
                if (loc == null) { if (force) ui.toast("위치를 아직 못 찾았어요"); return@location }
                io.execute {
                    val nw = WeatherRepo.fetch(this@MainActivity, loc.latitude, loc.longitude)
                    if (nw != null) store.update { it.copy(weather = nw) }
                    else if (force) runOnUiThread { ui.toast("날씨를 불러오지 못했어요") }
                }
            }
        }

        override fun openUpdate(url: String) {
            val launch = com.zong.lifequest.update.Updater.OBTAINIUM.firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it) }
            val i = launch ?: Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
            runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }

        override fun exportBackup() {
            exportLauncher.launch("lifequest-backup-${LocalDate.now()}.json")
        }

        override fun importBackup() {
            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }

        override fun toast(msg: String) = ui.toast(msg)
    }

    companion object {
        const val EXTRA_TAB = "tab"
        const val EXTRA_PAY = "pay"
        const val EXTRA_INCOME = "income"
        const val EXTRA_FROM_NOTICE = "from_notice"

        @Suppress("unused")
        private fun alarmManager(ctx: Context) = ctx.getSystemService(AlarmManager::class.java)
    }
}
