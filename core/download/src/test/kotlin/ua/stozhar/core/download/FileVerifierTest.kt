package ua.stozhar.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FileVerifierTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val verifier = DefaultFileVerifier()

    @Test
    fun `accepts file matching the expected sha256`() {
        val bytes = "Stozhar offline map".toByteArray()
        val file = writeFile("ukraine.map", bytes)
        val spec =
            DownloadSpecTestFixtures.spec(
                expectedSha256 = sha256Hex(bytes),
                expectedSizeBytes = bytes.size.toLong(),
            )

        val outcome = verifier.verify(file, spec)

        assertTrue(outcome is VerificationOutcome.Valid)
        assertEquals(sha256Hex(bytes), (outcome as VerificationOutcome.Valid).sha256)
    }

    @Test
    fun `accepts uppercase expected sha256`() {
        val bytes = "Stozhar offline map".toByteArray()
        val file = writeFile("ukraine.map", bytes)
        val spec =
            DownloadSpecTestFixtures.spec(
                expectedSha256 = sha256Hex(bytes).uppercase(),
                expectedSizeBytes = bytes.size.toLong(),
            )

        val outcome = verifier.verify(file, spec)

        assertTrue(outcome is VerificationOutcome.Valid)
        assertEquals(sha256Hex(bytes), (outcome as VerificationOutcome.Valid).sha256)
    }

    @Test
    fun `reports a checksum mismatch with both digests`() {
        val bytes = "corrupted".toByteArray()
        val file = writeFile("ukraine.map", bytes)
        val expected = "0".repeat(64)
        val spec = DownloadSpecTestFixtures.spec(expectedSha256 = expected, expectedSizeBytes = bytes.size.toLong())

        val outcome = verifier.verify(file, spec)

        val failure = (outcome as VerificationOutcome.Invalid).failure
        assertTrue(failure is IntegrityFailure.ChecksumMismatch)
        assertEquals(expected, (failure as IntegrityFailure.ChecksumMismatch).expected)
        assertEquals(sha256Hex(bytes), failure.actual)
        assertEquals("checksum_mismatch", failure.code)
    }

    @Test
    fun `reports a size mismatch before hashing`() {
        val bytes = "short".toByteArray()
        val file = writeFile("ukraine.map", bytes)
        val spec = DownloadSpecTestFixtures.spec(expectedSha256 = "0".repeat(64), expectedSizeBytes = 10L)

        val outcome = verifier.verify(file, spec)

        val failure = (outcome as VerificationOutcome.Invalid).failure
        assertTrue(failure is IntegrityFailure.SizeMismatch)
        assertEquals(10L, (failure as IntegrityFailure.SizeMismatch).expected)
        assertEquals(5L, failure.actual)
    }

    @Test
    fun `opens a plain file when no checksum is published`() {
        val bytes = "plain payload".toByteArray()
        val file = writeFile("geonames.zip", bytes)
        val spec = DownloadSpecTestFixtures.spec(expectedSizeBytes = bytes.size.toLong())

        val outcome = verifier.verify(file, spec)

        assertTrue(outcome is VerificationOutcome.Valid)
        assertNull((outcome as VerificationOutcome.Valid).sha256)
    }

    @Test
    fun `opens a zip archive when no checksum is published`() {
        val bytes = zipBytes()
        val file = writeFile("ukraine.map", bytes)
        val spec = DownloadSpecTestFixtures.spec(expectedSizeBytes = bytes.size.toLong())

        val outcome = verifier.verify(file, spec)

        assertTrue(outcome is VerificationOutcome.Valid)
    }

    @Test
    fun `rejects a truncated zip archive detected by the open check`() {
        val valid = zipBytes()
        val truncated = valid.copyOf(valid.size / 2)
        val file = writeFile("ukraine.map", truncated)
        val spec = DownloadSpecTestFixtures.spec(expectedSizeBytes = truncated.size.toLong())

        val outcome = verifier.verify(file, spec)

        val failure = (outcome as VerificationOutcome.Invalid).failure
        assertTrue(failure is IntegrityFailure.Unreadable)
        assertEquals("unreadable", failure.code)
    }

    @Test
    fun `rejects a missing or empty file`() {
        val spec = DownloadSpecTestFixtures.spec()
        val missing = verifier.verify(File(temporaryFolder.root, "absent.map"), spec)
        assertTrue((missing as VerificationOutcome.Invalid).failure is IntegrityFailure.Unreadable)

        val empty = writeFile("empty.map", ByteArray(0))
        val emptyOutcome = verifier.verify(empty, spec)
        assertTrue((emptyOutcome as VerificationOutcome.Invalid).failure is IntegrityFailure.Unreadable)
    }

    @Test
    fun `open check rejects non zip garbage only when it is unreadable`() {
        val check = FileOpenCheck()
        val plain = writeFile("plain.bin", "not an archive".toByteArray())
        assertTrue(check.canOpen(plain))
        assertFalse(check.canOpen(File(temporaryFolder.root, "absent.bin")))
    }

    private fun writeFile(
        name: String,
        bytes: ByteArray,
    ): File {
        val file = File(temporaryFolder.root, name)
        file.writeBytes(bytes)
        return file
    }

    private fun zipBytes(): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("guide.txt"))
            zip.write("Stozhar guide".toByteArray())
            zip.closeEntry()
        }
        return output.toByteArray()
    }
}

internal fun sha256Hex(bytes: ByteArray): String {
    val digest =
        java.security.MessageDigest
            .getInstance("SHA-256")
            .digest(bytes)
    return Sha256Digest.toHex(digest)
}
