package com.bookah.ash

import com.bookah.ash.data.ExportFiles
import com.bookah.ash.data.Kind
import com.bookah.ash.data.Purchase
import com.bookah.ash.data.Smoke
import org.junit.Assert.assertEquals
import org.junit.Test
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
}
