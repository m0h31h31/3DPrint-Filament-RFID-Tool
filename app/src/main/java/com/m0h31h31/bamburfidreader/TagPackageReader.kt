package com.m0h31h31.bamburfidreader

import net.lingala.zip4j.ZipFile as LegacyZipFile
import net.lingala.zip4j.io.inputstream.ZipInputStream as LegacyZipInputStream
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.channels.FileChannel.MapMode
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Both the download and the local copy live in the app's private cache. */
internal class TagPackageReader(private val file: File, private val password: CharArray) {
    /** Consume the sequence inside the callback. An oversized tag is represented by null. */
    fun <T> read(consume: (total: Int, entries: Sequence<Pair<String, String?>>) -> T): T {
        val encrypted = RandomAccessFile(file, "r").use { it.readInt() == M0RF }
        if (!encrypted) return readLegacy(consume)

        val plain = File.createTempFile("tag_import_", ".zip", file.parentFile)
        try {
            decryptTo(plain)
            // Check the central directory before opening a transaction. Keep no list of payloads.
            val total = ZipFile(plain).use { zip ->
                zip.entries().asSequence().count { !it.isDirectory && isTag(it.name) }
            }
            return ZipInputStream(plain.inputStream().buffered(IO_BUFFER)).use { zip ->
                val entries = sequence {
                    val buffer = ByteArray(MAX_TAG_BYTES + 1)
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (!entry.isDirectory && isTag(entry.name)) {
                            yield(entry.name to readTag(zip, buffer))
                        }
                        zip.closeEntry()
                    }
                }
                consume(total, entries.constrainOnce())
            }
        } finally {
            plain.delete()
        }
    }

    // M0RF + 16-byte salt + 12-byte nonce + ciphertext + 16-byte GCM tag.
    // Map both files so Android's direct-buffer cipher can authenticate in one call
    // without retaining multiple ZIP-sized byte arrays on the Java heap. Never parse
    // the output until doFinal has authenticated the complete package.
    private fun decryptTo(plain: File) {
        RandomAccessFile(file, "r").use { input ->
            val size = input.length() - HEADER_BYTES
            if (size <= 16 || size > Int.MAX_VALUE) throw ZipException("Invalid M0RF length")
            input.seek(4)
            val salt = ByteArray(16).also(input::readFully)
            val nonce = ByteArray(12).also(input::readFully)
            val spec = PBEKeySpec(password, salt, 100_000, 256)
            val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key.encoded, "AES"), GCMParameterSpec(128, nonce))
            RandomAccessFile(plain, "rw").use { output ->
                val encrypted = input.channel.map(MapMode.READ_ONLY, HEADER_BYTES, size)
                val decrypted = output.channel.map(MapMode.READ_WRITE, 0, size - 16)
                if (cipher.doFinal(encrypted, decrypted).toLong() != size - 16) {
                    throw ZipException("Invalid decrypted ZIP length")
                }
            }
        }
    }

    private fun <T> readLegacy(consume: (Int, Sequence<Pair<String, String?>>) -> T): T {
        // zip4j handles both ordinary ZIPs and the old per-entry WZ_AES format.
        val total = LegacyZipFile(file).use { zip ->
            zip.fileHeaders.count { !it.isDirectory && isTag(it.fileName) }
        }
        return LegacyZipInputStream(file.inputStream().buffered(IO_BUFFER), password).use { zip ->
            val entries = sequence {
                val buffer = ByteArray(MAX_TAG_BYTES + 1)
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory && isTag(entry.fileName)) {
                        yield(entry.fileName to readTag(zip, buffer))
                    }
                }
            }
            consume(total, entries.constrainOnce())
        }
    }

    private fun isTag(path: String) = path.endsWith(".txt", ignoreCase = true)

    private fun readTag(input: InputStream, buffer: ByteArray): String? {
        var used = 0
        while (used < buffer.size) {
            val n = input.read(buffer, used, buffer.size - used)
            if (n < 0) return String(buffer, 0, used, Charsets.UTF_8)
            used += n
        }
        // Drain even discarded entries so that CRC/MAC checks run before committing.
        while (input.read(buffer) != -1) { /* discard */ }
        return null
    }

    private companion object {
        const val M0RF = 0x4D305246
        const val HEADER_BYTES = 32L
        const val IO_BUFFER = 64 * 1024
        // A normal 64-block hex dump is about 2 KiB, plus optional whitespace.
        const val MAX_TAG_BYTES = 64 * 1024
    }
}
