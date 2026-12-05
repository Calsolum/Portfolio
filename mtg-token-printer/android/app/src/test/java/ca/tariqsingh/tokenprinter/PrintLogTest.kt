package ca.tariqsingh.tokenprinter

import org.junit.Assert.assertTrue
import org.junit.Test

class PrintLogTest {
    @Test
    fun onTimePacketsReportNoPause() {
        val log = PrintLog(packets = 100, rows = 400, pauseMs = 10, mode = "fast")
        for (i in 0 until 100) log.packet(i, i * 4, 1_000L + i * 10, writeMs = 3)
        val s = log.summary(3_000, "Printed")
        assertTrue(s, s.contains("100 of 100 packets (400 rows)"))
        assertTrue(s, s.contains("No packet went out late"))
        assertTrue(s, s.contains("The printer sent nothing"))
    }

    @Test
    fun aLatePacketAndPrinterMessagesAreNamed() {
        val log = PrintLog(packets = 10, rows = 10, pauseMs = 40, mode = "Pi pace")
        var t = 0L
        for (i in 0 until 10) {
            t += if (i == 6) 400 else 40
            log.packet(i, i, t, writeMs = if (i == 6) 350 else 2)
            if (i == 6) log.printerSaid(0xD3, byteArrayOf(0x01, 0x2C), t)
        }
        val s = log.summary(t, "Printed")
        assertTrue(s, s.contains("Longest gap: 400 ms at packet 6 (row 6)"))
        assertTrue(s, s.contains("packet 6 (row 6): 400 ms after the last (write took 350 ms)"))
        assertTrue(s, s.contains("near row 6: 0xD3 [01 2C]"))
    }
}
