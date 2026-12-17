package com.bookah.ash

import com.bookah.ash.data.Plan
import com.bookah.ash.data.Smoke
import com.bookah.ash.data.WidgetStateMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class WidgetStateTest {
    private val zone = ZoneId.of("Europe/Athens")
    private val start = LocalDate.of(2026, 12, 14)
    private fun ms(d: LocalDate, h: Int, m: Int = 0) = LocalDateTime.of(d, LocalTime.of(h, m)).atZone(zone).toInstant().toEpochMilli()
    private val plan = Plan(start, 21, 12, start.plusDays(21)) // limit 10 on day 1

    @Test fun cuttingDay() {
        val smokes = listOf(Smoke("a", ms(start, 9)))
        val w = WidgetStateMath.build(smokes, plan, 23, ms(start, 9, 30), zone)
        assertEquals("Today 1 of 10", w.today)
        assertEquals("Next after 10:33", w.next)
        assertEquals(ms(start, 9), w.countFrom)
        assertEquals("9 left · one every 1 h 33", w.note)
        assertEquals(w.countdownTo, w.refreshAt) // redraw when the countdown ends
    }

    @Test fun pastNextTimeAndLimit() {
        val one = listOf(Smoke("a", ms(start, 9)))
        assertEquals("Next: now", WidgetStateMath.build(one, plan, 23, ms(start, 12), zone).next)
        val ten = (0 until 10).map { Smoke("s$it", ms(start, 8 + it)) }
        val w = WidgetStateMath.build(ten, plan, 23, ms(start, 19), zone)
        assertEquals("That's today's limit", w.next)
        assertNull(w.countdownTo)
    }

    @Test fun quitAndNoPlan() {
        val quit = plan.quitDate
        val q = WidgetStateMath.build(emptyList(), plan, 23, ms(quit.plusDays(1), 10), zone)
        assertEquals("Smoke-free", q.timerLabel)
        assertEquals(ms(quit, 0), q.countFrom)
        val n = WidgetStateMath.build(listOf(Smoke("a", ms(start, 9))), null, 23, ms(start, 10), zone)
        assertEquals("Today 1", n.today)
        assertNull(n.next)
        assertEquals(ms(start.plusDays(1), 0), n.refreshAt)
    }
}
