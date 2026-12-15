package com.m0h31h31.bamburfidreader.data

/** A tag dump contains 64 nonblank lines, each encoding one 16-byte block. */
internal object TagDump {
    private inline fun visitBlocks(content: String, visit: (Int, String) -> Unit): Boolean {
        var index = 0
        for (line in content.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val hex = trimmed.replace(" ", "")
            if (index == 64 || hex.length != 32 ||
                !hex.all { it in '0'..'9' || it in 'A'..'F' || it in 'a'..'f' }
            ) return false
            visit(index++, hex)
        }
        return index == 64
    }

    private fun byteAt(hex: String, offset: Int): Int =
        (hex[offset * 2].digitToInt(16) shl 4) or hex[offset * 2 + 1].digitToInt(16)

    fun parse(content: String): List<ByteArray?>? {
        val blocks = ArrayList<ByteArray>(64)
        val valid = visitBlocks(content) { _, hex ->
            blocks.add(ByteArray(16) { byteAt(hex, it).toByte() })
        }
        return if (valid) blocks else null
    }

    /** The list needs only the little-endian subtype, but still excludes malformed dumps. */
    fun snapmakerSubType(content: String): Int? {
        var subType = 0
        val valid = visitBlocks(content) { index, hex ->
            if (index == 4) subType = byteAt(hex, 4) or (byteAt(hex, 5) shl 8)
        }
        return if (valid) subType else null
    }
}
