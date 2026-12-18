package com.bookah.ash.data

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

enum class ExportFormat(val key: String, val label: String) {
    JSON("json", "JSON"),
    CSV("csv", "CSV"),
    BOTH("both", "Both");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: BOTH
    }
}

/**
 * Export settings. Nothing here is specific to one server: the destination is any folder the
 * person picks with Android's folder picker (Nextcloud, another cloud app, or the phone itself),
 * and Ash only keeps the permission Android grants for that folder.
 */
data class ExportSettings(
    val folder: Uri?,
    val folderName: String?,
    val everyDays: Int, // 0 = off, 1, 7 or 30
    val format: ExportFormat,
    val keepAll: Boolean,
    val lastAt: Long?,
    val lastError: String?,
) {
    companion object {
        private const val PREFS = "ash-settings"

        fun load(context: Context): ExportSettings {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return ExportSettings(
                folder = p.getString("export-folder", null)?.let(Uri::parse),
                folderName = p.getString("export-folder-name", null),
                everyDays = p.getInt("export-every", 0),
                format = ExportFormat.of(p.getString("export-format", null)),
                keepAll = p.getBoolean("export-keep", true),
                lastAt = p.getLong("export-last-at", 0L).takeIf { it > 0 },
                lastError = p.getString("export-last-error", null),
            )
        }

        fun save(context: Context, s: ExportSettings) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("export-folder", s.folder?.toString())
                .putString("export-folder-name", s.folderName)
                .putInt("export-every", s.everyDays)
                .putString("export-format", s.format.key)
                .putBoolean("export-keep", s.keepAll)
                .putLong("export-last-at", s.lastAt ?: 0L)
                .putString("export-last-error", s.lastError)
                .apply()
        }
    }
}

/** Builds the export files. Pure text, so it is easy to test. */
object ExportFiles {
    private val date = DateTimeFormatter.ISO_LOCAL_DATE
    private val time = DateTimeFormatter.ofPattern("HH:mm:ss")

    fun json(
        smokes: List<Smoke>,
        purchases: List<Purchase>,
        version: String,
        now: Long,
        plan: Plan? = null,
        past: List<PastPlan> = emptyList(),
        days: List<DayRow> = emptyList(),
    ): String {
        val s = JSONArray()
        for (smoke in smokes.sortedBy { it.at }) {
            val o = JSONObject().put("id", smoke.id).put("at", smoke.at)
                .put("time", Instant.ofEpochMilli(smoke.at).toString())
            if (smoke.tags.isNotEmpty()) o.put("tags", JSONArray(smoke.tags))
            if (smoke.note.isNotEmpty()) o.put("note", smoke.note)
            s.put(o)
        }
        val p = JSONArray()
        for (item in purchases.sortedBy { it.at }) {
            val o = JSONObject().put("id", item.id).put("group", item.group).put("at", item.at)
                .put("time", Instant.ofEpochMilli(item.at).toString())
                .put("kind", item.kind.key).put("name", item.name)
                .put("cents", item.cents).put("currency", "EUR")
            if (item.finishedAt != null) o.put("finishedAt", item.finishedAt)
            p.put(o)
        }
        return JSONObject()
            .put("app", "Ash").put("format", 1).put("appVersion", version)
            .put("exportedAt", Instant.ofEpochMilli(now).toString())
            .put("smokes", s).put("purchases", p)
            .put("plan", plan?.let { planJson(it) } ?: JSONObject.NULL)
            .put("pastPlans", JSONArray(past.map { planJson(it.plan).put("until", it.until.toString()) }))
            .put(
                "days",
                JSONArray(
                    days.map { r ->
                        JSONObject().put("date", r.date.toString()).put("smokes", r.smokes)
                            .put("planLimit", r.limit ?: JSONObject.NULL)
                            .put("withinLimit", r.withinLimit ?: JSONObject.NULL)
                            .put("cravingsBeaten", r.cravingsBeaten).put("spentCents", r.spentCents)
                    },
                ),
            )
            .toString(2)
    }

    /** One row per day: smokes, that day's plan limit and how it went. */
    data class DayRow(
        val date: LocalDate,
        val smokes: Int,
        val limit: Int?,
        val cravingsBeaten: Int,
        val spentCents: Long,
    ) {
        val vsLimit: Int? get() = limit?.let { smokes - it }
        val withinLimit: Boolean? get() = limit?.let { smokes <= it }
    }

    fun days(
        smokes: List<Smoke>,
        purchases: List<Purchase>,
        cravings: List<Long>,
        plan: Plan?,
        past: List<PastPlan>,
        today: LocalDate,
        zone: ZoneId,
    ): List<DayRow> {
        val firsts = listOfNotNull(
            smokes.minOfOrNull { it.at }?.let { SmokeMath.localDate(it, zone) },
            purchases.minOfOrNull { it.at }?.let { SmokeMath.localDate(it, zone) },
            plan?.startDate,
            past.minOfOrNull { it.plan.startDate },
        ).filter { !it.isAfter(today) }
        val first = firsts.minOrNull() ?: return emptyList()
        val smokeDays = smokes.groupingBy { SmokeMath.localDate(it.at, zone) }.eachCount()
        val cravingDays = cravings.groupingBy { SmokeMath.localDate(it, zone) }.eachCount()
        val spent = purchases.groupBy { SmokeMath.localDate(it.at, zone) }.mapValues { e -> e.value.sumOf { it.cents } }
        return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }.map { d ->
            DayRow(d, smokeDays[d] ?: 0, PlanMath.dailyLimit(d, plan, past), cravingDays[d] ?: 0, spent[d] ?: 0L)
        }.toList()
    }

    fun daysCsv(rows: List<DayRow>): String = buildString {
        append("date,smokes,plan_limit,vs_limit,within_limit,cravings_beaten,spent_eur\n")
        for (r in rows) {
            append(
                row(
                    r.date.format(date),
                    r.smokes.toString(),
                    r.limit?.toString() ?: "",
                    r.vsLimit?.let { if (it > 0) "+$it" else it.toString() } ?: "",
                    r.withinLimit?.let { if (it) "yes" else "no" } ?: "",
                    r.cravingsBeaten.toString(),
                    if (r.spentCents > 0) PurchaseMath.priceText(r.spentCents) else "",
                ),
            )
        }
    }

    fun smokesCsv(smokes: List<Smoke>, zone: ZoneId): String = buildString {
        append("date,time,reasons,note\n")
        for (smoke in smokes.sortedBy { it.at }) {
            val t = Instant.ofEpochMilli(smoke.at).atZone(zone)
            append(row(t.format(date), t.format(time), smoke.tags.joinToString("; "), smoke.note))
        }
    }

    fun purchasesCsv(purchases: List<Purchase>, zone: ZoneId): String = buildString {
        append("date,time,visit,item,name,price_eur,finished\n")
        for (p in purchases.sortedWith(compareBy({ it.at }, { it.kind.ordinal }))) {
            val t = Instant.ofEpochMilli(p.at).atZone(zone)
            val finished = p.finishedAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().format(date) } ?: ""
            append(
                row(t.format(date), t.format(time), p.group.take(8), p.kind.label, p.name,
                    PurchaseMath.priceText(p.cents), finished),
            )
        }
    }

    private fun planJson(p: Plan) = JSONObject()
        .put("start", p.startDate.toString()).put("taperDays", p.taperDays)
        .put("baseline", p.baseline).put("quit", p.quitDate.toString())

    private fun row(vararg cells: String) = cells.joinToString(",") { csv(it) } + "\n"

    fun csv(cell: String): String =
        if (cell.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + cell.replace("\"", "\"\"") + "\""
        else cell
}

/** Writes the export into the chosen folder. */
object Exporter {
    /** Returns null on success, or a short reason it failed. */
    suspend fun run(context: Context, version: String): String? = withContext(Dispatchers.IO) {
        val settings = ExportSettings.load(context)
        val error = try {
            write(context, settings, version)
        } catch (e: Exception) {
            "Couldn't write the export (${e.javaClass.simpleName})."
        }
        ExportSettings.save(
            context,
            settings.copy(lastAt = if (error == null) System.currentTimeMillis() else settings.lastAt, lastError = error),
        )
        error
    }

    private fun write(context: Context, settings: ExportSettings, version: String): String? {
        val folderUri = settings.folder ?: return "Choose a folder first."
        val folder = DocumentFile.fromTreeUri(context, folderUri)
        if (folder == null || !folder.canWrite()) return "Ash can't write to that folder any more. Choose it again."
        val smokes = SmokeStore.get(context).smokes.value
        val purchases = PurchaseStore.get(context).items.value
        val planStore = PlanStore.get(context)
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val days = ExportFiles.days(
            smokes, purchases, planStore.cravings.value, planStore.plan.value, planStore.past.value,
            LocalDate.now(zone), zone,
        )
        val suffix = if (settings.keepAll) "-" + LocalDate.now(zone).format(DateTimeFormatter.ISO_LOCAL_DATE) else ""

        val files = buildList {
            if (settings.format != ExportFormat.CSV) {
                add(Triple("ash-export$suffix.json", "application/json", ExportFiles.json(smokes, purchases, version, now, planStore.plan.value, planStore.past.value, days)))
            }
            if (settings.format != ExportFormat.JSON) {
                add(Triple("ash-days$suffix.csv", "text/csv", ExportFiles.daysCsv(days)))
                add(Triple("ash-smokes$suffix.csv", "text/csv", ExportFiles.smokesCsv(smokes, zone)))
                add(Triple("ash-purchases$suffix.csv", "text/csv", ExportFiles.purchasesCsv(purchases, zone)))
            }
        }
        for ((name, mime, text) in files) {
            val target = folder.findFile(name) ?: folder.createFile(mime, name)
                ?: return "Couldn't create $name in that folder."
            val out = context.contentResolver.openOutputStream(target.uri, "wt")
                ?: return "Couldn't open $name for writing."
            out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        }
        return null
    }
}

class ExportWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val version = inputData.getString("version") ?: "?"
        val error = Exporter.run(applicationContext, version)
        return when {
            error == null -> Result.success()
            runAttemptCount < 3 -> Result.retry()
            else -> Result.failure()
        }
    }
}

object ExportSchedule {
    private const val NAME = "ash-export"

    /** Starts, changes or stops the repeating export to match the settings. */
    fun apply(context: Context, version: String) {
        val s = ExportSettings.load(context)
        val wm = WorkManager.getInstance(context)
        if (s.folder == null || s.everyDays <= 0) {
            wm.cancelUniqueWork(NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<ExportWorker>(s.everyDays.toLong(), TimeUnit.DAYS)
            .setInputData(androidx.work.workDataOf("version" to version))
            .build()
        wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
