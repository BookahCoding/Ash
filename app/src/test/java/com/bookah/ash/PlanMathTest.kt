package com.bookah.ash

import com.bookah.ash.data.Plan
import com.bookah.ash.data.PlanMath
import com.bookah.ash.data.PlanStatus
import com.bookah.ash.data.Smoke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class PlanMathTest {
    private val zone = ZoneId.of("Europe/Athens")
    private val start = LocalDate.of(2026, 12, 14) // a Monday
    private fun ms(d: LocalDate, h: Int) = LocalDateTime.of(d, java.time.LocalTime.of(h, 0)).atZone(zone).toInstant().toEpochMilli()

    @Test fun offsets() {
        assertEquals(listOf(0, 2, 4), PlanMath.stepOffsets(7))
        assertEquals(listOf(0, 3, 7, 10), PlanMath.stepOffsets(14))
        assertEquals(listOf(0, 3, 7, 10, 14, 17), PlanMath.stepOffsets(21))
        assertEquals(8, PlanMath.stepOffsets(28).size)
        assertTrue(PlanMath.stepOffsets(0).isEmpty())
    }

    @Test fun threeWeekLadderLikeChrisPdf() {
        // 12 a day over 3 weeks: 10, 9, 7, 6, 4, 3 then quit — same as Chris's PDF.
        assertEquals(listOf(10, 9, 7, 6, 4, 3), PlanMath.limits(12, 6))
        assertEquals(listOf(10, 7, 3), PlanMath.limits(12, 3))
        assertEquals(listOf(10, 9, 8, 7, 6, 5, 4, 3), PlanMath.limits(12, 8))
        val plan = Plan(start, 21, 12, start.plusDays(21))
        val steps = PlanMath.steps(plan)
        assertEquals(start.plusDays(2), steps[0].end)          // Mon-Wed
        assertEquals(start.plusDays(3), steps[1].start)        // Thu
        assertEquals(start.plusDays(20), steps.last().end)     // Sun before quit day
        assertEquals(10, PlanMath.limitOn(plan, start))
        assertEquals(9, PlanMath.limitOn(plan, start.plusDays(5)))
        assertEquals(0, PlanMath.limitOn(plan, start.plusDays(21)))
        assertNull(PlanMath.limitOn(plan, start.minusDays(1)))
    }

    @Test fun lowBaselineNeverHitsZeroEarly() {
        val l = PlanMath.limits(2, 8)
        assertTrue(l.all { it >= 1 })
        assertTrue(l.zipWithNext().all { (a, b) -> b <= a })
    }

    @Test fun baselineAndSpacing() {
        val today = start
        val smokes = (1..3).flatMap { back -> (0 until 12).map { Smoke("$back-$it", ms(today.minusDays(back.toLong()), 8 + it)) } }
        assertEquals(12, PlanMath.baseline(smokes, today, zone))
        assertNull(PlanMath.baseline(emptyList(), today, zone))
        assertEquals("1 h 35", PlanMath.spacing(10))
        assertEquals("4 h", PlanMath.spacing(4))
        assertNull(PlanMath.spacing(0))
    }

    @Test fun todayLine() {
        val plan = Plan(start, 21, 12, start.plusDays(21))
        val smokes = listOf(Smoke("a", ms(start, 8)), Smoke("b", ms(start, 9)))
        // Limit 10 -> one every 96 min; last 09:00 -> next 10:36.
        assertEquals(
            "Next after 10:36 (in 1 h 6 min) · one every 1 h 35",
            PlanMath.todayLine(plan, smokes, ms(start, 9) + 30 * 60_000L, zone),
        )
        assertEquals("8 left today · one every 1 h 35", PlanMath.todayLine(plan, smokes, ms(start, 12), zone))
        assertNull(PlanMath.todayLine(plan, smokes, ms(start.minusDays(1), 12), zone))
        val many = (0 until 11).map { Smoke("s$it", ms(start, 8 + it)) }
        assertEquals("1 over today's limit of 10. Aim for tomorrow's number.", PlanMath.todayLine(plan, many, ms(start, 20), zone))
    }

    @Test fun status() {
        val plan = Plan(start, 21, 12, start.plusDays(21))
        val day5 = start.plusDays(4)
        val s = PlanMath.status(plan, listOf(Smoke("a", ms(day5, 9))), day5, zone, ms(day5, 12))
        s as PlanStatus.Cutting
        assertEquals(5, s.day)
        assertEquals(9, s.limit)
        assertEquals(1, s.smoked)
        assertEquals(start.plusDays(7), s.next!!.start)

        val quit = plan.quitDate
        val after = PlanMath.status(plan, listOf(Smoke("b", ms(quit.plusDays(1), 20))), quit.plusDays(2), zone, ms(quit.plusDays(2), 12))
        after as PlanStatus.Quit
        assertEquals(1, after.slips)
        assertEquals(2, after.daysSinceQuit)
        assertEquals(ms(quit.plusDays(1), 20), after.smokeFreeSince)
        assertTrue(after.avoided > 20)

        val setDay = Plan(start, 0, 12, start.plusDays(7))
        val c = PlanMath.status(setDay, emptyList(), start.plusDays(2), zone, ms(start.plusDays(2), 9))
        c as PlanStatus.Countdown
        assertEquals(5, c.daysToQuit)
    }
}
