package ca.tariqsingh.tokenprinter

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Expected bytes come from the Pi's working NiimPrintX code (packet.py, printer.py). */
class NiimbotTest {
    private fun hex(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test fun startPrintUsesTheSevenByteB1Form() =
        assertArrayEquals(hex("555501070002000000000004aaaa"), Niimbot.startPrint(2).toBytes())

    @Test fun setDimensionUsesTheSixByteB1Form() =
        assertArrayEquals(hex("55551306039f0280000209aaaa"), Niimbot.setDimension(927, 640, 2).toBytes())

    @Test fun setQuantity() = assertArrayEquals(hex("55551502000215aaaa"), Niimbot.setQuantity(2).toBytes())

    @Test fun setDensity() = assertArrayEquals(hex("555521010323aaaa"), Niimbot.setLabelDensity(3).toBytes())

    @Test fun imageRowCarriesRealBlackCountAndMsbFirstBits() {
        val row = BooleanArray(16 * 6)
        for (x in listOf(0, 1, 9, 15)) row[5 * 16 + x] = true
        assertArrayEquals(hex("55558508000500000401c0410caaaa"), Niimbot.imageRow(5, row, 16).toBytes())
    }

    @Test fun fullWidthRowFitsTheRequestedMtu() {
        val bytes = Niimbot.imageRow(0, BooleanArray(Niimbot.PRINT_WIDTH), Niimbot.PRINT_WIDTH).toBytes()
        assertEquals(93, bytes.size)
    }

    @Test fun rowDelayMatchesThePi() = assertEquals(40L, Niimbot.rowDelayMs(640))

    @Test fun parserHandlesSplitAndBackToBackReplies() {
        val parser = Niimbot.Parser()
        val a = Niimbot.Packet(0x22, byteArrayOf(1)).toBytes()
        val b = Niimbot.Packet(0xB3, byteArrayOf(0, 2, 50, 50)).toBytes()
        val all = byteArrayOf(0x01, 0x02) + a + b // leading noise
        assertTrue(parser.feed(all.copyOfRange(0, 5)).isEmpty())
        val packets = parser.feed(all.copyOfRange(5, all.size))
        assertEquals(listOf(0x22, 0xB3), packets.map { it.type })
        assertTrue(packets[0].ok)
        assertEquals(2, Niimbot.statusPage(packets[1]))
    }

    @Test fun parserSkipsBadChecksum() {
        val bad = Niimbot.Packet(0x22, byteArrayOf(1)).toBytes().also { it[5] = 0x7F }
        val good = Niimbot.Packet(0x24, byteArrayOf(1)).toBytes()
        assertEquals(listOf(0x24), Niimbot.Parser().feed(bad + good).map { it.type })
    }

    @Test fun tokenSitsAtTheLeftOfThePrintBitmap() {
        val token = BooleanArray(3 * 2) { true }
        val out = Niimbot.onPrintCanvas(token, 3, 2)
        assertEquals(Niimbot.PRINT_WIDTH * 2, out.size)
        assertTrue(out[0] && out[2] && !out[3])
        assertTrue(out[Niimbot.PRINT_WIDTH] && !out[Niimbot.PRINT_WIDTH + 3])
    }

    private fun hex(p: Niimbot.Packet) = p.toBytes().joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    @Test
    fun blankRowsArePackedIntoOneEmptyRowsPacket() {
        val width = 16
        val black = BooleanArray(width * 5)
        val packets = Niimbot.encodeImage(black, width, 5)
        assertEquals(1, packets.size)
        assertEquals(0, packets[0].firstRow)
        assertEquals(5, packets[0].rows)
        // 55 55 | 84 | 03 | y=0000 | 5 rows | checksum | AA AA (niimbluelib's printEmptySpace)
        assertEquals("55 55 84 03 00 00 05 82 AA AA", hex(packets[0].packet))
    }

    @Test
    fun identicalRowsShareOnePacketWithARepeatCount() {
        val width = 16
        val black = BooleanArray(width * 6)
        // Rows 1-3: the first pixel black; row 4: blank; row 5: the last pixel black.
        for (y in 1..3) black[y * width] = true
        black[5 * width + 15] = true
        val packets = Niimbot.encodeImage(black, width, 6)
        assertEquals(listOf(0, 1, 4, 5), packets.map { it.firstRow })
        assertEquals(listOf(1, 3, 1, 1), packets.map { it.rows })
        assertEquals(listOf(0x84, 0x85, 0x84, 0x85), packets.map { it.packet.type })
        // 0x85: y=0001 | 1 black dot as 3 bytes | repeat 3 | bits 80 00 (same layout as the Pi's rows)
        assertEquals("00 01 00 00 01 03 80 00", packets[1].packet.data.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) })
        assertEquals("00 05 00 00 01 01 00 01", packets[3].packet.data.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) })
    }

    @Test
    fun runsStopAt255Rows() {
        val width = 8
        val packets = Niimbot.encodeImage(BooleanArray(width * 600), width, 600)
        assertEquals(listOf(255, 255, 90), packets.map { it.rows })
        assertEquals(listOf(0, 255, 510), packets.map { it.firstRow })
    }

    @Test
    fun packedRowsMatchUnpackedRowsWhenNothingRepeats() {
        val width = 640
        val height = 3
        val black = BooleanArray(width * height) { (it * 7919) % 5 == 0 && it / width != 1 || it % width == it / width }
        val packed = Niimbot.encodeImage(black, width, height)
        assertEquals(height, packed.size)
        for (y in 0 until height) {
            assertEquals(hex(Niimbot.imageRow(y, black, width)), hex(packed[y].packet))
        }
    }
}
