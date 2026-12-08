package com.bookah.ash.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.bookah.ash.data.LogResult
import com.bookah.ash.data.Smoke
import com.bookah.ash.data.SmokeMath
import com.bookah.ash.data.SmokeStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId

/** A short message on the log button with a way to take the action back. */
data class Notice(val id: Long, val label: String, val undo: () -> Unit)

class AshViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SmokeStore(app)
    val smokes: StateFlow<List<Smoke>> = store.smokes

    private val _notice = MutableStateFlow<Notice?>(null)
    val notice: StateFlow<Notice?> = _notice.asStateFlow()

    private val _justAdded = MutableStateFlow<String?>(null)
    val justAdded: StateFlow<String?> = _justAdded.asStateFlow()

    private var lastTap = 0L
    private var noticeSeq = 0L

    private fun show(label: String, undo: () -> Unit) {
        _notice.value = Notice(++noticeSeq, label, undo)
    }

    fun dismissNotice(id: Long) {
        if (_notice.value?.id == id) _notice.value = null
    }

    fun undo() {
        val current = _notice.value ?: return
        current.undo()
        _notice.value = null
    }

    /** Returns true when a smoke was logged (taps within 700 ms are ignored). */
    fun logNow(): Boolean {
        val at = System.currentTimeMillis()
        if (at - lastTap < 700) return false
        lastTap = at
        val result = store.logAt(at) as? LogResult.Ok ?: return false
        _justAdded.value = result.smoke.id
        show("Logged ${SmokeMath.formatClock(at, ZoneId.systemDefault())}") {
            store.remove(result.smoke.id)
        }
        return true
    }

    /** Returns an error message, or null when the smoke was added. */
    fun addPast(at: Long): String? {
        return when (val result = store.logAt(at)) {
            LogResult.Future -> "That time hasn't happened yet."
            is LogResult.Ok -> {
                _justAdded.value = result.smoke.id
                show("Added ${SmokeMath.formatWithTime(at, ZoneId.systemDefault())}") {
                    store.remove(result.smoke.id)
                }
                null
            }
        }
    }

    fun remove(id: String) {
        val removed = store.remove(id) ?: return
        show("Removed") { store.restore(removed) }
    }

    fun clearAll() {
        val snapshot = store.smokes.value
        store.clear()
        show("History cleared") { store.replaceAll(snapshot) }
    }
}
