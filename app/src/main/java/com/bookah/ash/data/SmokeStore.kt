package com.bookah.ash.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

sealed interface LogResult {
    data class Ok(val smoke: Smoke) : LogResult
    data object Future : LogResult
}

/**
 * The saved log. Kept in the app's private storage on this phone only
 * (SharedPreferences, key "ash-smokes-v1" — same shape as the web version).
 */
class SmokeStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("ash", Context.MODE_PRIVATE)

    private val _smokes = MutableStateFlow(load())
    val smokes: StateFlow<List<Smoke>> = _smokes.asStateFlow()

    fun logAt(at: Long): LogResult {
        if (at > System.currentTimeMillis() + 15_000) return LogResult.Future
        val smoke = Smoke(UUID.randomUUID().toString(), at)
        save(_smokes.value + smoke)
        return LogResult.Ok(smoke)
    }

    fun remove(id: String): Smoke? {
        val found = _smokes.value.firstOrNull { it.id == id } ?: return null
        save(_smokes.value.filterNot { it.id == id })
        return found
    }

    fun restore(smoke: Smoke) {
        if (_smokes.value.any { it.id == smoke.id }) return
        save(_smokes.value + smoke)
    }

    fun replaceAll(smokes: List<Smoke>) = save(smokes)

    fun clear() = save(emptyList())

    private fun save(list: List<Smoke>) {
        _smokes.value = list
        val array = JSONArray()
        for (smoke in list) {
            array.put(JSONObject().put("id", smoke.id).put("at", smoke.at))
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private fun load(): List<Smoke> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").ifEmpty { return@mapNotNull null }
                val at = obj.optLong("at", -1L).takeIf { it > 0 } ?: return@mapNotNull null
                Smoke(id, at)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val KEY = "ash-smokes-v1"
    }
}
