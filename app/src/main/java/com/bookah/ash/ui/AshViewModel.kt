package com.bookah.ash.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bookah.ash.BuildConfig
import com.bookah.ash.data.UpdateChecker
import com.bookah.ash.data.UpdateResult
import kotlinx.coroutines.launch
import com.bookah.ash.data.ItemDraft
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

/** One line of the purchase form as typed. */
data class FormLine(val id: String?, val kind: Kind, val price: String, val name: String)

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

    private val _update = MutableStateFlow<UpdateResult.Available?>(null)
    /** A newer release found by the check that runs once when the app opens. */
    val update: StateFlow<UpdateResult.Available?> = _update.asStateFlow()

    init {
        viewModelScope.launch {
            val result = UpdateChecker.check(BuildConfig.VERSION_CODE)
            if (result is UpdateResult.Available) _update.value = result
        }
    }

    fun dismissUpdate() {
        _update.value = null
    }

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

    /**
     * Saves one shop visit. [group] null means a new purchase. Each line is
     * (existing item id or null, kind, price text, name). Returns an error message, or null.
     */
    fun saveBasket(group: String?, at: Long, lines: List<FormLine>): String? {
        if (lines.isEmpty()) return "Add at least one item."
        if (at > System.currentTimeMillis() + 15_000) return "That time hasn't happened yet."
        val drafts = lines.map { line ->
            val cents = PurchaseMath.parsePrice(line.price)
                ?: return "Enter a price for ${line.kind.label.lowercase()}, like 11.20."
            ItemDraft(line.id, line.kind, cents, line.name)
        }
        val total = PurchaseMath.money(drafts.sumOf { it.cents })
        if (group == null) {
            val g = purchaseStore.addBasket(at, drafts)
            show("Added $total") { purchaseStore.removeBasket(g) }
        } else {
            val before = purchaseStore.basket(group)
            purchaseStore.replaceBasket(group, at, drafts)
            show("Saved $total") { purchaseStore.restoreBasket(group, before) }
        }
        return null
    }

    fun removeBasket(group: String) {
        val removed = purchaseStore.removeBasket(group)
        if (removed.isEmpty()) return
        show("Purchase removed") { purchaseStore.restoreBasket(group, removed) }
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
