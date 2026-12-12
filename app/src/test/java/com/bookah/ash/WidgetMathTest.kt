package com.bookah.ash

import com.bookah.ash.data.Plan
import com.bookah.ash.data.Smoke
import com.bookah.ash.data.Tips
import com.bookah.ash.data.WidgetMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class WidgetMathTest {
    private val zone = ZoneId.of("Europe/Athens")
    private val start = LocalDate.of(2026, 12, 14)
    private fun ms(d: LocalDate, h: Int, m: Int = 0) = LocalDateTime.of(d, LocalTime.of(h, m)).atZone(zone).toInstant().toEpochMilli()
    private val plan = Plan(start, 21, 12, start.plusDays(21))

    @Test fun cuttingShowsLimitSpacingAndNext() {
        // Day 1, limit 10, one every 1 h 35; last smoke 09:00 -> next after 10:36.
        val smokes = listOf(Smoke("a", ms(start, 8)), Smoke("b", ms(start, 9)))
        val w = WidgetMath.build(smokes, plan, ms(start, 9, 30), zone)
        assertEquals("Today 2 of 10", w.headline)
        assertEquals("One every 1 h 35 · next after 10:36", w.detail)
        assertTrue(w.tip in Tips.ALL)
    }

    @Test fun cuttingAfterGapShowsLeft() {
        val w = WidgetMath.build(listOf(Smoke("a", ms(start, 8))), plan, ms(start, 12), zone)
        assertEquals("One every 1 h 35 · 9 left", w.detail)
    }

    @Test fun overLimit() {
        val smokes = (0 until 11).map { Smoke("s$it", ms(start, 8 + it)) }
        val w = WidgetMath.build(smokes, plan, ms(start, 20), zone)
        assertEquals("1 over today's limit — aim for tomorrow's number.", w.detail)
    }

    @Test fun quitAndNoPlan() {
        val quit = plan.quitDate
        val w = WidgetMath.build(emptyList(), plan, ms(quit.plusDays(3), 14), zone)
        assertEquals("Smoke-free 3 d 14 h", w.headline)
        val n = WidgetMath.build(listOf(Smoke("a", ms(start, 9, 40))), null, ms(start, 11), zone)
        assertEquals("Today 1", n.headline)
        assertEquals("Last at 09:40", n.detail)
    }

    @Test fun tipIsStableWithinHalfHour() {
        val t = ms(start, 10)
        assertEquals(Tips.at(t), Tips.at(t + 10 * 60_000L))
    }
}
