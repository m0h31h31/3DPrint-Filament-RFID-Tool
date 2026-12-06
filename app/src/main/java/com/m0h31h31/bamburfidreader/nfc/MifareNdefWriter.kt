package com.m0h31h31.bamburfidreader.nfc

private const val BLOCK_SIZE = 16

internal data class MifareNdefBlock(val sector: Int, val index: Int)

internal sealed interface MifareNdefWriteResult {
    data object Success : MifareNdefWriteResult
    data class InsufficientCapacity(val capacity: Int) : MifareNdefWriteResult
    data class AuthenticationFailed(val sector: Int) : MifareNdefWriteResult
    data class BlockWriteFailed(val block: Int) : MifareNdefWriteResult
    data class BlockReadFailed(val block: Int) : MifareNdefWriteResult
    data object VerifyMismatch : MifareNdefWriteResult
}

internal fun writeMifareNdefTlv(
    tlv: ByteArray,
    blocks: List<MifareNdefBlock>,
    authenticateSector: (Int) -> Boolean,
    writeBlock: (Int, ByteArray, () -> Boolean) -> Boolean,
    readBlock: (Int, () -> Boolean) -> ByteArray?
): MifareNdefWriteResult {
    require(tlv.isNotEmpty())
    val capacity = blocks.size * BLOCK_SIZE
    if (tlv.size > capacity) return MifareNdefWriteResult.InsufficientCapacity(capacity)

    val requiredBlocks = blocks.take((tlv.size + BLOCK_SIZE - 1) / BLOCK_SIZE)
    for (sector in requiredBlocks.map { it.sector }.distinct()) {
        if (!authenticateSector(sector)) return MifareNdefWriteResult.AuthenticationFailed(sector)
    }

    fun paddedBlock(index: Int): ByteArray {
        val offset = index * BLOCK_SIZE
        return tlv.copyOfRange(offset, minOf(offset + BLOCK_SIZE, tlv.size)).copyOf(BLOCK_SIZE)
    }

    val first = requiredBlocks.first()
    if (requiredBlocks.size > 1) {
        // Publish the NDEF length only after all of the tail blocks have been written.
        val emptyTlv = byteArrayOf(0x03, 0, 0xFE.toByte()).copyOf(BLOCK_SIZE)
        if (!writeBlock(first.index, emptyTlv) { authenticateSector(first.sector) }) {
            return MifareNdefWriteResult.BlockWriteFailed(first.index)
        }
        for (index in 1 until requiredBlocks.size) {
            val block = requiredBlocks[index]
            if (!writeBlock(block.index, paddedBlock(index)) { authenticateSector(block.sector) }) {
                return MifareNdefWriteResult.BlockWriteFailed(block.index)
            }
        }
    }
    if (!writeBlock(first.index, paddedBlock(0)) { authenticateSector(first.sector) }) {
        return MifareNdefWriteResult.BlockWriteFailed(first.index)
    }

    val readBack = ByteArray(tlv.size)
    for ((index, block) in requiredBlocks.withIndex()) {
        val data = readBlock(block.index) { authenticateSector(block.sector) }
            ?: return MifareNdefWriteResult.BlockReadFailed(block.index)
        if (data.size != BLOCK_SIZE) return MifareNdefWriteResult.BlockReadFailed(block.index)
        val offset = index * BLOCK_SIZE
        data.copyInto(readBack, offset, endIndex = minOf(BLOCK_SIZE, tlv.size - offset))
    }
    return if (readBack.contentEquals(tlv)) {
        MifareNdefWriteResult.Success
    } else {
        MifareNdefWriteResult.VerifyMismatch
    }
}
