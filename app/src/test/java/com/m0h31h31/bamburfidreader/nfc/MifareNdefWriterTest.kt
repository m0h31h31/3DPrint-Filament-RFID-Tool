package com.m0h31h31.bamburfidreader.nfc

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MifareNdefWriterTest {
    private val blocks = listOf(MifareNdefBlock(1, 4), MifareNdefBlock(2, 8), MifareNdefBlock(3, 12))
    private val tlv = byteArrayOf(0x03, 18) + ByteArray(18) { it.toByte() } + byteArrayOf(0xFE.toByte())

    @Test
    fun authenticatesTheCurrentSectorForWriteRetryAndReadBack() {
        val card = TestCard()
        val result = writeMifareNdefTlv(tlv, blocks, card::authenticate, card::write, card::read)

        assertEquals(MifareNdefWriteResult.Success, result)
        assertEquals(listOf(4, 8, 4), card.writes)
        assertEquals(listOf(4, 8), card.reads)
        assertTrue(3 !in card.authenticatedSectors)
        assertArrayEquals(tlv.copyOfRange(0, 16), card.data.getValue(4))
        assertArrayEquals(tlv.copyOfRange(16, tlv.size).copyOf(16), card.data.getValue(8))
    }

    @Test
    fun stopsAtAWriteFailureAndKeepsTheIncompleteMessageUnpublished() {
        val card = TestCard(unwritableBlock = 8)
        val result = writeMifareNdefTlv(tlv, blocks, card::authenticate, card::write, card::read)

        assertEquals(MifareNdefWriteResult.BlockWriteFailed(8), result)
        assertEquals(listOf(4, 8), card.writes)
        assertArrayEquals(byteArrayOf(0x03, 0, 0xFE.toByte()), card.data.getValue(4).copyOf(3))
        assertTrue(card.reads.isEmpty())
    }

    @Test
    fun doesNotAlterTheTagWhenARequiredSectorCannotBeAuthenticated() {
        val card = TestCard(lockedSector = 2)
        val result = writeMifareNdefTlv(tlv, blocks, card::authenticate, card::write, card::read)

        assertEquals(MifareNdefWriteResult.AuthenticationFailed(2), result)
        assertTrue(card.writes.isEmpty())
    }

    private class TestCard(
        private val unwritableBlock: Int? = null,
        private val lockedSector: Int? = null
    ) {
        private var activeSector: Int? = null
        val authenticatedSectors = mutableListOf<Int>()
        val writes = mutableListOf<Int>()
        val reads = mutableListOf<Int>()
        val data = mutableMapOf<Int, ByteArray>()

        fun authenticate(sector: Int): Boolean {
            authenticatedSectors += sector
            activeSector = sector.takeUnless { it == lockedSector }
            return activeSector != null
        }

        fun write(block: Int, content: ByteArray, authenticateBlock: () -> Boolean): Boolean {
            // A disconnected session has to authenticate again before retrying the block.
            activeSector = null
            if (!authenticateBlock() || activeSector != block / 4) return false
            writes += block
            if (block == unwritableBlock) return false
            data[block] = content.copyOf()
            return true
        }

        fun read(block: Int, authenticateBlock: () -> Boolean): ByteArray? {
            if (!authenticateBlock() || activeSector != block / 4) return null
            reads += block
            return data[block]
        }
    }
}
