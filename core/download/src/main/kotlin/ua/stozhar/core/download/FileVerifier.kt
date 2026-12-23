package ua.stozhar.core.download

import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.zip.ZipFile

/** Reason why a downloaded file failed integrity verification. */
sealed class IntegrityFailure(
    val code: String,
) {
    /** SHA-256 of the file differs from the checksum published by the source. */
    data class ChecksumMismatch(
        val expected: String,
        val actual: String,
    ) : IntegrityFailure("checksum_mismatch")

    /** File size differs from the expected or announced size. */
    data class SizeMismatch(
        val expected: Long,
        val actual: Long,
    ) : IntegrityFailure("size_mismatch")

    /** The file cannot be opened or a ZIP container inside it is corrupt. */
    data class Unreadable(
        val detail: String?,
    ) : IntegrityFailure("unreadable")
}

/** Result of checking a downloaded file. */
sealed interface VerificationOutcome {
    /** The file is intact; [sha256] is set when a checksum was verified. */
    data class Valid(
        val sha256: String?,
    ) : VerificationOutcome

    /** The file is corrupt or truncated and must not be installed. */
    data class Invalid(
        val failure: IntegrityFailure,
    ) : VerificationOutcome
}

/** Verifies a downloaded `.part` file before it replaces the installed version. */
fun interface FileVerifier {
    fun verify(
        file: File,
        spec: DownloadSpec,
    ): VerificationOutcome
}

/** Streaming SHA-256 digest helper. */
object Sha256Digest {
    private const val BUFFER_SIZE = 64 * 1024
    private const val HEX_RADIX = 16

    /** Computes the lowercase hexadecimal SHA-256 of [file]. */
    @Throws(IOException::class)
    fun of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(BUFFER_SIZE).use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return toHex(digest.digest())
    }

    /** Formats raw digest bytes as lowercase hex. */
    fun toHex(bytes: ByteArray): String =
        bytes.joinToString(separator = "") { byte ->
            val value = byte.toInt() and BYTE_MASK
            value.toString(HEX_RADIX).padStart(length = HEX_DIGITS, padChar = '0')
        }

    private const val BYTE_MASK = 0xFF
    private const val HEX_DIGITS = 2
}

/**
 * "Test opening" of a downloaded file: the file must be readable at its head
 * and tail, and ZIP-based payloads (Mapsforge archives, zipped GeoNames and
 * BRouter tiles) must have a valid central directory.
 */
class FileOpenCheck {
    /** Returns `true` when [file] opens cleanly as a plain file or a ZIP archive. */
    fun canOpen(file: File): Boolean =
        try {
            openAndProbe(file)
        } catch (ignored: IOException) {
            false
        }

    private fun openAndProbe(file: File): Boolean {
        val length = file.length()
        if (!file.isFile || length <= 0L) return false
        val probeLength = minOf(HEAD_TAIL_BYTES.toLong(), length).toInt()
        val header = ByteArray(probeLength)
        FileInputStream(file).use { input -> readFully(input, header) }
        RandomAccessFile(file, "r").use { random ->
            random.seek(length - probeLength.toLong())
            random.readFully(ByteArray(probeLength))
        }
        if (hasZipHeader(header)) {
            ZipFile(file).use { zip -> zip.size() }
        }
        return true
    }

    private fun readFully(
        input: FileInputStream,
        buffer: ByteArray,
    ) {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read < 0) throw IOException("Unexpected end of file while probing")
            offset += read
        }
    }

    private fun hasZipHeader(header: ByteArray): Boolean =
        header.size >= ZIP_MAGIC.size &&
            ZIP_MAGIC.indices.all { index -> header[index] == ZIP_MAGIC[index] }

    private companion object {
        const val HEAD_TAIL_BYTES = 4
        val ZIP_MAGIC = byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 0x03, 0x04)
    }
}

/**
 * Default verification strategy:
 *
 * 1. When [DownloadSpec.expectedSha256] is set, the size (if known) is checked
 *    first and then the streaming SHA-256 must match it case-insensitively.
 * 2. Otherwise the file must match [DownloadSpec.expectedSizeBytes] when that
 *    value is known and pass [FileOpenCheck].
 */
class DefaultFileVerifier(
    private val openCheck: FileOpenCheck = FileOpenCheck(),
) : FileVerifier {
    override fun verify(
        file: File,
        spec: DownloadSpec,
    ): VerificationOutcome {
        val actualSize = if (file.isFile) file.length() else MISSING_SIZE
        val expectedSize = spec.expectedSizeBytes
        val expectedSha = spec.expectedSha256
        return when {
            actualSize == MISSING_SIZE -> {
                VerificationOutcome.Invalid(IntegrityFailure.Unreadable("missing"))
            }

            expectedSize != null && actualSize != expectedSize -> {
                VerificationOutcome.Invalid(IntegrityFailure.SizeMismatch(expectedSize, actualSize))
            }

            expectedSha != null -> {
                verifyChecksum(file, expectedSha)
            }

            openCheck.canOpen(file) -> {
                VerificationOutcome.Valid(sha256 = null)
            }

            else -> {
                VerificationOutcome.Invalid(IntegrityFailure.Unreadable("open_failed"))
            }
        }
    }

    private fun verifyChecksum(
        file: File,
        expectedSha: String,
    ): VerificationOutcome =
        try {
            val actual = Sha256Digest.of(file)
            if (actual.equals(expectedSha, ignoreCase = true)) {
                VerificationOutcome.Valid(sha256 = actual)
            } else {
                VerificationOutcome.Invalid(
                    IntegrityFailure.ChecksumMismatch(expected = expectedSha.lowercase(), actual = actual),
                )
            }
        } catch (e: IOException) {
            VerificationOutcome.Invalid(IntegrityFailure.Unreadable(e.message))
        }

    private companion object {
        const val MISSING_SIZE = -1L
    }
}
