package com.m0h31h31.bamburfidreader.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TagDumpTest {
    private val block = "00".repeat(16)
    private val lines = List(64) { if (it == 4) "00112233dEab66778899aabbccddeeff" else block }

    @Test
    fun snapmakerListAndFullReadAgreeOnSpacedLowercaseDump() {
        val dump = lines.joinToString("\r\n\r\n") { "  " + it.chunked(2).joinToString(" ") + " " }
        val parsed = requireNotNull(TagDump.parse(dump))
        assertEquals(64, parsed.size)
        assertArrayEquals(
            byteArrayOf(0, 17, 34, 51, -34, -85, 102, 119, -120, -103, -86, -69, -52, -35, -18, -1),
            parsed[4]
        )
        assertEquals(0xabde, TagDump.snapmakerSubType(dump))
    }

    @Test
    fun bothReadsRejectIncompleteExtraAndCorruptLastBlocks() {
        val incomplete = lines.dropLast(1)
        val cases = listOf(
            incomplete,
            lines + block,
            incomplete + ("x" + block.drop(1)),
            incomplete + block.drop(1)
        )
        for (bad in cases) {
            val dump = bad.joinToString("\n")
            assertNull(TagDump.snapmakerSubType(dump))
            assertNull(TagDump.parse(dump))
        }
    }
}
