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
class SmokeStore private constructor(context: Context) {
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

    fun setReason(id: String, tags: List<String>, note: String) {
        save(_smokes.value.map { if (it.id == id) it.copy(tags = tags, note = note.trim()) else it })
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
            val o = JSONObject().put("id", smoke.id).put("at", smoke.at)
            if (smoke.tags.isNotEmpty()) o.put("tags", JSONArray(smoke.tags))
            if (smoke.note.isNotEmpty()) o.put("note", smoke.note)
            array.put(o)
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
                val tagArray = obj.optJSONArray("tags")
                val tags = if (tagArray == null) emptyList()
                else (0 until tagArray.length()).map { tagArray.optString(it) }.filter { it.isNotBlank() }
                Smoke(id, at, tags, obj.optString("note"))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }


    companion object {
        @Volatile private var shared: SmokeStore? = null

        /** One instance per process, so the app, widget and export all see the same data. */
        fun get(context: Context): SmokeStore =
            shared ?: synchronized(this) { shared ?: SmokeStore(context.applicationContext).also { shared = it } }
        private const val KEY = "ash-smokes-v1"
    }
}
