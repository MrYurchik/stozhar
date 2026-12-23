package ua.stozhar.core.download

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import ua.stozhar.core.model.PackState
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Resumable, integrity-checked and atomic single-file download engine.
 *
 * The engine owns the whole lifecycle of one download:
 *
 * 1. **Policy gate** — [NetworkGate] refuses a missing network, and a metered
 *    network when [DownloadPolicy.wifiOnly] is enabled. The WorkManager layer
 *    expresses the same rule as a `NetworkType` constraint, so a queued
 *    download waits for Wi-Fi instead of failing.
 * 2. **Free-space check** — the volume must hold the remaining bytes plus
 *    [DownloadPolicy.requiredHeadroomBytes]. The check uses the expected size
 *    when known, repeats when the server announces the size in
 *    `Content-Range` and keeps guarding free space every few megabytes.
 * 3. **Resumable transfer to `.part`** — data is written to
 *    `<fileName>.part` next to the target. An existing `.part` file is resumed
 *    with `Range: bytes=<n>-` plus `If-Range: <validator>`. A server that
 *    ignores the range (HTTP 200) or answers HTTP 416 restarts cleanly from
 *    byte zero. Mirror URLs are tried in order after network errors, HTTP 5xx
 *    and HTTP 429; other client errors skip to the next mirror immediately.
 * 4. **Verification** — SHA-256 when the source published a checksum, otherwise
 *    the expected size plus a test opening (ZIP archives are opened as a
 *    container). A corrupt download is deleted and the attempt is retried.
 * 5. **Atomic replace** — [AtomicReplace] moves the verified `.part` file onto
 *    the target with a single rename. The previously installed version stays
 *    intact if any step before the rename fails.
 *
 * Pausing is cooperative: [PauseControl.requestPause] cancels the in-flight
 * call, the engine stops at the next chunk boundary, keeps the `.part` file
 * and returns [DownloadResult.Paused]. Coroutine cancellation (a stopped
 * WorkManager worker or a killed process) leaves the same `.part` file on
 * disk, so a new engine instance — even in a fresh process — picks it up with
 * a `Range` request.
 */
@Suppress("LongParameterList")
class DownloadEngine(
    private val client: OkHttpClient,
    private val storage: DownloadStorage,
    private val networkMonitor: NetworkMonitor,
    private val userAgent: String,
    private val freeSpaceChecker: FreeSpaceChecker = FileFreeSpaceChecker(),
    private val verifier: FileVerifier = DefaultFileVerifier(),
    private val retryPolicy: RetryPolicy = RetryPolicy(),
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val sleeper: suspend (Long) -> Unit = { delay(it) },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * Runs one download described by [spec] until it is installed, paused or
     * failed. Network, verification and storage errors are reported as
     * [DownloadResult.Failed] instead of being thrown.
     */
    suspend fun execute(
        spec: DownloadSpec,
        policy: DownloadPolicy = DownloadPolicy(),
        observer: DownloadObserver = DownloadObserver.NONE,
        control: PauseControl = PauseControl(),
    ): DownloadResult {
        val blocked = NetworkGate.blockReason(networkMonitor.current(), policy.wifiOnly)
        if (blocked != null) {
            return DownloadResult.Failed(
                failure = DownloadFailure.NetworkUnavailable(blocked),
                downloadedBytes = storage.partSize(spec),
                totalBytes = spec.expectedSizeBytes,
            )
        }
        val session = newSession(spec, policy, observer, control)
        return try {
            withContext(ioDispatcher) { runAttempts(session) }
        } catch (expected: CancellationException) {
            pauseResult(session, session.reportedDownloaded(), session.totalOrExpected())
        }
    }

    private fun newSession(
        spec: DownloadSpec,
        policy: DownloadPolicy,
        observer: DownloadObserver,
        control: PauseControl,
    ): TransferSession =
        TransferSession(
            client = client,
            storage = storage,
            userAgent = userAgent,
            freeSpaceChecker = freeSpaceChecker,
            clock = clock,
            spec = spec,
            policy = policy,
            observer = observer,
            control = control,
        )

    private suspend fun runAttempts(session: TransferSession): DownloadResult {
        val preparationFailure = session.prepare() ?: session.checkFreeSpace(session.spec.expectedSizeBytes)
        var result: DownloadResult? =
            if (preparationFailure != null) {
                DownloadResult.Failed(preparationFailure, session.reportedDownloaded(), session.totalOrExpected())
            } else {
                session.observer.onState(PackState.DOWNLOADING)
                null
            }
        var attempt = 1
        while (result == null) {
            result = runSingleAttempt(session, attempt) { attempt++ }
        }
        return result
    }

    private suspend fun runSingleAttempt(
        session: TransferSession,
        attempt: Int,
        nextAttempt: () -> Unit,
    ): DownloadResult? =
        when (val outcome = attemptOnce(session)) {
            is AttemptOutcome.Installed -> {
                DownloadResult.Completed(outcome.targetPath, outcome.bytes, outcome.sha256)
            }

            is AttemptOutcome.Paused -> {
                pauseResult(session, outcome.downloadedBytes, outcome.totalBytes)
            }

            is AttemptOutcome.Permanent -> {
                DownloadResult.Failed(outcome.failure, session.reportedDownloaded(), session.totalOrExpected())
            }

            is AttemptOutcome.Retry -> {
                retryOrFail(session, outcome.failure, attempt, nextAttempt)
            }
        }

    private suspend fun retryOrFail(
        session: TransferSession,
        failure: DownloadFailure,
        attempt: Int,
        nextAttempt: () -> Unit,
    ): DownloadResult? =
        if (attempt >= retryPolicy.maxAttempts) {
            DownloadResult.Failed(failure, session.reportedDownloaded(), session.totalOrExpected())
        } else {
            sleeper(retryPolicy.delayAfter(attempt))
            nextAttempt()
            null
        }

    private suspend fun attemptOnce(session: TransferSession): AttemptOutcome {
        val expected = session.spec.expectedSizeBytes
        if (expected != null && session.partSize() == expected) {
            session.observer.onState(PackState.VERIFYING)
            when (val verification = verifier.verify(session.part, session.spec)) {
                is VerificationOutcome.Valid -> {
                    return install(session, verification.sha256)
                }

                is VerificationOutcome.Invalid -> {
                    session.deletePart()
                    session.observer.onState(PackState.DOWNLOADING)
                }
            }
        }
        return when (val transfer = session.transfer()) {
            is TransferOutcome.Complete -> {
                verifyAndInstall(session)
            }

            is TransferOutcome.Paused -> {
                AttemptOutcome.Paused(transfer.downloadedBytes, transfer.totalBytes)
            }

            is TransferOutcome.Failed -> {
                if (transfer.retryable) {
                    AttemptOutcome.Retry(transfer.failure)
                } else {
                    AttemptOutcome.Permanent(transfer.failure)
                }
            }

            TransferOutcome.Restart -> {
                AttemptOutcome.Retry(DownloadFailure.Io("Unexpected range restart"))
            }
        }
    }

    private suspend fun verifyAndInstall(session: TransferSession): AttemptOutcome {
        session.observer.onState(PackState.VERIFYING)
        return when (val verification = verifier.verify(session.part, session.spec)) {
            is VerificationOutcome.Valid -> {
                install(session, verification.sha256)
            }

            is VerificationOutcome.Invalid -> {
                session.deletePart()
                AttemptOutcome.Retry(DownloadFailure.Integrity(verification.failure))
            }
        }
    }

    private suspend fun install(
        session: TransferSession,
        sha256: String?,
    ): AttemptOutcome =
        try {
            AtomicReplace.replace(session.part, session.target, session.backup)
            val size = session.target.length()
            session.observer.onProgress(size, size)
            AttemptOutcome.Installed(session.target.path, size, sha256)
        } catch (e: IOException) {
            AttemptOutcome.Permanent(DownloadFailure.Storage(e.message ?: "replace_failed"))
        }

    private suspend fun pauseResult(
        session: TransferSession,
        downloadedBytes: Long,
        totalBytes: Long?,
    ): DownloadResult =
        withContext(NonCancellable) {
            session.observer.onState(PackState.PAUSED)
            DownloadResult.Paused(downloadedBytes, totalBytes)
        }
}

/** Internal outcome of one engine attempt. */
internal sealed interface AttemptOutcome {
    data class Installed(
        val targetPath: String,
        val bytes: Long,
        val sha256: String?,
    ) : AttemptOutcome

    data class Paused(
        val downloadedBytes: Long,
        val totalBytes: Long?,
    ) : AttemptOutcome

    data class Retry(
        val failure: DownloadFailure,
    ) : AttemptOutcome

    data class Permanent(
        val failure: DownloadFailure,
    ) : AttemptOutcome
}

/** Internal outcome of the transfer stage (HTTP fetch into the `.part` file). */
internal sealed interface TransferOutcome {
    data class Complete(
        val bytes: Long,
    ) : TransferOutcome

    data class Failed(
        val failure: DownloadFailure,
        val retryable: Boolean,
    ) : TransferOutcome

    data class Paused(
        val downloadedBytes: Long,
        val totalBytes: Long?,
    ) : TransferOutcome

    /** The server rejected the range request; the caller restarts from zero. */
    data object Restart : TransferOutcome
}

/**
 * One run's state over the HTTP transport: builds requests, streams bytes into
 * `<fileName>.part`, resumes an existing `.part` file and cleanly stops on a
 * pause request or coroutine cancellation.
 */
@Suppress("LongParameterList", "TooManyFunctions")
internal class TransferSession(
    private val client: OkHttpClient,
    private val storage: DownloadStorage,
    private val userAgent: String,
    private val freeSpaceChecker: FreeSpaceChecker,
    private val clock: () -> Long,
    val spec: DownloadSpec,
    val policy: DownloadPolicy,
    val observer: DownloadObserver,
    val control: PauseControl,
) {
    val directory: File = storage.packDir(spec.packId)
    val target: File = storage.targetFile(spec)
    val part: File = storage.partFile(spec)
    val backup: File = storage.backupFile(spec)
    private var learnedTotal: Long? = spec.expectedSizeBytes

    /** Creates the pack directory and drops a `.part` file larger than the expected size. */
    fun prepare(): DownloadFailure? {
        if (!directory.isDirectory && !directory.mkdirs()) {
            return DownloadFailure.Storage("Cannot create pack directory: ${directory.path}")
        }
        trimOversizedPart()
        return null
    }

    fun trimOversizedPart() {
        val expected = spec.expectedSizeBytes ?: return
        if (part.exists() && part.length() > expected) {
            part.delete()
        }
    }

    /** Returns a failure when the volume cannot hold the remaining bytes plus headroom. */
    fun checkFreeSpace(total: Long?): DownloadFailure.InsufficientSpace? {
        val known = total ?: return null
        val pending = (known - partSize()).coerceAtLeast(0L)
        val required = pending + policy.requiredHeadroomBytes
        val available = freeSpaceChecker.usableBytes(directory)
        return if (available < required) DownloadFailure.InsufficientSpace(required, available) else null
    }

    fun partSize(): Long = if (part.isFile) part.length() else 0L

    fun totalOrExpected(): Long? = learnedTotal ?: spec.expectedSizeBytes

    /** Bytes to report to the caller, clamped to the known total so progress stays consistent. */
    fun reportedDownloaded(): Long {
        val total = totalOrExpected() ?: return partSize()
        return minOf(partSize(), total)
    }

    fun deletePart() {
        if (part.exists()) {
            part.delete()
        }
    }

    fun pausedOutcome(
        downloaded: Long = partSize(),
        total: Long? = totalOrExpected(),
    ): TransferOutcome.Paused = TransferOutcome.Paused(downloadedBytes = downloaded, totalBytes = total)

    /** Tries every candidate URL until one completes, pauses or fails permanently. */
    suspend fun transfer(): TransferOutcome {
        var lastFailure: DownloadFailure? = null
        var lastRetryable = true
        var result: TransferOutcome? = null
        val candidates = spec.candidateUrls.iterator()
        while (result == null && candidates.hasNext()) {
            val outcome = if (control.isPauseRequested) pausedOutcome() else fetchCandidate(candidates.next())
            when (outcome) {
                is TransferOutcome.Complete, is TransferOutcome.Paused -> {
                    result = outcome
                }

                is TransferOutcome.Failed -> {
                    lastFailure = outcome.failure
                    lastRetryable = outcome.retryable
                    if (stopsMirrorFailover(outcome.failure)) result = outcome
                }

                TransferOutcome.Restart -> {
                    lastFailure = DownloadFailure.Io("Unexpected range restart")
                    lastRetryable = true
                }
            }
        }
        return result ?: TransferOutcome.Failed(
            failure = lastFailure ?: DownloadFailure.Io("No download URL could be tried"),
            retryable = lastRetryable,
        )
    }

    private fun stopsMirrorFailover(failure: DownloadFailure): Boolean =
        failure is DownloadFailure.InsufficientSpace ||
            failure is DownloadFailure.Storage

    private suspend fun fetchCandidate(url: String): TransferOutcome {
        val httpUrl = url.toHttpUrlOrNull()
        return if (httpUrl == null) {
            TransferOutcome.Failed(DownloadFailure.Io("Invalid URL '$url'"), retryable = false)
        } else {
            transferFrom(httpUrl, url)
        }
    }

    private suspend fun transferFrom(
        httpUrl: HttpUrl,
        url: String,
    ): TransferOutcome {
        val first =
            dropOversizedPart()?.let { failure ->
                TransferOutcome.Failed(failure, retryable = false)
            } ?: executeRequest(httpUrl, url, partSize())
        return if (first != TransferOutcome.Restart) first else restartTransfer(httpUrl, url)
    }

    private suspend fun restartTransfer(
        httpUrl: HttpUrl,
        url: String,
    ): TransferOutcome {
        val stale = dropStalePart()
        return if (stale != null) {
            TransferOutcome.Failed(stale, retryable = false)
        } else {
            val second = executeRequest(httpUrl, url, 0L)
            if (second == TransferOutcome.Restart) {
                TransferOutcome.Failed(
                    DownloadFailure.Io("Server rejected the range request repeatedly"),
                    retryable = true,
                )
            } else {
                second
            }
        }
    }

    private fun dropOversizedPart(): DownloadFailure? {
        val expected = spec.expectedSizeBytes ?: return null
        return if (part.isFile && part.length() > expected) dropStalePart() else null
    }

    private fun dropStalePart(): DownloadFailure? =
        if (!part.exists() || part.delete()) {
            null
        } else {
            DownloadFailure.Storage("Cannot remove stale part file")
        }

    private suspend fun executeRequest(
        httpUrl: HttpUrl,
        url: String,
        existing: Long,
    ): TransferOutcome {
        val call = client.newCall(buildRequest(httpUrl, existing))
        control.attach(call)
        val cancellationHandle =
            currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                if (cause != null) call.cancel()
            }
        return try {
            call.execute().use { response -> handleResponse(response, url, existing) }
        } catch (e: IOException) {
            if (control.isPauseRequested || !currentCoroutineContext().isActive) {
                pausedOutcome()
            } else {
                TransferOutcome.Failed(DownloadFailure.Io(e.message), retryable = true)
            }
        } finally {
            cancellationHandle?.dispose()
            control.attach(null)
        }
    }

    private fun buildRequest(
        httpUrl: HttpUrl,
        existing: Long,
    ): Request {
        val builder =
            Request
                .Builder()
                .url(httpUrl)
                .get()
                .header("User-Agent", userAgent)
        if (existing > 0L) {
            builder.header("Range", "bytes=$existing-")
            spec.validator?.let { validator -> builder.header("If-Range", validator) }
        }
        return builder.build()
    }

    private suspend fun handleResponse(
        response: Response,
        url: String,
        existing: Long,
    ): TransferOutcome =
        when (response.code) {
            HTTP_OK -> {
                val total = response.body.contentLength().takeIf { it >= 0L }
                streamBody(response, append = false, startOffset = 0L, totalFromResponse = total)
            }

            HTTP_PARTIAL_CONTENT -> {
                handlePartial(response, existing)
            }

            HTTP_RANGE_NOT_SATISFIABLE -> {
                TransferOutcome.Restart
            }

            else -> {
                val status = response.code
                TransferOutcome.Failed(
                    DownloadFailure.HttpStatus(status, url),
                    retryable = DownloadFailure.isRetryableHttpStatus(status),
                )
            }
        }

    private suspend fun handlePartial(
        response: Response,
        existing: Long,
    ): TransferOutcome {
        val range = parseContentRange(response.header("Content-Range"))
        return when {
            range == null || range.start != existing -> TransferOutcome.Restart
            else -> streamBody(response, append = true, startOffset = existing, totalFromResponse = range.total)
        }
    }

    private suspend fun streamBody(
        response: Response,
        append: Boolean,
        startOffset: Long,
        totalFromResponse: Long?,
    ): TransferOutcome {
        val expectedSize = spec.expectedSizeBytes
        val sizeConflict = totalFromResponse != null && expectedSize != null && totalFromResponse != expectedSize
        val announcedTotal = totalFromResponse ?: expectedSize
        if (!sizeConflict && totalFromResponse != null) {
            learnedTotal = totalFromResponse
        }
        val spaceFailure = if (sizeConflict) null else checkFreeSpace(announcedTotal)
        val storageFailure = if (sizeConflict || spaceFailure != null) null else prepare()
        return when {
            sizeConflict -> {
                TransferOutcome.Failed(
                    DownloadFailure.Integrity(
                        IntegrityFailure.SizeMismatch(expected = expectedSize, actual = totalFromResponse),
                    ),
                    retryable = false,
                )
            }

            spaceFailure != null -> {
                TransferOutcome.Failed(spaceFailure, retryable = false)
            }

            storageFailure != null -> {
                TransferOutcome.Failed(storageFailure, retryable = false)
            }

            else -> {
                copyBody(response, append, startOffset, announcedTotal, expectedSize)
            }
        }
    }

    private suspend fun copyBody(
        response: Response,
        append: Boolean,
        startOffset: Long,
        total: Long?,
        expectedSize: Long?,
    ): TransferOutcome {
        var stopped: TransferOutcome? = null
        var downloaded = startOffset
        try {
            FileOutputStream(part, append).use { output ->
                val pumped = pumpBody(response, output, startOffset, total)
                downloaded = pumped.downloaded
                stopped = pumped.stopped
                output.flush()
                output.fd.sync()
            }
        } catch (e: IOException) {
            downloaded = partSize()
            stopped =
                if (control.isPauseRequested || !currentCoroutineContext().isActive) {
                    pausedOutcome(downloaded, total)
                } else {
                    TransferOutcome.Failed(DownloadFailure.Io(e.message), retryable = true)
                }
        }
        return finishTransfer(stopped, downloaded, total, expectedSize)
    }

    private suspend fun pumpBody(
        response: Response,
        output: FileOutputStream,
        startOffset: Long,
        total: Long?,
    ): PumpResult {
        var downloaded = startOffset
        var lastProgressAt = 0L
        var sinceSpaceCheck = 0L
        var stopped: TransferOutcome? = null
        response.body.byteStream().use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (stopped == null) {
                val read = input.read(buffer)
                if (read < 0) break
                output.write(buffer, 0, read)
                downloaded += read
                sinceSpaceCheck += read
                lastProgressAt = maybeReportProgress(downloaded, total, lastProgressAt)
                stopped = streamStop(downloaded, total)
                if (stopped == null && sinceSpaceCheck >= SPACE_CHECK_INTERVAL_BYTES) {
                    sinceSpaceCheck = 0L
                    stopped = freeSpaceStop(downloaded)
                }
            }
        }
        return PumpResult(downloaded = downloaded, stopped = stopped)
    }

    private data class PumpResult(
        val downloaded: Long,
        val stopped: TransferOutcome?,
    )

    private suspend fun streamStop(
        downloaded: Long,
        total: Long?,
    ): TransferOutcome? =
        if (control.isPauseRequested || !currentCoroutineContext().isActive) {
            pausedOutcome(downloaded, total)
        } else {
            null
        }

    private fun freeSpaceStop(downloaded: Long): TransferOutcome? =
        if (freeSpaceChecker.usableBytes(directory) <= 0L) {
            TransferOutcome.Failed(
                DownloadFailure.InsufficientSpace(requiredBytes = downloaded, availableBytes = 0L),
                retryable = false,
            )
        } else {
            null
        }

    private suspend fun finishTransfer(
        stopped: TransferOutcome?,
        downloaded: Long,
        total: Long?,
        expectedSize: Long?,
    ): TransferOutcome =
        when {
            stopped != null -> {
                stopped
            }

            total != null && downloaded < total -> {
                TransferOutcome.Failed(DownloadFailure.Io("Truncated transfer"), retryable = true)
            }

            total != null && downloaded > total -> {
                sizeMismatch(total, downloaded)
            }

            expectedSize != null && downloaded != expectedSize -> {
                sizeMismatch(expectedSize, downloaded)
            }

            else -> {
                observer.onProgress(downloaded, total)
                TransferOutcome.Complete(downloaded)
            }
        }

    private fun sizeMismatch(
        expected: Long,
        actual: Long,
    ): TransferOutcome {
        deletePart()
        return TransferOutcome.Failed(
            DownloadFailure.Integrity(IntegrityFailure.SizeMismatch(expected, actual)),
            retryable = true,
        )
    }

    private suspend fun maybeReportProgress(
        downloaded: Long,
        total: Long?,
        lastProgressAt: Long,
    ): Long {
        val now = clock()
        return if (now - lastProgressAt >= PROGRESS_INTERVAL_MS) {
            observer.onProgress(downloaded, total)
            now
        } else {
            lastProgressAt
        }
    }

    private data class ByteRange(
        val start: Long,
        val total: Long?,
    )

    private companion object {
        const val HTTP_OK = 200
        const val HTTP_PARTIAL_CONTENT = 206
        const val HTTP_RANGE_NOT_SATISFIABLE = 416
        const val BUFFER_SIZE = 64 * 1024
        const val PROGRESS_INTERVAL_MS = 250L
        const val SPACE_CHECK_INTERVAL_BYTES = 4L * 1024 * 1024
        val CONTENT_RANGE_PATTERN = Regex("^bytes (?<start>\\d+)-(?<end>\\d+)/(?<total>\\d+|\\*)$")

        fun parseContentRange(header: String?): ByteRange? {
            val match = header?.trim()?.let(CONTENT_RANGE_PATTERN::matchEntire)
            val start =
                match
                    ?.groups
                    ?.get("start")
                    ?.value
                    ?.toLongOrNull()
            val total =
                match?.groups?.get("total")?.value?.let { raw ->
                    if (raw == "*") null else raw.toLongOrNull()
                }
            return if (start == null) null else ByteRange(start = start, total = total)
        }
    }
}
