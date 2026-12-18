package com.bookah.ash.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * A quit plan. [taperDays] 0 means "quit on a set day" with no cutting down; otherwise
 * the daily limit steps down from [baseline] over [taperDays] days and reaches 0 on [quitDate].
 */
data class Plan(
    val startDate: LocalDate,
    val taperDays: Int,
    val baseline: Int,
    val quitDate: LocalDate,
)

/** A plan that was ended or replaced; it applied to days before [until] (exclusive). */
data class PastPlan(val plan: Plan, val until: LocalDate)

/** One stretch of days with the same limit. [end] is inclusive. */
data class PlanStep(val start: LocalDate, val end: LocalDate, val limit: Int)

/** Where you are in the plan today. */
sealed interface PlanStatus {
    data class NotStarted(val startsIn: Long, val firstLimit: Int?) : PlanStatus
    data class Cutting(val day: Int, val totalDays: Int, val limit: Int, val smoked: Int, val next: PlanStep?) : PlanStatus
    data class Countdown(val daysToQuit: Long, val smokedToday: Int) : PlanStatus
    data class Quit(
        val smokeFreeSince: Long,
        val daysSinceQuit: Long,
        val slips: Int,
        val avoided: Int,
    ) : PlanStatus
}

data class Milestone(val afterMs: Long, val text: String)

object PlanMath {
    private const val HOUR = 3_600_000L
    private const val DAY = 24 * HOUR

    /** Options offered: 0 = set quit day, then 1 to 4 weeks of cutting down. */
    val OPTIONS = listOf(0, 7, 14, 21, 28)

    /** Day offsets where the limit drops: twice a week, or every two days for a one-week plan. */
    fun stepOffsets(taperDays: Int): List<Int> = when {
        taperDays <= 0 -> emptyList()
        taperDays <= 7 -> listOf(0, 2, 4)
        else -> (0 until taperDays / 7).flatMap { w -> listOf(w * 7, w * 7 + 3) }
    }

    /**
     * Limits for each step: an even ladder from about 85% of the baseline down to about 25% on the
     * last step (cut by three quarters, then quit), never below 1 before quit day. For 12 a day over
     * six steps that is 10, 9, 7, 6, 4, 3 — small, steady steps with no big drop near the end.
     */
    fun limits(baseline: Int, steps: Int): List<Int> {
        val out = mutableListOf<Int>()
        for (k in 0 until steps) {
            val share = if (steps == 1) 0.25 else 0.85 - 0.60 * k / (steps - 1)
            var v = Math.round(baseline * share).toInt().coerceAtLeast(1)
            if (out.isNotEmpty()) v = minOf(v, out.last())
            out.add(v)
        }
        return out
    }

    fun steps(plan: Plan): List<PlanStep> {
        val offsets = stepOffsets(plan.taperDays)
        val limits = limits(plan.baseline, offsets.size)
        return offsets.mapIndexed { i, off ->
            val end = (offsets.getOrNull(i + 1) ?: plan.taperDays) - 1
            PlanStep(plan.startDate.plusDays(off.toLong()), plan.startDate.plusDays(end.toLong()), limits[i])
        }
    }

    /** Today's limit, 0 from quit day on, or null when there is no limit that day. */
    fun limitOn(plan: Plan, date: LocalDate): Int? {
        if (!date.isBefore(plan.quitDate)) return 0
        return steps(plan).firstOrNull { !date.isBefore(it.start) && !date.isAfter(it.end) }?.limit
    }

    /**
     * The limit that applied on [day]: from the current plan if the day falls in it, else from the
     * past plan that covered it. 0 from a plan's quit day on; null when no plan applied.
     */
    fun dailyLimit(day: LocalDate, current: Plan?, past: List<PastPlan>): Int? {
        if (current != null && !day.isBefore(current.startDate)) return limitOn(current, day)
        val p = past.lastOrNull { !day.isBefore(it.plan.startDate) && day.isBefore(it.until) } ?: return null
        return limitOn(p.plan, day)
    }

    /** Average smokes per day over the last [days] full days before [today], or null with no data. */
    fun baseline(smokes: List<Smoke>, today: LocalDate, zone: ZoneId, days: Int = 7): Int? {
        val counts = (1..days).map { SmokeMath.countOnDay(smokes, today.minusDays(it.toLong()), zone) }
        val active = counts.filter { it > 0 }
        if (active.isEmpty()) return null
        return Math.round(active.average()).toInt().coerceAtLeast(1)
    }

    /** "1 h 40" — rough spacing for a limit across about 16 waking hours. */
    fun spacing(limit: Int, wakingHours: Int = 16): String? {
        if (limit <= 0) return null
        val mins = wakingHours * 60 / limit
        val h = mins / 60
        val m = (mins % 60) / 5 * 5
        return when {
            h == 0 -> "$m min"
            m == 0 -> "$h h"
            else -> "$h h $m"
        }
    }

    fun status(plan: Plan, smokes: List<Smoke>, today: LocalDate, zone: ZoneId, now: Long): PlanStatus {
        val quitStart = plan.quitDate.atStartOfDay(zone).toInstant().toEpochMilli()
        if (!today.isBefore(plan.quitDate)) {
            val after = smokes.filter { it.at >= quitStart }
            val last = after.maxOfOrNull { it.at }
            val daysSince = ChronoUnit.DAYS.between(plan.quitDate, today)
            val expected = Math.round(plan.baseline * ((now - quitStart).toDouble() / DAY)).toInt()
            return PlanStatus.Quit(
                smokeFreeSince = last ?: quitStart,
                daysSinceQuit = daysSince,
                slips = after.size,
                avoided = (expected - after.size).coerceAtLeast(0),
            )
        }
        val smokedToday = SmokeMath.countOnDay(smokes, today, zone)
        if (today.isBefore(plan.startDate)) {
            return PlanStatus.NotStarted(ChronoUnit.DAYS.between(today, plan.startDate), steps(plan).firstOrNull()?.limit)
        }
        val limit = limitOn(plan, today)
        if (plan.taperDays <= 0 || limit == null) {
            return PlanStatus.Countdown(ChronoUnit.DAYS.between(today, plan.quitDate), smokedToday)
        }
        val next = steps(plan).firstOrNull { it.start.isAfter(today) }
        return PlanStatus.Cutting(
            day = ChronoUnit.DAYS.between(plan.startDate, today).toInt() + 1,
            totalDays = plan.taperDays,
            limit = limit,
            smoked = smokedToday,
            next = next,
        )
    }

    /** When "today" ends for spacing: [dayEndHour] today, or the next morning for hours before 6. */
    fun dayEnd(today: LocalDate, dayEndHour: Int, zone: ZoneId): Long {
        val date = if (dayEndHour < 6) today.plusDays(1) else today
        return date.atTime(dayEndHour % 24, 0).atZone(zone).toInstant().toEpochMilli()
    }

    /** "1 h 35", "40 min". */
    fun gapText(ms: Long): String {
        val mins = (ms / 60_000).coerceAtLeast(1)
        val h = mins / 60
        val m = mins % 60
        return when {
            h == 0L -> "$m min"
            m == 0L -> "$h h"
            else -> "$h h $m"
        }
    }

    /**
     * Today's pacing, recalculated after every smoke: the time left until the day ends, shared
     * evenly by the smokes left. Null when no limit applies today.
     */
    data class Pace(val limit: Int, val left: Int, val gapMs: Long?, val nextAt: Long?, val dayEnd: Long)

    fun pace(plan: Plan, smokes: List<Smoke>, now: Long, zone: ZoneId, dayEndHour: Int): Pace? {
        val today = SmokeMath.localDate(now, zone)
        val s = status(plan, smokes, today, zone, now) as? PlanStatus.Cutting ?: return null
        val left = s.limit - s.smoked
        val end = dayEnd(today, dayEndHour, zone)
        if (left <= 0 || now >= end) return Pace(s.limit, left, null, null, end)
        val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val lastToday = smokes.filter { it.at in dayStart until now + 1 }.maxOfOrNull { it.at }
        if (lastToday == null) {
            // Nothing smoked yet today: spread the whole limit from now to the end of the day.
            return Pace(s.limit, left, (end - now) / left, null, end)
        }
        val gap = (end - lastToday) / left
        val next = lastToday + gap
        return if (next > now) Pace(s.limit, left, gap, next, end)
        else Pace(s.limit, left, (end - now) / left, null, end)
    }

    /** The plan line under "Since last" on a cutting-down day. */
    fun todayLine(plan: Plan, smokes: List<Smoke>, now: Long, zone: ZoneId, dayEndHour: Int = 23): String? {
        val p = pace(plan, smokes, now, zone, dayEndHour) ?: return null
        if (p.left < 0) return "${-p.left} over today's limit of ${p.limit}. Aim for tomorrow's number."
        if (p.left == 0) return "That's today's limit of ${p.limit}."
        val endClock = SmokeMath.formatClock(p.dayEnd, zone)
        val gap = p.gapMs ?: return "${p.left} left today."
        val next = p.nextAt
        return if (next != null) {
            val wait = (next - now + 59_999) / 60_000
            val waitText = if (wait >= 60) "${wait / 60} h ${wait % 60} min" else "$wait min"
            "Next after ${SmokeMath.formatClock(next, zone)} (in $waitText) · ${p.left} left, one every ${gapText(gap)} until $endClock"
        } else {
            "${p.left} left today · about one every ${gapText(gap)} until $endClock"
        }
    }

    /** Well-known health changes after the last cigarette (WHO). */
    val MILESTONES = listOf(
        Milestone(20 * 60_000L, "Heart rate and blood pressure drop"),
        Milestone(12 * HOUR, "Carbon monoxide in your blood drops to normal"),
        Milestone(14 * DAY, "Circulation and lung function start to improve (2 to 12 weeks)"),
        Milestone(30 * DAY, "Less coughing and shortness of breath (1 to 9 months)"),
        Milestone(365 * DAY, "Risk of coronary heart disease is about half a smoker's"),
        Milestone(5 * 365 * DAY, "Stroke risk falls towards a non-smoker's (5 to 15 years)"),
        Milestone(10 * 365 * DAY, "Lung cancer risk is about half a smoker's"),
        Milestone(15 * 365 * DAY, "Heart disease risk is like a non-smoker's"),
    )

    fun nextMilestone(smokeFreeMs: Long): Milestone? = MILESTONES.firstOrNull { it.afterMs > smokeFreeMs }

    fun reached(smokeFreeMs: Long): List<Milestone> = MILESTONES.filter { it.afterMs <= smokeFreeMs }
}

/** Swaps to try for a trigger, keyed by the reason names offered when logging a smoke. */
object Swaps {
    private val map = mapOf(
        "Coffee" to "Have it somewhere you don't smoke, or switch to tea for a while. A glass of water first.",
        "After a meal" to "Get up from the table straight away: brush your teeth, chew gum or wash up.",
        "Commute" to "Keep no cigarettes or lighter in the car or bag. Gum, sunflower seeds or a podcast.",
        "Stress" to "10 slow breaths: in for 4, out for 6. Step outside without one.",
        "Boredom" to "Keep your hands busy: water bottle, stress ball, a short walk or 20 squats.",
        "Work break" to "Take the break somewhere else, with a non-smoker, or walk round the block.",
        "With friends" to "Tell them you're quitting and ask them not to offer. Hold a drink in your smoking hand.",
        "Alcohol" to "Drink less for the first weeks; alcohol is a top trigger for slips. Avoid smoking areas.",
        "Waking up" to "Get up, shower and have breakfast first. Push the first smoke later every few days.",
        "Before bed" to "Change the routine: brush teeth early, read, a short stretch.",
        "Craving" to "Delay 5 minutes, breathe slowly, drink water, do something. It passes.",
    )

    fun forTrigger(tag: String): String? = map[tag]

    /** The "4 Ds" used by many stop-smoking services. */
    val FOUR_DS = listOf(
        "Delay" to "Wait it out. A craving usually passes in 3 to 5 minutes.",
        "Deep breaths" to "Breathe in slowly for 4, out for 6.",
        "Drink water" to "Sip a glass of water slowly.",
        "Do something" to "Walk, stretch, call someone, tidy for 5 minutes.",
    )
}

/** Plan, cravings beaten, personal reasons and quit line, kept in app-private storage. */
class PlanStore private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ash-plan", Context.MODE_PRIVATE)

    private val _plan = MutableStateFlow(loadPlan())
    val plan: StateFlow<Plan?> = _plan.asStateFlow()

    private val _cravings = MutableStateFlow(loadLongs("cravings-beaten"))
    /** Times a craving was ridden out without smoking. */
    val cravings: StateFlow<List<Long>> = _cravings.asStateFlow()

    private val _reasons = MutableStateFlow(loadStrings("my-reasons"))
    /** Chris's own reasons to quit, shown when a craving hits. */
    val reasons: StateFlow<List<String>> = _reasons.asStateFlow()

    private val _quitLine = MutableStateFlow(prefs.getString("quit-line", "") ?: "")
    val quitLine: StateFlow<String> = _quitLine.asStateFlow()

    private val _past = MutableStateFlow(loadPast())
    /** Plans that were ended or replaced, so old days keep the limit that applied then. */
    val past: StateFlow<List<PastPlan>> = _past.asStateFlow()

    fun setPlan(plan: Plan?) {
        val old = _plan.value
        var history = _past.value
        // Undo puts a plan back: take it out of the history again.
        if (plan != null) history = history.filterNot { it.plan == plan }
        if (old != null && old != plan) history = history + PastPlan(old, LocalDate.now())
        if (history != _past.value) {
            _past.value = history
            prefs.edit().putString(
                "past-plans",
                JSONArray(history.map { planJson(it.plan).put("until", it.until.toString()) }).toString(),
            ).apply()
        }
        _plan.value = plan
        if (plan == null) {
            prefs.edit().remove("plan").apply()
        } else {
            prefs.edit().putString("plan", planJson(plan).toString()).apply()
        }
    }

    fun addCraving(at: Long) {
        val next = _cravings.value + at
        _cravings.value = next
        prefs.edit().putString("cravings-beaten", JSONArray(next).toString()).apply()
    }

    fun removeCraving(at: Long) {
        val next = _cravings.value - at
        _cravings.value = next
        prefs.edit().putString("cravings-beaten", JSONArray(next).toString()).apply()
    }

    fun setReasons(list: List<String>) {
        _reasons.value = list
        prefs.edit().putString("my-reasons", JSONArray(list).toString()).apply()
    }

    fun setQuitLine(number: String) {
        _quitLine.value = number.trim()
        prefs.edit().putString("quit-line", number.trim()).apply()
    }

    private fun planJson(plan: Plan) = JSONObject()
        .put("start", plan.startDate.toString())
        .put("taperDays", plan.taperDays)
        .put("baseline", plan.baseline)
        .put("quit", plan.quitDate.toString())

    private fun parsePlan(o: JSONObject) = Plan(
        startDate = LocalDate.parse(o.getString("start")),
        taperDays = o.getInt("taperDays"),
        baseline = o.getInt("baseline"),
        quitDate = LocalDate.parse(o.getString("quit")),
    )

    private fun loadPlan(): Plan? = try {
        prefs.getString("plan", null)?.let { parsePlan(JSONObject(it)) }
    } catch (e: Exception) {
        null
    }

    private fun loadPast(): List<PastPlan> = try {
        val a = JSONArray(prefs.getString("past-plans", "[]"))
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            PastPlan(parsePlan(o), LocalDate.parse(o.getString("until")))
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun loadLongs(key: String): List<Long> = try {
        val a = JSONArray(prefs.getString(key, "[]"))
        (0 until a.length()).map { a.getLong(it) }
    } catch (e: Exception) {
        emptyList()
    }

    private fun loadStrings(key: String): List<String> = try {
        val a = JSONArray(prefs.getString(key, "[]"))
        (0 until a.length()).map { a.getString(it) }
    } catch (e: Exception) {
        emptyList()
    }

    companion object {
        @Volatile private var shared: PlanStore? = null

        /** One instance per process, so the app, widget and export all see the same data. */
        fun get(context: Context): PlanStore =
            shared ?: synchronized(this) { shared ?: PlanStore(context.applicationContext).also { shared = it } }
    }
}
