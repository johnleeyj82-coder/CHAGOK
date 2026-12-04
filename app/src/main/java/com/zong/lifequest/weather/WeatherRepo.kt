package com.zong.lifequest.weather

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import com.zong.lifequest.domain.HourWx
import com.zong.lifequest.domain.Weather
import com.zong.lifequest.domain.placeName
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Open-Meteo (무료, 키 없음)에서 위치 기준 오늘 최저·최고 기온과 비 확률을 받는다.
 * 위치는 '앱 쓰는 동안만' 대략적인 위치면 충분하다.
 */
object WeatherRepo {
    fun hasPermission(ctx: Context) =
        ctx.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun location(ctx: Context, cb: (Location?) -> Unit) {
        if (!hasPermission(ctx)) { cb(null); return }
        val lm = ctx.getSystemService(LocationManager::class.java)
        val last = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
            .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 6 * 3600_000L) { cb(last); return }
        if (Build.VERSION.SDK_INT >= 30 && lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            runCatching {
                lm.getCurrentLocation(LocationManager.NETWORK_PROVIDER, null, ctx.mainExecutor) { loc -> cb(loc ?: last) }
            }.onFailure { cb(last) }
        } else cb(last)
    }

    /** 네트워크를 쓰므로 백그라운드 스레드에서 부른다 */
    fun fetch(ctx: Context, lat: Double, lon: Double): Weather? = runCatching {
        val url = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f".format(Locale.US, lat, lon) +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                "&hourly=temperature_2m,precipitation_probability&timezone=auto&forecast_days=2",
        )
        val c = url.openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        val body = c.inputStream.bufferedReader().use { it.readText() }
        c.disconnect()
        val j = JSONObject(body)
        val daily = j.getJSONObject("daily")
        val lo = daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt()
        val hi = daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt()
        val rain = daily.getJSONArray("precipitation_probability_max").optInt(0, 0)
        val hourly = j.getJSONObject("hourly")
        val times = hourly.getJSONArray("time")
        val temps = hourly.getJSONArray("temperature_2m")
        val probs = hourly.getJSONArray("precipitation_probability")
        val nowH = LocalDateTime.now().hour
        val hours = ArrayList<HourWx>()
        var i = nowH
        while (hours.size < 12 && i < times.length()) {
            val t = LocalDateTime.parse(times.getString(i))
            hours += HourWx("%02d시".format(t.hour), temps.getDouble(i).roundToInt(), probs.optInt(i, 0))
            i += 2
        }
        // 오늘 비가 가장 많이 올 때
        var maxI = 0
        var maxP = -1
        for (h in 0 until minOf(24, probs.length())) if (probs.optInt(h, 0) > maxP) { maxP = probs.optInt(h, 0); maxI = h }
        val whenT = when (maxI) { in 0..5 -> "새벽"; in 6..11 -> "오전"; in 12..17 -> "오후"; in 18..20 -> "저녁"; else -> "밤" }
        Weather(place(ctx, lat, lon), lo, hi, rain, hours, System.currentTimeMillis(), whenT)
    }.getOrNull()

    private fun place(ctx: Context, lat: Double, lon: Double): String = runCatching {
        @Suppress("DEPRECATION")
        val a = Geocoder(ctx, Locale.KOREA).getFromLocation(lat, lon, 1)?.firstOrNull()
        if (a == null) "" else placeName(a.getAddressLine(0), a.adminArea, a.locality, a.subLocality, a.thoroughfare)
    }.getOrDefault("")
}
