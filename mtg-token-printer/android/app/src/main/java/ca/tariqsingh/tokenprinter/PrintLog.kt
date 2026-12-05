package ca.tariqsingh.tokenprinter

/**
 * Timings for one print, so a pause can be traced: a late packet (the phone held it up), a
 * slow write (the Bluetooth link), or something the printer said while rows were going out.
 * [summary] is what Settings → Print log shows and shares.
 */
class PrintLog(private val packets: Int, private val rows: Int, private val pauseMs: Long, private val mode: String) {
    private var start = -1L
    private var last = -1L
    private var maxGap = 0L
    private var maxGapAt = ""
    private var maxWrite = 0L
    private var maxWriteAt = ""
    private val late = mutableListOf<String>()
    private val said = mutableListOf<String>()
    private var sent = 0
    private var currentRow = 0

    /** Call as each packet starts sending: its index, first row, the time, and how long the previous write took. */
    @Synchronized
    fun packet(i: Int, row: Int, nowMs: Long, writeMs: Long) {
        if (start < 0) start = nowMs
        currentRow = row
        if (last >= 0) {
            val gap = nowMs - last
            if (gap > maxGap) { maxGap = gap; maxGapAt = "packet $i (row $row)" }
            // Late by more than a few gaps' worth: long enough for the printer to notice.
            if (gap > maxOf(pauseMs * 5 / 2, 100) && late.size < 20) {
                late += "packet $i (row $row): ${gap} ms after the last (write took ${writeMs} ms)"
            }
        }
        if (writeMs > maxWrite) { maxWrite = writeMs; maxWriteAt = "packet $i (row $row)" }
        last = nowMs
        sent++
    }

    /** A packet the printer sent while rows were going out. */
    @Synchronized
    fun printerSaid(type: Int, data: ByteArray, nowMs: Long) {
        if (said.size >= 30) return
        val at = if (start >= 0) "${nowMs - start} ms in" else "before rows"
        val hex = data.take(16).joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
        said += "$at, near row $currentRow: 0x%02X [%s]".format(type, hex)
    }

    @Synchronized
    fun summary(endMs: Long, result: String): String = buildString {
        val total = if (start >= 0) endMs - start else 0
        append("$result. Mode: $mode.\n")
        append("$sent of $packets packets ($rows rows) in ${total / 1000.0} s, one every $pauseMs ms.\n")
        append("Longest gap: $maxGap ms at $maxGapAt. Slowest Bluetooth write: $maxWrite ms at $maxWriteAt.\n")
        if (late.isEmpty()) append("No packet went out late.\n") else {
            append("Late packets (the printer may have paused here):\n")
            late.forEach { append("  $it\n") }
        }
        if (said.isEmpty()) append("The printer sent nothing while rows were going out.") else {
            append("The printer sent:\n")
            said.forEach { append("  $it\n") }
        }
    }.trimEnd()
}
