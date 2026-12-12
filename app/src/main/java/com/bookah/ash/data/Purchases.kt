package com.bookah.ash.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

enum class Kind(val key: String, val label: String) {
    TOBACCO("tobacco", "Tobacco"),
    PAPERS("papers", "Papers"),
    FILTERS("filters", "Filters"),
    OTHER("other", "Other");

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: OTHER
    }
}

/**
 * One item bought. Items bought together share a [group] (one shop visit) and its time.
 * [cents] is the item's price in euro cents. [finishedAt] is set when Chris taps
 * "Finished it" on the current tobacco; otherwise a tobacco counts as finished when the
 * next tobacco is bought.
 */
data class Purchase(
    val id: String,
    val at: Long,
    val kind: Kind,
    val cents: Long,
    val name: String,
    val finishedAt: Long? = null,
    val group: String = id,
)

/** One shop visit: the items bought together. */
data class Basket(val group: String, val at: Long, val items: List<Purchase>) {
    val total: Long get() = items.sumOf { it.cents }
}

/** One line of the purchase form. [id] is set for an item that already exists. */
data class ItemDraft(val id: String?, val kind: Kind, val cents: Long, val name: String)

/** How one tobacco purchase was used. [end] is null while it is still open. */
data class TobaccoUse(
    val purchase: Purchase,
    val end: Long?,
    val smokes: Int,
    val days: Double,
) {
    val open get() = end == null
    val centsPerSmoke: Double? get() = if (smokes > 0) purchase.cents.toDouble() / smokes else null
}

data class Outlook(
    val avgDays: Double,
    val avgSmokes: Int,
    val runOutAt: Long,
    val basedOn: Int,
)

data class Spending(
    val thisMonth: Long,
    val thisYear: Long,
    val total: Long,
    val avgPerMonth: Long,
    val centsPerSmoke: Double?,
    val perYear: Long?,
)

data class MonthGroup(val month: YearMonth, val label: String, val total: Long, val baskets: List<Basket>)

object PurchaseMath {
    private const val DAY = 86_400_000.0
    private val locale = Locale.ENGLISH
    private val monthShort = DateTimeFormatter.ofPattern("MMM", locale)
    private val monthLong = DateTimeFormatter.ofPattern("MMMM yyyy", locale)

    fun uses(purchases: List<Purchase>, smokes: List<Smoke>, now: Long): List<TobaccoUse> {
        val tobacco = purchases.filter { it.kind == Kind.TOBACCO }.sortedBy { it.at }
        return tobacco.mapIndexed { i, p ->
            val next = tobacco.getOrNull(i + 1)?.at
            val end = listOfNotNull(p.finishedAt, next).minOrNull()
            val stop = end ?: now
            TobaccoUse(
                purchase = p,
                end = end,
                smokes = smokes.count { it.at >= p.at && it.at < stop },
                days = maxOf(0.0, (stop - p.at) / DAY),
            )
        }
    }

    /** Current tobacco, if the latest one is still open. */
    fun current(uses: List<TobaccoUse>): TobaccoUse? = uses.lastOrNull()?.takeIf { it.open }

    /** Average of the last three finished tobaccos (at least a few hours long). */
    fun outlook(uses: List<TobaccoUse>): Outlook? {
        val current = current(uses) ?: return null
        val done = uses.filter { !it.open && it.days >= 0.25 }.takeLast(3)
        if (done.isEmpty()) return null
        val avgDays = done.sumOf { it.days } / done.size
        val avgSmokes = Math.round(done.sumOf { it.smokes }.toDouble() / done.size).toInt()
        return Outlook(avgDays, avgSmokes, current.purchase.at + (avgDays * DAY).toLong(), done.size)
    }

    fun spending(purchases: List<Purchase>, smokes: List<Smoke>, today: LocalDate, zone: ZoneId, now: Long): Spending {
        if (purchases.isEmpty()) return Spending(0, 0, 0, 0, null, null)
        fun month(p: Purchase) = YearMonth.from(SmokeMath.localDate(p.at, zone))
        val thisMonth = YearMonth.from(today)
        val total = purchases.sumOf { it.cents }
        val first = purchases.minOf { it.at }
        val firstMonth = YearMonth.from(SmokeMath.localDate(first, zone))
        val months = maxOf(1L, ChronoUnit.MONTHS.between(firstMonth, thisMonth) + 1)
        val smokesSince = smokes.count { it.at >= first }
        val spanDays = (now - first) / DAY
        val window = minOf(90.0, spanDays)
        val perYear = if (spanDays >= 14) {
            val from = now - (window * DAY).toLong()
            val recent = purchases.filter { it.at >= from }.sumOf { it.cents }
            Math.round(recent / window * 365)
        } else {
            null
        }
        return Spending(
            thisMonth = purchases.filter { month(it) == thisMonth }.sumOf { it.cents },
            thisYear = purchases.filter { SmokeMath.localDate(it.at, zone).year == today.year }.sumOf { it.cents },
            total = total,
            avgPerMonth = total / months,
            centsPerSmoke = if (smokesSince > 0) total.toDouble() / smokesSince else null,
            perYear = perYear,
        )
    }

    /** Spending per month, oldest first, ending with the current month. */
    fun monthSeries(purchases: List<Purchase>, months: Int, today: LocalDate, zone: ZoneId): List<DayBar> {
        val now = YearMonth.from(today)
        val sums = HashMap<YearMonth, Long>()
        for (p in purchases) {
            val m = YearMonth.from(SmokeMath.localDate(p.at, zone))
            sums[m] = (sums[m] ?: 0) + p.cents
        }
        return (months - 1 downTo 0).map { back ->
            val m = now.minusMonths(back.toLong())
            DayBar(
                date = m.atDay(1),
                label = m.format(monthShort),
                full = m.format(monthLong),
                count = (sums[m] ?: 0).toInt(),
                isToday = m == now,
            )
        }
    }

    fun baskets(purchases: List<Purchase>): List<Basket> =
        purchases.groupBy { it.group }
            .map { (g, items) -> Basket(g, items.minOf { it.at }, items.sortedBy { it.kind.ordinal }) }
            .sortedByDescending { it.at }

    fun groups(purchases: List<Purchase>, zone: ZoneId): List<MonthGroup> =
        baskets(purchases)
            .groupBy { YearMonth.from(SmokeMath.localDate(it.at, zone)) }
            .map { (m, list) -> MonthGroup(m, m.format(monthLong), list.sumOf { it.total }, list) }

    /** "€11.20", or "€11" for whole euros when [short]. */
    fun money(cents: Long, short: Boolean = false): String =
        if (short && cents % 100 == 0L) "€${cents / 100}"
        else "€%d.%02d".format(locale, cents / 100, kotlin.math.abs(cents % 100))

    fun moneyPerSmoke(cents: Double): String = money(Math.round(cents))

    /** Parses "11.20", "11,2" or "€ 11" into cents; null when it isn't a positive price. */
    fun parsePrice(text: String): Long? {
        val clean = text.replace("€", "").replace(" ", "").replace(',', '.')
        if (clean.isEmpty() || clean.count { it == '.' } > 1) return null
        val value = clean.toBigDecimalOrNull() ?: return null
        val cents = value.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).toLong()
        return cents.takeIf { it in 1..10_000_000 }
    }

    fun priceText(cents: Long): String = "%d.%02d".format(locale, cents / 100, cents % 100)

    fun days(d: Double): String {
        if (d < 1) {
            val h = Math.round(d * 24)
            return if (h == 1L) "1 hour" else "$h hours"
        }
        val r = Math.round(d * 10) / 10.0
        val text = if (r == Math.floor(r)) r.toLong().toString() else "%.1f".format(locale, r)
        return if (text == "1") "1 day" else "$text days"
    }
}

/** Purchases, stored next to the smoke log (key "ash-purchases-v1"). */
class PurchaseStore private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ash", Context.MODE_PRIVATE)
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<Purchase>> = _items.asStateFlow()

    /** Adds the items of one shop visit; returns the new group id. */
    fun addBasket(at: Long, items: List<ItemDraft>): String {
        val group = UUID.randomUUID().toString()
        val added = items.map {
            Purchase(UUID.randomUUID().toString(), at, it.kind, it.cents, it.name.trim(), group = group)
        }
        save(_items.value + added)
        return group
    }

    /** Replaces a basket's items, keeping ids (and "finished" marks) of items that stay. */
    fun replaceBasket(group: String, at: Long, items: List<ItemDraft>) {
        val old = basket(group).associateBy { it.id }
        val next = items.map { d ->
            val prev = d.id?.let { old[it] }
            Purchase(
                id = prev?.id ?: UUID.randomUUID().toString(),
                at = at,
                kind = d.kind,
                cents = d.cents,
                name = d.name.trim(),
                finishedAt = prev?.finishedAt?.takeIf { it > at && d.kind == Kind.TOBACCO },
                group = group,
            )
        }
        save(_items.value.filterNot { it.group == group } + next)
    }

    fun basket(group: String) = _items.value.filter { it.group == group }

    fun removeBasket(group: String): List<Purchase> {
        val removed = basket(group)
        save(_items.value.filterNot { it.group == group })
        return removed
    }

    /** Puts a basket back exactly as it was (undo). */
    fun restoreBasket(group: String, items: List<Purchase>) {
        save(_items.value.filterNot { it.group == group } + items)
    }

    fun update(p: Purchase) = save(_items.value.map { if (it.id == p.id) p else it })

    fun get(id: String) = _items.value.firstOrNull { it.id == id }



    fun replaceAll(list: List<Purchase>) = save(list)

    private fun save(list: List<Purchase>) {
        _items.value = list
        val array = JSONArray()
        for (p in list) {
            val o = JSONObject()
                .put("id", p.id).put("at", p.at).put("kind", p.kind.key)
                .put("cents", p.cents).put("name", p.name).put("group", p.group)
            if (p.finishedAt != null) o.put("finishedAt", p.finishedAt)
            array.put(o)
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private fun load(): List<Purchase> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val a = JSONArray(raw)
            (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").ifEmpty { return@mapNotNull null }
                val at = o.optLong("at", -1).takeIf { it > 0 } ?: return@mapNotNull null
                Purchase(
                    group = o.optString("group").ifEmpty { id },
                    id = id,
                    at = at,
                    kind = Kind.of(o.optString("kind")),
                    cents = o.optLong("cents", 0),
                    name = o.optString("name"),
                    finishedAt = if (o.has("finishedAt")) o.optLong("finishedAt") else null,
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }


    companion object {
        @Volatile private var shared: PurchaseStore? = null

        /** One instance per process, so the app, widget and export all see the same data. */
        fun get(context: Context): PurchaseStore =
            shared ?: synchronized(this) { shared ?: PurchaseStore(context.applicationContext).also { shared = it } }
        private const val KEY = "ash-purchases-v1"
    }
}
