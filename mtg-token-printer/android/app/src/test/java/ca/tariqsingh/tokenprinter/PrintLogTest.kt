package ca.tariqsingh.tokenprinter

import org.junit.Assert.assertTrue
import org.junit.Test

class PrintLogTest {
    @Test
    fun onTimeRowsReportNoPause() {
        val log = PrintLog(rows = 100, pauseMs = 40)
        for (y in 0 until 100) log.row(y, 1_000L + y * 40, writeMs = 3)
        val s = log.summary(5_000, "Printed")
        assertTrue(s, s.contains("100 of 100 rows"))
        assertTrue(s, s.contains("No row was late"))
    }

    @Test
    fun aLateRowIsNamed() {
        val log = PrintLog(rows = 10, pauseMs = 40)
        var t = 0L
        for (y in 0 until 10) {
            t += if (y == 6) 400 else 40
            log.row(y, t, writeMs = if (y == 6) 350 else 2)
        }
        val s = log.summary(t, "Printed")
        assertTrue(s, s.contains("Longest gap between rows: 400 ms at row 6"))
        assertTrue(s, s.contains("row 6: 400 ms after the last (write took 350 ms)"))
    }
}
