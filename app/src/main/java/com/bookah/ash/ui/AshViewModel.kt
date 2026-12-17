package com.bookah.ash.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bookah.ash.BuildConfig
import com.bookah.ash.data.ExportSchedule
import com.bookah.ash.data.ExportSettings
import com.bookah.ash.data.Exporter
import com.bookah.ash.data.UpdateChecker
import com.bookah.ash.data.UpdateResult
import com.bookah.ash.widget.AshWidgetProvider
import kotlinx.coroutines.launch
import com.bookah.ash.data.ItemDraft
import com.bookah.ash.data.Kind
import com.bookah.ash.data.Plan
import com.bookah.ash.data.PlanStore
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
    private val store = SmokeStore.get(app)
    val smokes: StateFlow<List<Smoke>> = store.smokes
    private val purchaseStore = PurchaseStore.get(app)
    val purchases: StateFlow<List<Purchase>> = purchaseStore.items

    private val _notice = MutableStateFlow<Notice?>(null)
    val notice: StateFlow<Notice?> = _notice.asStateFlow()

    private val _justAdded = MutableStateFlow<String?>(null)
    val justAdded: StateFlow<String?> = _justAdded.asStateFlow()

    private val planStore = PlanStore.get(app)
    val plan: StateFlow<Plan?> = planStore.plan
    val cravings: StateFlow<List<Long>> = planStore.cravings
    val myReasons: StateFlow<List<String>> = planStore.reasons
    val quitLine: StateFlow<String> = planStore.quitLine

    fun startPlan(plan: Plan) {
        val before = planStore.plan.value
        planStore.setPlan(plan)
        show(if (plan.taperDays == 0) "Quit day set" else "Plan started") { planStore.setPlan(before) }
    }

    fun endPlan() {
        val before = planStore.plan.value ?: return
        planStore.setPlan(null)
        show("Plan ended") { planStore.setPlan(before) }
    }

    /** A craving ridden out without smoking. */
    fun cravingBeaten() {
        val at = System.currentTimeMillis()
        planStore.addCraving(at)
        show("Craving beaten") { planStore.removeCraving(at) }
    }

    fun setMyReasons(list: List<String>) = planStore.setReasons(list.map { it.trim() }.filter { it.isNotEmpty() })

    fun setQuitLine(number: String) = planStore.setQuitLine(number)

    private val _update = MutableStateFlow<UpdateResult.Available?>(null)
    /** A newer release found by the check that runs once when the app opens. */
    val update: StateFlow<UpdateResult.Available?> = _update.asStateFlow()

    private val _export = MutableStateFlow(ExportSettings.load(app))
    val export: StateFlow<ExportSettings> = _export.asStateFlow()
    private val _exporting = MutableStateFlow(false)
    val exporting: StateFlow<Boolean> = _exporting.asStateFlow()

    /** Saves export settings and (re)schedules the repeating export. */
    fun updateExport(change: (ExportSettings) -> ExportSettings) {
        val next = change(ExportSettings.load(getApplication()))
        ExportSettings.save(getApplication(), next)
        _export.value = next
        ExportSchedule.apply(getApplication(), BuildConfig.VERSION_NAME)
    }

    fun exportNow() {
        if (_exporting.value) return
        _exporting.value = true
        viewModelScope.launch {
            Exporter.run(getApplication(), BuildConfig.VERSION_NAME)
            _export.value = ExportSettings.load(getApplication())
            _exporting.value = false
        }
    }

    init {
        ExportSchedule.apply(app, BuildConfig.VERSION_NAME)
        viewModelScope.launch {
            val result = UpdateChecker.check(BuildConfig.VERSION_CODE)
            if (result is UpdateResult.Available) _update.value = result
        }
    }

    fun dismissUpdate() {
        _update.value = null
    }

    private val settings = app.getSharedPreferences("ash-settings", android.content.Context.MODE_PRIVATE)
    private val _askReason = MutableStateFlow(settings.getBoolean("ask-reason", true))
    /** Whether "What's going on?" opens after logging a smoke. */
    val askReason: StateFlow<Boolean> = _askReason.asStateFlow()

    private val _dayEnd = MutableStateFlow(settings.getInt("day-end-hour", 23))
    /** Hour the day ends for plan spacing (0-23; hours before 6 mean after midnight). */
    val dayEndHour: StateFlow<Int> = _dayEnd.asStateFlow()

    fun setDayEndHour(hour: Int) {
        _dayEnd.value = hour
        settings.edit().putInt("day-end-hour", hour).apply()
    }

    fun setAskReason(on: Boolean) {
        _askReason.value = on
        settings.edit().putBoolean("ask-reason", on).apply()
    }

    /** [quiet] skips the undo notice (right after logging, Undo should still undo the log). */
    fun setReason(id: String, tags: List<String>, note: String, quiet: Boolean = false) {
        val before = smokes.value.firstOrNull { it.id == id } ?: return
        if (before.tags == tags && before.note == note.trim()) return
        store.setReason(id, tags, note)
        if (quiet) return
        show(if (tags.isEmpty() && note.isBlank()) "Reason cleared" else "Saved") {
            store.setReason(id, before.tags, before.note)
        }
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

    // Declared last, after every flow it watches has been created.
    init {
        // Keep the home-screen widget in step with the log, the plan and the day-end setting.
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(store.smokes, planStore.plan, _dayEnd) { a, b, c -> Triple(a, b, c) }
                .collect { AshWidgetProvider.refresh(getApplication()) }
        }
    }
}
