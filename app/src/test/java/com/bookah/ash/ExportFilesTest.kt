package com.bookah.ash

import com.bookah.ash.data.ExportFiles
import com.bookah.ash.data.Kind
import com.bookah.ash.data.PastPlan
import com.bookah.ash.data.Plan
import com.bookah.ash.data.PlanMath
import com.bookah.ash.data.Purchase
import com.bookah.ash.data.Smoke
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ExportFilesTest {
    private val zone = ZoneId.of("Europe/Athens")
    private fun at(h: Int) = LocalDateTime.of(2026, 12, 12, h, 5, 0).atZone(zone).toInstant().toEpochMilli()

    @Test fun smokesCsv() {
        val csv = ExportFiles.smokesCsv(
            listOf(
                Smoke("b", at(9), listOf("Coffee", "Work break"), "said \"just one\", again"),
                Smoke("a", at(8)),
            ),
            zone,
        )
        assertEquals(
            "date,time,reasons,note\n" +
                "2026-12-12,08:05:00,,\n" +
                "2026-12-12,09:05:00,Coffee; Work break,\"said \"\"just one\"\", again\"\n",
            csv,
        )
    }

    @Test fun purchasesCsv() {
        val csv = ExportFiles.purchasesCsv(
            listOf(
                Purchase("p2", at(10), Kind.PAPERS, 80, "Rizla", group = "visit1234567"),
                Purchase("p1", at(10), Kind.TOBACCO, 1120, "GV 30g", group = "visit1234567"),
            ),
            zone,
        )
        assertEquals(
            "date,time,visit,item,name,price_eur,finished\n" +
                "2026-12-12,10:05:00,visit123,Tobacco,GV 30g,11.20,\n" +
                "2026-12-12,10:05:00,visit123,Papers,Rizla,0.80,\n",
            csv,
        )
    }

    @Test fun daysWithPlanLimits() {
        val d0 = LocalDate.of(2026, 12, 14)
        fun t(d: LocalDate, h: Int) = LocalDateTime.of(d, java.time.LocalTime.of(h, 0)).atZone(zone).toInstant().toEpochMilli()
        val plan = Plan(d0.plusDays(1), 21, 12, d0.plusDays(22)) // starts 15 Dec, limit 10 first
        val smokes = (0 until 12).map { Smoke("a$it", t(d0, 8 + it)) } +       // 14 Dec: 12, no plan yet
            (0 until 9).map { Smoke("b$it", t(d0.plusDays(1), 8 + it)) } +       // 15 Dec: 9 of 10
            (0 until 11).map { Smoke("c$it", t(d0.plusDays(2), 8 + it)) }        // 16 Dec: 11 of 10
        val purchases = listOf(Purchase("p", t(d0.plusDays(1), 12), Kind.TOBACCO, 1120, "GV"))
        val rows = ExportFiles.days(smokes, purchases, listOf(t(d0.plusDays(2), 20)), plan, emptyList(), d0.plusDays(2), zone)
        assertEquals(3, rows.size)
        assertEquals(
            "date,smokes,plan_limit,vs_limit,within_limit,cravings_beaten,spent_eur\n" +
                "2026-12-14,12,,,,0,\n" +
                "2026-12-15,9,10,-1,yes,0,11.20\n" +
                "2026-12-16,11,10,+1,no,1,\n",
            ExportFiles.daysCsv(rows),
        )
    }

    @Test fun pastPlansKeepTheirLimits() {
        val d0 = LocalDate.of(2026, 12, 1)
        val old = Plan(d0, 14, 10, d0.plusDays(14))
        val past = listOf(PastPlan(old, d0.plusDays(5)))          // ended on 6 Dec
        val current = Plan(d0.plusDays(10), 0, 10, d0.plusDays(17))
        assertEquals(PlanMath.limitOn(old, d0), PlanMath.dailyLimit(d0, current, past))
        assertEquals(null, PlanMath.dailyLimit(d0.plusDays(7), current, past)) // gap between plans
        assertEquals(0, PlanMath.dailyLimit(d0.plusDays(17), current, past))  // quit day
    }
}
