package com.zong.lifequest.update

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** 새 버전 정보. code 는 빌드 번호(= versionCode) */
data class UpdateInfo(val code: Int, val name: String, val url: String)

/**
 * GitHub 릴리스에서 최신 버전을 확인한다 (공개 저장소라 토큰 없이).
 * 실패하면 조용히 null. 저장소가 비공개면 404 라서 null 이 된다.
 */
object Updater {
    /** 저장소 이름을 바꿔도 찾을 수 있게 새 이름부터 차례로 본다 (GitHub 은 옛 이름을 새 이름으로 이어 준다) */
    val REPOS = listOf("johnleeyj82-coder/chagok", "johnleeyj82-coder/life-quest")
    val PAGE = "https://github.com/${REPOS.first()}/releases/latest"
    val OBTAINIUM = listOf("dev.imranr.obtainium", "dev.imranr.obtainium.fdroid")

    fun latest(): UpdateInfo? = REPOS.firstNotNullOfOrNull { latest(it) }

    private fun latest(repo: String): UpdateInfo? = runCatching {
        val c = URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("User-Agent", "Chagok-app")
        try {
            if (c.responseCode != 200) return null
            val j = JSONObject(c.inputStream.bufferedReader().readText())
            val tag = j.optString("tag_name")
            val code = tag.substringAfterLast('.').toIntOrNull() ?: return null
            UpdateInfo(code, tag.removePrefix("v"), j.optString("html_url", PAGE))
        } finally {
            c.disconnect()
        }
    }.getOrNull()
}
