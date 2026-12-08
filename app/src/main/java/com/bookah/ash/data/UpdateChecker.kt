package com.bookah.ash.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateResult {
    data class Available(val version: String, val apkUrl: String, val pageUrl: String) : UpdateResult
    data object UpToDate : UpdateResult
    data class Failed(val message: String) : UpdateResult
}

/** Looks at the latest GitHub release of BookahCoding/Ash. Tags are "v1.0.<versionCode>". */
object UpdateChecker {
    private const val LATEST = "https://api.github.com/repos/BookahCoding/Ash/releases/latest"

    suspend fun check(currentCode: Int): UpdateResult = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(LATEST).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            try {
                if (conn.responseCode == 404) return@withContext UpdateResult.Failed("No releases yet.")
                if (conn.responseCode != 200) {
                    return@withContext UpdateResult.Failed("GitHub answered ${conn.responseCode}.")
                }
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val tag = json.optString("tag_name")
                val code = tag.substringAfterLast('.').toIntOrNull()
                    ?: return@withContext UpdateResult.Failed("Unexpected release tag $tag.")
                if (code <= currentCode) return@withContext UpdateResult.UpToDate
                val assets = json.optJSONArray("assets")
                var apk: String? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.optString("name").endsWith(".apk")) {
                            apk = a.optString("browser_download_url")
                            break
                        }
                    }
                }
                val page = json.optString("html_url")
                UpdateResult.Available(tag.removePrefix("v"), apk ?: page, page)
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            UpdateResult.Failed("Couldn't reach GitHub. Check the connection.")
        }
    }
}
