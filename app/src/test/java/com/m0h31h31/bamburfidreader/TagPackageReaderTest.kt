package com.m0h31h31.bamburfidreader

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import net.lingala.zip4j.io.outputstream.ZipOutputStream as Zip4jOutputStream
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TagPackageReaderTest {
    @get:Rule val temp = TemporaryFolder()

    private val password get() = "test-package-only".toCharArray()

    @Test
    fun plainZipCountsOnlyTextFilesAndPreservesTheirPathsAndUtf8() {
        val first = "a/tag.TXT" to "Café 🎨\r\n"
        val second = "b/tag.txt" to ""
        val archive = plainZip("a/" to "", first, "metadata.json" to "{}", second)
        assertContents(archive, first, second)
    }

    @Test
    fun authenticatedM0rfReadsNestedEntries() {
        val tag = "nested/first.TxT" to "sample\n"
        val archive = plainZip(tag, "skip.bin" to "not a tag")
        assertContents(m0rf(archive), tag)
    }

    @Test
    fun damagedM0rfAuthenticationTagIsRejectedBeforeCallingConsumer() {
        val archive = m0rf(plainZip("tag.txt" to "valid"))
        archive[archive.lastIndex] = (archive.last().toInt() xor 1).toByte()
        val reader = TagPackageReader(fileFor(archive), password)
        assertThrows(Exception::class.java) {
            reader.read<Unit> { _, _ -> throw AssertionError("Unauthenticated package reached the consumer") }
        }
    }

    @Test
    fun legacyAesZipRequiresTheCorrectPassword() {
        val tag = "legacy/tag.txt" to "legacy payload"
        val buffer = ByteArrayOutputStream()
        Zip4jOutputStream(buffer, password).use { zip ->
            zip.putNextEntry(ZipParameters().apply {
                fileNameInZip = tag.first
                setEncryptFiles(true)
                encryptionMethod = EncryptionMethod.AES
                aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
            })
            zip.write(tag.second.toByteArray())
            zip.closeEntry()
        }
        val archive = buffer.toByteArray()
        assertContents(archive, tag)
        val reader = TagPackageReader(fileFor(archive), "wrong".toCharArray())
        assertThrows(Exception::class.java) { reader.read { _, entries -> entries.toList() } }
    }

    @Test
    fun byteLimitIncludesExactBoundaryAndOversizedEntryDoesNotHideNextTag() {
        val boundary = "é".repeat(32 * 1024)
        val first = "exact.txt" to boundary
        val last = "next.txt" to "still readable"
        val archive = plainZip(first, "large.txt" to (boundary + "x"), last)
        assertContents(archive, first, "large.txt" to null, last)
    }

    @Test
    fun truncatedZipHeaderIsRejected() {
        val truncated = plainZip("tag.txt" to "sample").copyOf(12)
        val reader = TagPackageReader(fileFor(truncated), password)
        assertThrows(Exception::class.java) { reader.read { _, entries -> entries.toList() } }
    }

    private fun assertContents(archive: ByteArray, vararg expected: Pair<String, String?>) {
        val reader = TagPackageReader(fileFor(archive), password)
        val actual = reader.read { total, entries -> total to entries.toList() }
        assertEquals(expected.size to expected.toList(), actual)
    }

    private fun fileFor(bytes: ByteArray): File = temp.newFile().apply { writeBytes(bytes) }

    private fun plainZip(vararg files: Pair<String, String>): ByteArray {
        val buffer = ByteArrayOutputStream()
        ZipOutputStream(buffer).use { zip ->
            for ((name, text) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        return buffer.toByteArray()
    }

    private fun m0rf(zip: ByteArray): ByteArray {
        val salt = ByteArray(16) { it.toByte() }
        val nonce = ByteArray(12) { (it + 16).toByte() }
        val spec = PBEKeySpec(password, salt, 100_000, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key.encoded, "AES"), GCMParameterSpec(128, nonce))
        return "M0RF".toByteArray() + salt + nonce + cipher.doFinal(zip)
    }
}
