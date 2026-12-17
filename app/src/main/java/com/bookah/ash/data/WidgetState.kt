package com.bookah.ash.data

import java.time.ZoneId

/**
 * What the home-screen widget shows. Times are epoch millis; the widget turns [countFrom]
 * and [countdownTo] into live ticking timers.
 */
data class WidgetState(
    /** "Since last" or "Smoke-free". */
    val timerLabel: String,
    /** Start of the live count-up timer, or null for "—". */
    val countFrom: Long?,
    /** "Today 3 of 9", "Today 4", "Quit day in 3 days". */
    val today: String,
    /** "Next after 10:36", "That's today's limit", … or null. */
    val next: String?,
    /** Live countdown to this time ("in 23:41"), or null. */
    val countdownTo: Long?,
    /** One extra line: spacing, milestone or a nudge. */
    val note: String?,
    val tip: String,
    /** When the widget should next redraw itself (next time, midnight, day end). */
    val refreshAt: Long,
)

object WidgetStateMath {
    fun build(
        smokes: List<Smoke>,
        plan: Plan?,
        dayEndHour: Int,
        now: Long,
        zone: ZoneId,
    ): WidgetState {
        val today = SmokeMath.localDate(now, zone)
        val midnight = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val last = smokes.maxOfOrNull { it.at }
        val count = SmokeMath.countOnDay(smokes, today, zone)
        val tip = Tips.at(now)
        val status = plan?.let { PlanMath.status(it, smokes, today, zone, now) }

        return when (status) {
            is PlanStatus.Cutting -> {
                val pace = PlanMath.pace(plan, smokes, now, zone, dayEndHour)
                val left = status.limit - status.smoked
                val next: String?
                val countdown: Long?
                val note: String?
                when {
                    left < 0 -> { next = "${-left} over limit"; countdown = null; note = "Aim for tomorrow's number." }
                    left == 0 -> { next = "That's today's limit"; countdown = null; note = null }
                    pace?.nextAt != null -> {
                        next = "Next after ${SmokeMath.formatClock(pace.nextAt, zone)}"
                        countdown = pace.nextAt
                        note = "$left left · one every ${PlanMath.gapText(pace.gapMs!!)}"
                    }
                    pace?.gapMs != null -> {
                        next = "Next: now"
                        countdown = null
                        note = "$left left · one every ${PlanMath.gapText(pace.gapMs)}"
                    }
                    else -> { next = "$left left today"; countdown = null; note = null }
                }
                WidgetState(
                    timerLabel = "Since last",
                    countFrom = last,
                    today = "Today ${status.smoked} of ${status.limit}",
                    next = next,
                    countdownTo = countdown,
                    note = note,
                    tip = tip,
                    refreshAt = listOfNotNull(countdown, pace?.dayEnd?.takeIf { it > now }, midnight).min(),
                )
            }
            is PlanStatus.Quit -> {
                val free = (now - status.smokeFreeSince).coerceAtLeast(0)
                val milestone = PlanMath.nextMilestone(free)
                WidgetState(
                    timerLabel = "Smoke-free",
                    countFrom = status.smokeFreeSince,
                    today = if (count == 0) "Today 0" else "Today $count (slip)",
                    next = null,
                    countdownTo = null,
                    note = milestone?.let { "Next: ${it.text.replaceFirstChar { c -> c.lowercase() }}" },
                    tip = tip,
                    refreshAt = listOfNotNull(milestone?.let { status.smokeFreeSince + it.afterMs }, midnight).min(),
                )
            }
            is PlanStatus.Countdown -> WidgetState(
                timerLabel = "Since last",
                countFrom = last,
                today = "Today $count",
                next = if (status.daysToQuit == 1L) "Quit day tomorrow" else "Quit day in ${status.daysToQuit} days",
                countdownTo = null,
                note = null,
                tip = tip,
                refreshAt = midnight,
            )
            is PlanStatus.NotStarted -> WidgetState(
                timerLabel = "Since last",
                countFrom = last,
                today = "Today $count",
                next = "Plan starts in ${status.startsIn} ${if (status.startsIn == 1L) "day" else "days"}",
                countdownTo = null,
                note = status.firstLimit?.let { "Then $it a day" },
                tip = tip,
                refreshAt = midnight,
            )
            null -> WidgetState(
                timerLabel = "Since last",
                countFrom = last,
                today = "Today $count",
                next = null,
                countdownTo = null,
                note = null,
                tip = tip,
                refreshAt = midnight,
            )
        }
    }
}
