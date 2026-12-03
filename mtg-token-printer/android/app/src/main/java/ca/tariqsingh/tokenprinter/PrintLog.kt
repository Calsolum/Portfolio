package ca.tariqsingh.tokenprinter

/**
 * Row timings for one print, so a pause can be traced to the phone (a late row) or the
 * Bluetooth link (a slow write). [summary] is what Settings → Print log shows.
 */
class PrintLog(private val rows: Int, private val pauseMs: Long) {
    private var start = -1L
    private var last = -1L
    private var maxGap = 0L
    private var maxGapRow = -1
    private var maxWrite = 0L
    private var maxWriteRow = -1
    private val late = mutableListOf<String>()
    private var sent = 0

    /** Call as each row starts sending, with the time and how long the previous write took. */
    fun row(y: Int, nowMs: Long, writeMs: Long) {
        if (start < 0) start = nowMs
        if (last >= 0) {
            val gap = nowMs - last
            if (gap > maxGap) { maxGap = gap; maxGapRow = y }
            // A row more than 2½ row-times late is long enough for the printer to stop.
            if (gap > pauseMs * 5 / 2 && late.size < 20) late += "row $y: ${gap} ms after the last (write took ${writeMs} ms)"
        }
        if (writeMs > maxWrite) { maxWrite = writeMs; maxWriteRow = y }
        last = nowMs
        sent++
    }

    fun summary(endMs: Long, result: String): String = buildString {
        val total = if (start >= 0) endMs - start else 0
        append("$result. $sent of $rows rows in ${total / 1000.0} s (aim: one every $pauseMs ms).\n")
        append("Longest gap between rows: $maxGap ms at row $maxGapRow. Slowest Bluetooth write: $maxWrite ms at row $maxWriteRow.\n")
        if (late.isEmpty()) append("No row was late enough to make the printer stop.") else {
            append("Late rows (the printer may have paused here):\n")
            late.forEach { append("  $it\n") }
        }
    }.trimEnd()
}
