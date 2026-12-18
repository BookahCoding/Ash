package com.bookah.ash.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** One logged smoke. [at] is epoch milliseconds; [tags] are the chosen reasons, [note] free text. */
data class Smoke(
    val id: String,
    val at: Long,
    val tags: List<String> = emptyList(),
    val note: String = "",
)

data class TriggerCount(val tag: String, val count: Int)

data class TriggerStats(val counts: List<TriggerCount>, val tagged: Int, val total: Int)

/** Reasons offered first in the "What's going on?" sheet. */
val DEFAULT_TRIGGERS = listOf(
    "Coffee", "After a meal", "Commute", "Stress", "Boredom", "Work break",
    "With friends", "Alcohol", "Waking up", "Before bed", "Craving",
)

data class DayBar(
    val date: LocalDate,
    val label: String,
    val full: String,
    val count: Int,
    val isToday: Boolean,
)

data class TimeGroup(val key: LocalDate, val label: String, val items: List<Smoke>)

data class RecentGroups(val groups: List<TimeGroup>, val older: Int)

/** Dates, counts and chart data. Same rules as the web version's smoke.ts. */
object SmokeMath {
    private val locale: Locale = Locale.ENGLISH
    private val dayShort = DateTimeFormatter.ofPattern("EEE", locale)
    private val dayNum = DateTimeFormatter.ofPattern("d", locale)
    private val dayFull = DateTimeFormatter.ofPattern("EEE d MMM", locale)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", locale)
    private val clock = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val clockSecs = DateTimeFormatter.ofPattern("HH:mm:ss", locale)
    private val withTime = DateTimeFormatter.ofPattern("EEE d MMM HH:mm", locale)

    fun localDate(at: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

    fun localDateTime(at: Long, zone: ZoneId): LocalDateTime =
        Instant.ofEpochMilli(at).atZone(zone).toLocalDateTime()

    private fun startOf(day: LocalDate, zone: ZoneId): Long =
        day.atStartOfDay(zone).toInstant().toEpochMilli()

    fun latestAt(smokes: List<Smoke>): Long? = smokes.maxOfOrNull { it.at }

    private fun countFrom(smokes: List<Smoke>, start: Long, end: Long) =
        smokes.count { it.at >= start && it.at < end }

    fun countOnDay(smokes: List<Smoke>, day: LocalDate, zone: ZoneId): Int =
        countFrom(smokes, startOf(day, zone), startOf(day.plusDays(1), zone))

    /** Week starts on Monday. */
    fun weekCount(smokes: List<Smoke>, today: LocalDate, zone: ZoneId): Int {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return countFrom(smokes, startOf(monday, zone), startOf(monday.plusDays(7), zone))
    }

    fun daySeries(smokes: List<Smoke>, days: Int, today: LocalDate, zone: ZoneId): List<DayBar> {
        val counts = HashMap<LocalDate, Int>()
        for (smoke in smokes) {
            val key = localDate(smoke.at, zone)
            counts[key] = (counts[key] ?: 0) + 1
        }
        return (days - 1 downTo 0).map { back ->
            val day = today.minusDays(back.toLong())
            DayBar(
                date = day,
                label = if (days <= 7) day.format(dayShort) else day.format(dayNum),
                full = day.format(dayFull),
                count = counts[day] ?: 0,
                isToday = day == today,
            )
        }
    }

    fun recentGroups(
        smokes: List<Smoke>,
        today: LocalDate,
        zone: ZoneId,
        withinDays: Int = 45,
    ): RecentGroups {
        val cutoff = startOf(today.minusDays((withinDays - 1).toLong()), zone)
        val recent = smokes.filter { it.at >= cutoff }.sortedByDescending { it.at }
        val older = smokes.size - recent.size
        val map = LinkedHashMap<LocalDate, MutableList<Smoke>>()
        for (smoke in recent) {
            map.getOrPut(localDate(smoke.at, zone)) { mutableListOf() }.add(smoke)
        }
        val groups = map.map { (day, items) -> TimeGroup(day, groupLabel(day, today), items) }
        return RecentGroups(groups, older)
    }

    private fun groupLabel(day: LocalDate, today: LocalDate): String = when (day) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> day.format(dayFull)
    }

    /** How often each reason came up in the last [days] days, most common first. */
    fun triggerStats(smokes: List<Smoke>, today: LocalDate, zone: ZoneId, days: Int = 30): TriggerStats {
        val from = startOf(today.minusDays((days - 1).toLong()), zone)
        val recent = smokes.filter { it.at >= from }
        val counts = recent.flatMap { it.tags }.groupingBy { it }.eachCount()
            .map { TriggerCount(it.key, it.value) }
            .sortedWith(compareByDescending<TriggerCount> { it.count }.thenBy { it.tag })
        return TriggerStats(counts, recent.count { it.tags.isNotEmpty() }, recent.size)
    }

    /** Reasons to offer: the defaults, then Chris's own ones by how often he used them. */
    fun suggestions(smokes: List<Smoke>): List<String> {
        val own = smokes.flatMap { it.tags }.filter { it !in DEFAULT_TRIGGERS }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
        return DEFAULT_TRIGGERS + own
    }

    fun formatElapsed(ms: Long): String {
        val total = maxOf(0L, ms / 1000)
        val days = total / 86_400
        val hours = (total % 86_400) / 3600
        val mins = (total % 3600) / 60
        val secs = total % 60
        val clock = "%02d:%02d:%02d".format(locale, hours, mins, secs)
        return if (days > 0) "${days}d $clock" else clock
    }

    fun lastWhen(at: Long, today: LocalDate, zone: ZoneId): String {
        val day = localDate(at, zone)
        val time = formatClock(at, zone)
        return when (day) {
            today -> "Last at $time"
            today.minusDays(1) -> "Last yesterday at $time"
            else -> "Last ${day.format(dayMonth)} at $time"
        }
    }

    /** Smokes yesterday from midnight up to the same time of day as [now]. */
    fun yesterdayByNow(smokes: List<Smoke>, now: Long, zone: ZoneId): Int {
        val nowAt = Instant.ofEpochMilli(now).atZone(zone)
        val yesterday = nowAt.toLocalDate().minusDays(1)
        val from = yesterday.atStartOfDay(zone).toInstant().toEpochMilli()
        val until = yesterday.atTime(nowAt.toLocalTime()).atZone(zone).toInstant().toEpochMilli()
        return smokes.count { it.at >= from && it.at <= until }
    }

    /** Today so far against yesterday up to the same time, e.g. "2 fewer than yesterday by this time (4 by 09:15)". */
    fun vsYesterday(today: Int, yesterdayByNow: Int, now: Long, zone: ZoneId): String {
        val clock = formatClock(now, zone)
        val delta = today - yesterdayByNow
        if (delta == 0) return "Same as yesterday by this time ($yesterdayByNow by $clock)"
        val n = kotlin.math.abs(delta)
        val word = if (n == 1) "smoke" else "smokes"
        val dir = if (delta > 0) "more" else "fewer"
        return "$n $dir $word than yesterday by this time ($yesterdayByNow by $clock)"
    }

    fun formatAvg(n: Double): String {
        val rounded = Math.round(n * 10) / 10.0
        return if (rounded == Math.floor(rounded)) rounded.toLong().toString()
        else "%.1f".format(locale, rounded)
    }

    fun formatClock(at: Long, zone: ZoneId): String = localDateTime(at, zone).format(clock)

    fun formatWithTime(at: Long, zone: ZoneId): String = localDateTime(at, zone).format(withTime)

    fun formatDayFull(day: LocalDate): String = day.format(dayFull)

    /** HH:mm, or HH:mm:ss when another smoke in the same group shares that minute. */
    fun clockLabel(at: Long, siblings: List<Smoke>, zone: ZoneId): String {
        val minute = formatClock(at, zone)
        val crowded = siblings.count { formatClock(it.at, zone) == minute } > 1
        return if (crowded) localDateTime(at, zone).format(clockSecs) else minute
    }
}
