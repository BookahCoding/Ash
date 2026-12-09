package com.bookah.ash

import com.bookah.ash.data.Kind
import com.bookah.ash.data.Purchase
import com.bookah.ash.data.PurchaseMath
import com.bookah.ash.data.Smoke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class PurchaseMathTest {
    private val zone = ZoneId.of("Europe/Athens")
    private fun at(m: Int, d: Int, h: Int = 12) =
        LocalDateTime.of(2026, m, d, h, 0).atZone(zone).toInstant().toEpochMilli()

    private val now = at(12, 9, 9)
    private val today = LocalDate.of(2026, 12, 9)

    // Three tobaccos: 1 Dec, 7 Dec (6 days later), 9 Dec 08:00 open. Papers on 2 Dec.
    private val purchases = listOf(
        Purchase("t1", at(12, 1), Kind.TOBACCO, 1120, "GV 30g"),
        Purchase("p1", at(12, 2), Kind.PAPERS, 80, "Rizla"),
        Purchase("t2", at(12, 7), Kind.TOBACCO, 1120, "GV 30g", finishedAt = at(12, 8)),
        Purchase("t0", at(11, 20), Kind.TOBACCO, 1000, ""),
    )
    private val smokes = (0 until 60).map { Smoke("s$it", at(12, 1) + it * 3_600_000L * 2) } // every 2h from 1 Dec

    @Test fun uses() {
        val u = PurchaseMath.uses(purchases, smokes, now)
        assertEquals(listOf("t0", "t1", "t2"), u.map { it.purchase.id })
        assertEquals(11.0, u[0].days, 0.01)          // ended when t1 was bought
        assertEquals(6.0, u[1].days, 0.01)           // 1 Dec -> 7 Dec
        assertEquals(60, u[1].smokes)                // all 60 fall between 1 Dec and 7 Dec
        assertEquals(1.0, u[2].days, 0.01)           // finished by hand on 8 Dec
        assertTrue(u.none { it.open })
        assertNull(PurchaseMath.current(u))
        assertNull(PurchaseMath.outlook(u))
    }

    @Test fun outlookForOpenTobacco() {
        val open = purchases + Purchase("t3", at(12, 9, 8), Kind.TOBACCO, 1150, "GV 30g")
        val u = PurchaseMath.uses(open, smokes, now)
        val cur = PurchaseMath.current(u)!!
        assertEquals("t3", cur.purchase.id)
        val o = PurchaseMath.outlook(u)!!
        assertEquals(3, o.basedOn)
        assertEquals((11.0 + 6.0 + 1.0) / 3, o.avgDays, 0.01)
    }

    @Test fun spending() {
        val s = PurchaseMath.spending(purchases, smokes, today, zone, now)
        assertEquals(1120 + 80 + 1120L, s.thisMonth)
        assertEquals(3320L, s.total)
        assertEquals(3320L, s.thisYear)
        assertEquals(1660L, s.avgPerMonth)           // Nov + Dec
        assertEquals(3320.0 / 60, s.centsPerSmoke!!, 0.001)
        assertTrue(s.perYear!! > 0)
    }

    @Test fun months() {
        val m = PurchaseMath.monthSeries(purchases, 6, today, zone)
        assertEquals(6, m.size)
        assertEquals("Dec", m.last().label)
        assertEquals(2320, m.last().count)
        assertEquals(1000, m[4].count)
        val g = PurchaseMath.groups(purchases, zone)
        assertEquals(listOf("December 2026", "November 2026"), g.map { it.label })
        assertEquals("t2", g[0].baskets[0].items[0].id)
    }

    @Test fun basketsGroupItemsOfOneVisit() {
        val visit = listOf(
            Purchase("a", at(12, 5), Kind.PAPERS, 80, "", group = "v1"),
            Purchase("b", at(12, 5), Kind.TOBACCO, 1120, "GV", group = "v1"),
            Purchase("c", at(12, 5), Kind.FILTERS, 150, "", group = "v1"),
            Purchase("d", at(12, 6), Kind.OTHER, 200, "Lighter"),
        )
        val b = PurchaseMath.baskets(visit)
        assertEquals(listOf("d", "v1"), b.map { it.group })
        assertEquals(1350L, b[1].total)
        assertEquals(listOf(Kind.TOBACCO, Kind.PAPERS, Kind.FILTERS), b[1].items.map { it.kind })
        assertEquals(1550L, PurchaseMath.groups(visit, zone)[0].total)
    }

    @Test fun text() {
        assertEquals("€11.20", PurchaseMath.money(1120))
        assertEquals("€11", PurchaseMath.money(1100, short = true))
        assertEquals("€0.05", PurchaseMath.money(5))
        assertEquals(1120L, PurchaseMath.parsePrice("11,2"))
        assertEquals(1120L, PurchaseMath.parsePrice("€ 11.20"))
        assertEquals(1100L, PurchaseMath.parsePrice("11"))
        assertNull(PurchaseMath.parsePrice("0"))
        assertNull(PurchaseMath.parsePrice("abc"))
        assertNull(PurchaseMath.parsePrice("1.2.3"))
        assertEquals("6 days", PurchaseMath.days(6.0))
        assertEquals("1 day", PurchaseMath.days(1.02))
        assertEquals("6.5 days", PurchaseMath.days(6.5))
        assertEquals("5 hours", PurchaseMath.days(5.0 / 24))
    }
}
