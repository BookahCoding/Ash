package com.bookah.ash.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.bookah.ash.data.Kind
import com.bookah.ash.data.LogResult
import com.bookah.ash.data.Purchase
import com.bookah.ash.data.PurchaseMath
import com.bookah.ash.data.PurchaseStore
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
    private val purchaseStore = PurchaseStore(app)
    val purchases: StateFlow<List<Purchase>> = purchaseStore.items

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

    /** Clears smokes and purchases together; undo brings both back. */
    fun clearAll() {
        val snapshot = store.smokes.value
        val bought = purchaseStore.items.value
        store.clear()
        purchaseStore.replaceAll(emptyList())
        show("History cleared") {
            store.replaceAll(snapshot)
            purchaseStore.replaceAll(bought)
        }
    }

    /** Returns an error message, or null when saved. [id] null means a new purchase. */
    fun savePurchase(id: String?, at: Long, kind: Kind, priceText: String, name: String): String? {
        val cents = PurchaseMath.parsePrice(priceText) ?: return "Enter the price, like 11.20."
        if (at > System.currentTimeMillis() + 15_000) return "That time hasn't happened yet."
        if (id == null) {
            val p = purchaseStore.add(at, kind, cents, name)
            show("Added ${PurchaseMath.money(cents)}") { purchaseStore.remove(p.id) }
        } else {
            val old = purchaseStore.get(id) ?: return null
            val updated = old.copy(at = at, kind = kind, cents = cents, name = name.trim(),
                finishedAt = old.finishedAt?.takeIf { it > at && kind == Kind.TOBACCO })
            purchaseStore.update(updated)
            show("Saved") { purchaseStore.update(old) }
        }
        return null
    }

    fun removePurchase(id: String) {
        val removed = purchaseStore.remove(id) ?: return
        show("Purchase removed") { purchaseStore.restore(removed) }
    }

    fun setFinished(id: String, finishedAt: Long?) {
        val old = purchaseStore.get(id) ?: return
        purchaseStore.update(old.copy(finishedAt = finishedAt))
        show(if (finishedAt != null) "Marked finished" else "Marked open") { purchaseStore.update(old) }
    }

    /** Last name and price used for a kind, to pre-fill the form. */
    fun lastOf(kind: Kind): Purchase? =
        purchaseStore.items.value.filter { it.kind == kind }.maxByOrNull { it.at }
}
