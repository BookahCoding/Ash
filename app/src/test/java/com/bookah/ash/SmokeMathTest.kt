package com.bookah.ash

import com.bookah.ash.data.Smoke
import com.bookah.ash.data.SmokeMath
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class SmokeMathTest {
    private val zone = ZoneId.of("Europe/Athens")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int, s: Int = 0) =
        LocalDateTime.of(y, m, d, h, min, s).atZone(zone).toInstant().toEpochMilli()

    // Tuesday 8 Dec 2026
    private val today = LocalDate.of(2026, 12, 8)
    private val smokes = listOf(
        Smoke("a", at(2026, 12, 8, 9, 0)),
        Smoke("b", at(2026, 12, 8, 9, 0, 30)),
        Smoke("c", at(2026, 12, 7, 22, 15)),   // Monday
        Smoke("d", at(2026, 12, 6, 12, 0)),    // Sunday, previous week
        Smoke("e", at(2026, 10, 1, 8, 0)),     // older than 45 days
    )

    @Test fun counts() {
        assertEquals(2, SmokeMath.countOnDay(smokes, today, zone))
        assertEquals(1, SmokeMath.countOnDay(smokes, today.minusDays(1), zone))
        assertEquals(3, SmokeMath.weekCount(smokes, today, zone))
    }

    @Test fun series() {
        val s = SmokeMath.daySeries(smokes, 7, today, zone)
        assertEquals(7, s.size)
        assertEquals("Tue", s.last().label)
        assertEquals(2, s.last().count)
        assertEquals(true, s.last().isToday)
        assertEquals("Wed", s.first().label)
        assertEquals("8", SmokeMath.daySeries(smokes, 14, today, zone).last().label)
    }

    @Test fun groups() {
        val r = SmokeMath.recentGroups(smokes, today, zone)
        assertEquals(1, r.older)
        assertEquals(listOf("Today", "Yesterday", "Sun 6 Dec"), r.groups.map { it.label })
        assertEquals("b", r.groups[0].items[0].id)
        assertEquals("09:00:30", SmokeMath.clockLabel(smokes[1].at, r.groups[0].items, zone))
        assertEquals("22:15", SmokeMath.clockLabel(smokes[2].at, r.groups[1].items, zone))
    }

    @Test fun triggers() {
        val tagged = listOf(
            Smoke("1", at(2026, 12, 8, 8, 0), listOf("Coffee", "Waking up")),
            Smoke("2", at(2026, 12, 8, 13, 0), listOf("After a meal")),
            Smoke("3", at(2026, 12, 7, 8, 0), listOf("Coffee")),
            Smoke("4", at(2026, 12, 7, 9, 0)),
            Smoke("5", at(2026, 12, 7, 18, 0), listOf("Gym")),
            Smoke("6", at(2026, 10, 1, 8, 0), listOf("Coffee")),   // outside 30 days
        )
        val s = SmokeMath.triggerStats(tagged, today, zone)
        assertEquals(5, s.total)
        assertEquals(4, s.tagged)
        assertEquals("Coffee", s.counts[0].tag)
        assertEquals(2, s.counts[0].count)
        val sug = SmokeMath.suggestions(tagged)
        assertEquals("Coffee", sug[0])
        assertEquals("Gym", sug.last())
    }

    @Test fun text() {
        assertEquals("00:00:05", SmokeMath.formatElapsed(5_000))
        assertEquals("1d 02:03:04", SmokeMath.formatElapsed(((26 * 3600) + 3 * 60 + 4) * 1000L))
        assertEquals("00:00:00", SmokeMath.formatElapsed(-50))
        assertEquals("Last at 09:00", SmokeMath.lastWhen(smokes[0].at, today, zone))
        assertEquals("Last yesterday at 22:15", SmokeMath.lastWhen(smokes[2].at, today, zone))
        assertEquals("Last 6 Dec at 12:00", SmokeMath.lastWhen(smokes[3].at, today, zone))
        // Today (Tue 8 Dec) at 10:00: 2 so far. Yesterday by 10:00 there was 0 (the 22:15 one comes later).
        val tenAm = at(2026, 12, 8, 10, 0)
        assertEquals(0, SmokeMath.yesterdayByNow(smokes, tenAm, zone))
        assertEquals(1, SmokeMath.yesterdayByNow(smokes, at(2026, 12, 8, 22, 15), zone))
        assertEquals("2 more smokes than yesterday by this time (0 by 10:00)", SmokeMath.vsYesterday(2, 0, tenAm, zone))
        assertEquals("Same as yesterday by this time (2 by 10:00)", SmokeMath.vsYesterday(2, 2, tenAm, zone))
        assertEquals("1 fewer smoke than yesterday by this time (3 by 10:00)", SmokeMath.vsYesterday(2, 3, tenAm, zone))
        assertEquals("2", SmokeMath.formatAvg(2.0))
        assertEquals("1.4", SmokeMath.formatAvg(10 / 7.0))
    }
}
