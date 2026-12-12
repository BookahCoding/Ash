package com.bookah.ash.data

import java.time.Instant
import java.time.ZoneId
import kotlin.random.Random

/**
 * Short quitting tips, drawn from NHS, HSE (Ireland), WHO and Cochrane advice.
 * Shown one at a time on the widget and the plan card.
 */
object Tips {
    val ALL = listOf(
        "A craving peaks and passes in a few minutes. Wait it out.",
        "Craving? Breathe in for 4, out for 6, ten times.",
        "Sip a glass of cold water slowly when the urge hits.",
        "A few minutes of brisk walking cuts cravings fast.",
        "Cut the smokes you'd barely miss first: boredom, phone, \"just because\".",
        "Push your first smoke of the day a little later every few days.",
        "Never light up straight out of bed: shower and eat first.",
        "After a meal, get up from the table straight away.",
        "Have your coffee somewhere you don't usually smoke.",
        "Keep no cigarettes or lighter in the car.",
        "Tell people your quit day and ask smokers not to offer.",
        "The night before quit day, bin cigarettes, lighters and ashtrays.",
        "A patch plus gum or lozenges works better than either alone.",
        "Varenicline and cytisine are among the most effective quit aids: ask your doctor.",
        "Starting nicotine replacement before quit day may help a little more.",
        "Free phone support from a quit line raises your chances.",
        "Withdrawal is worst in the first 3 days and fades over 2 to 4 weeks.",
        "Go easy on alcohol at first: it's one of the biggest triggers for slips.",
        "One cigarette is a slip, not a relapse. Just don't have the next one.",
        "Over today's limit? Don't make it up tomorrow — just aim for tomorrow's number.",
        "Keep your hands busy: a water bottle, a pen, a stress ball.",
        "12 hours after your last cigarette, carbon monoxide in your blood is back to normal.",
        "Within 2 to 12 weeks of quitting, circulation and lung function improve.",
        "Write down why you're quitting and read it when a craving hits.",
        "Money not spent on tobacco adds up fast: Ash shows how much.",
    )

    /** A tip that changes every half hour but stays put in between. */
    fun at(now: Long): String {
        val slot = now / (30 * 60_000L)
        return ALL[Random(slot).nextInt(ALL.size)]
    }
}

/** What the home-screen widget shows. */
data class WidgetText(
    val headline: String,
    val detail: String?,
    val tip: String,
)

object WidgetMath {
    private const val HOUR = 3_600_000L

    fun build(smokes: List<Smoke>, plan: Plan?, now: Long, zone: ZoneId): WidgetText {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val tip = Tips.at(now)
        val last = smokes.maxOfOrNull { it.at }
        val count = SmokeMath.countOnDay(smokes, today, zone)
        val status = plan?.let { PlanMath.status(it, smokes, today, zone, now) }
        return when (status) {
            is PlanStatus.Cutting -> {
                val gapMs = 16 * HOUR / status.limit
                val next = last?.plus(gapMs)
                val left = status.limit - status.smoked
                val detail = when {
                    left < 0 -> "${-left} over today's limit — aim for tomorrow's number."
                    left == 0 -> "That's today's limit."
                    next != null && next > now && SmokeMath.localDate(next, zone) == today ->
                        "One every ${PlanMath.spacing(status.limit)} · next after ${SmokeMath.formatClock(next, zone)}"
                    else -> "One every ${PlanMath.spacing(status.limit)} · $left left"
                }
                WidgetText("Today ${status.smoked} of ${status.limit}", detail, tip)
            }
            is PlanStatus.Countdown -> WidgetText(
                if (status.daysToQuit == 1L) "Quit day tomorrow" else "Quit day in ${status.daysToQuit} days",
                "Today $count",
                tip,
            )
            is PlanStatus.NotStarted -> WidgetText(
                "Plan starts in ${status.startsIn} ${if (status.startsIn == 1L) "day" else "days"}",
                status.firstLimit?.let { "Then $it a day" } ?: "Today $count",
                tip,
            )
            is PlanStatus.Quit -> {
                val free = (now - status.smokeFreeSince).coerceAtLeast(0)
                WidgetText(
                    "Smoke-free ${shortDuration(free)}",
                    PlanMath.nextMilestone(free)?.let { "Next: ${it.text.replaceFirstChar { c -> c.lowercase() }}" },
                    tip,
                )
            }
            null -> WidgetText(
                "Today $count",
                last?.let { SmokeMath.lastWhen(it, today, zone) },
                tip,
            )
        }
    }

    /** "45 min", "5 h", "3 d 4 h". */
    fun shortDuration(ms: Long): String {
        val mins = ms / 60_000
        val hours = mins / 60
        val days = hours / 24
        return when {
            mins < 60 -> "$mins min"
            hours < 24 -> "$hours h"
            else -> "$days d ${hours % 24} h"
        }
    }
}
