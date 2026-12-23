package ua.stozhar.core.download

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.stozhar.core.model.PackState
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DownloadEngineTest {
    private lateinit var server: MockWebServer
    private lateinit var root: File
    private lateinit var storage: DownloadStorage
    private val client = OkHttpClient()

    private val payload = "0123456789abcdef".repeat(16_000)
    private val payloadBytes = payload.toByteArray()
    private val payloadSize = payloadBytes.size.toLong()
    private val payloadSha = sha256Hex(payloadBytes)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        root = Files.createTempDirectory("stozhar-download-engine").toFile()
        storage = DownloadStorage(File(root, "packs"))
    }

    @After
    fun tearDown() {
        server.close()
        root.deleteRecursively()
    }

    @Suppress("LongParameterList")
    private fun spec(
        url: String = server.url("/ukraine.map").toString(),
        mirrors: List<String> = emptyList(),
        fileName: String = "ukraine.map",
        packId: String = "map-ukraine",
        validator: String? = "\"etag-1\"",
        expectedSha256: String? = payloadSha,
        expectedSizeBytes: Long? = payloadSize,
    ): DownloadSpec =
        DownloadSpec(
            packId = packId,
            sourceId = "mapsforge-map-ukraine",
            url = url,
            mirrors = mirrors,
            fileName = fileName,
            versionValue = "etag-1",
            validator = validator,
            expectedSha256 = expectedSha256,
            expectedSizeBytes = expectedSizeBytes,
        )

    @Suppress("LongParameterList")
    private fun engine(
        network: NetworkStatus = NetworkStatus.WIFI,
        freeSpace: Long = 1024 * 1024,
        verifier: FileVerifier = DefaultFileVerifier(),
        retryPolicy: RetryPolicy = singleAttempt(),
        sleeps: MutableList<Long> = mutableListOf(),
        clock: () -> Long = { 1_798_060_391_000L },
    ): DownloadEngine =
        DownloadEngine(
            client = client,
            storage = storage,
            networkMonitor = { network },
            userAgent = USER_AGENT,
            freeSpaceChecker = { freeSpace },
            verifier = verifier,
            retryPolicy = retryPolicy,
            clock = clock,
            sleeper = { sleeps += it },
        )

    private fun singleAttempt(): RetryPolicy =
        RetryPolicy(maxAttempts = 1, initialDelayMs = 0L, backoffFactor = 1.0, maxDelayMs = 0L)

    private fun policy(
        wifiOnly: Boolean = true,
        headroomBytes: Long = 0L,
    ): DownloadPolicy = DownloadPolicy(wifiOnly = wifiOnly, requiredHeadroomBytes = headroomBytes)

    private fun targetFile(fileName: String = "ukraine.map"): File = File(storage.packDir("map-ukraine"), fileName)

    private fun partFile(fileName: String = "ukraine.map"): File =
        File(storage.packDir("map-ukraine"), "$fileName.part")

    private fun retryPolicy(
        maxAttempts: Int,
        initialDelayMs: Long = 100L,
    ): RetryPolicy =
        RetryPolicy(
            maxAttempts = maxAttempts,
            initialDelayMs = initialDelayMs,
            backoffFactor = 2.0,
            maxDelayMs = 1_000L,
        )

    private fun ok(body: String): MockResponse =
        MockResponse
            .Builder()
            .code(200)
            .body(body)
            .build()

    private fun okBytes(bytes: ByteArray): MockResponse =
        MockResponse
            .Builder()
            .code(200)
            .body(Buffer().write(bytes))
            .build()

    private fun partial(
        rangeStart: Long,
        total: Long,
        body: ByteArray,
    ): MockResponse =
        MockResponse
            .Builder()
            .code(206)
            .setHeader("Content-Range", "bytes $rangeStart-${total - 1}/$total")
            .body(Buffer().write(body))
            .build()

    @Test
    fun `downloads verifies and atomically installs a fresh file`() =
        runBlocking {
            server.enqueue(ok(payload))
            val observer = RecordingObserver()

            val result = engine().execute(spec(), policy(), observer)

            val completed = result as DownloadResult.Completed
            assertEquals(payloadSize, completed.bytes)
            assertEquals(payloadSha, completed.sha256)
            val target = targetFile()
            assertArrayEquals(payloadBytes, target.readBytes())
            assertFalse("part file must be replaced by the target", partFile().exists())
            assertEquals(listOf(PackState.DOWNLOADING, PackState.VERIFYING), observer.states)
            assertTrue(observer.progress.any { it.first == payloadSize })
            val request = server.takeRequest()
            assertEquals(USER_AGENT, request.headers["User-Agent"])
            assertNull(request.headers["Range"])
        }

    @Test
    fun `installs a zip payload with size and open check when no checksum is published`() =
        runBlocking {
            val zipBytes = zipBytes()
            server.enqueue(okBytes(zipBytes))
            val zipSpec =
                spec(
                    expectedSha256 = null,
                    expectedSizeBytes = zipBytes.size.toLong(),
                )

            val result = engine().execute(zipSpec, policy(), RecordingObserver())

            val completed = result as DownloadResult.Completed
            assertNull(completed.sha256)
            assertArrayEquals(zipBytes, targetFile().readBytes())
        }

    @Test
    fun `resumes from an existing part file after a process kill`() =
        runBlocking {
            val split = 65_536
            val target =
                targetFile().apply {
                    parentFile?.mkdirs()
                    writeBytes("old-version".toByteArray())
                }
            partFile().writeBytes(payloadBytes.copyOfRange(0, split))
            server.enqueue(partial(split.toLong(), payloadSize, payload.substring(split).toByteArray()))
            val freshEngine = engine()

            val result = freshEngine.execute(spec(), policy(), RecordingObserver())

            assertTrue(result is DownloadResult.Completed)
            assertArrayEquals(payloadBytes, target.readBytes())
            val request = server.takeRequest()
            assertEquals("bytes=$split-", request.headers["Range"])
            assertEquals("\"etag-1\"", request.headers["If-Range"])
            assertEquals(1, server.requestCount)
        }

    @Test
    fun `restarts cleanly when the server ignores the range and answers 200`() =
        runBlocking {
            partFile().apply {
                parentFile?.mkdirs()
                writeBytes("garbage-prefix".toByteArray())
            }
            server.enqueue(ok(payload))

            val result = engine().execute(spec(), policy(), RecordingObserver())

            assertTrue(result is DownloadResult.Completed)
            assertArrayEquals(payloadBytes, targetFile().readBytes())
            assertEquals("bytes=14-", server.takeRequest().headers["Range"])
        }

    @Test
    fun `restarts from zero when the server rejects the range with 416`() =
        runBlocking {
            partFile().apply {
                parentFile?.mkdirs()
                writeBytes(payloadBytes.copyOfRange(0, 50))
            }
            server.enqueue(MockResponse.Builder().code(416).build())
            server.enqueue(ok(payload))

            val result = engine().execute(spec(), policy(), RecordingObserver())

            assertTrue(result is DownloadResult.Completed)
            assertArrayEquals(payloadBytes, targetFile().readBytes())
            assertEquals("bytes=50-", server.takeRequest().headers["Range"])
            assertNull(server.takeRequest().headers["Range"])
        }

    @Test
    fun `oversized part file is discarded before downloading`() =
        runBlocking {
            partFile().apply {
                parentFile?.mkdirs()
                writeBytes(payloadBytes + "extra".toByteArray())
            }
            server.enqueue(ok(payload))

            val result = engine().execute(spec(), policy(), RecordingObserver())

            assertTrue(result is DownloadResult.Completed)
            assertArrayEquals(payloadBytes, targetFile().readBytes())
            assertNull(server.takeRequest().headers["Range"])
        }

    @Test
    fun `retries a transient server error with exponential backoff`() =
        runBlocking {
            server.enqueue(MockResponse.Builder().code(503).build())
            server.enqueue(ok(payload))
            val sleeps = mutableListOf<Long>()
            val retryPolicy = retryPolicy(maxAttempts = 3, initialDelayMs = 250L)

            val result =
                engine(retryPolicy = retryPolicy, sleeps = sleeps)
                    .execute(spec(), policy(), RecordingObserver())

            assertTrue(result is DownloadResult.Completed)
            assertEquals(listOf(250L), sleeps)
            assertEquals(2, server.requestCount)
        }

    @Test
    fun `fails with a retryable http status after exhausting attempts and keeps the old file`() =
        runBlocking {
            val target =
                targetFile().apply {
                    parentFile?.mkdirs()
                    writeBytes("old-version".toByteArray())
                }
            server.enqueue(MockResponse.Builder().code(503).build())
            server.enqueue(MockResponse.Builder().code(503).build())
            val sleeps = mutableListOf<Long>()
            val retryPolicy = retryPolicy(maxAttempts = 2)

            val result =
                engine(retryPolicy = retryPolicy, sleeps = sleeps)
                    .execute(spec(), policy(), RecordingObserver())

            val failure = (result as DownloadResult.Failed).failure
            assertTrue(failure is DownloadFailure.HttpStatus)
            assertEquals(503, (failure as DownloadFailure.HttpStatus).statusCode)
            assertEquals("http_503", failure.code)
            assertTrue(failure.retryable)
            assertEquals(listOf(100L), sleeps)
            assertArrayEquals("old-version".toByteArray(), target.readBytes())
        }

    @Test
    fun `does not retry a permanent client error`() =
        runBlocking {
            server.enqueue(MockResponse.Builder().code(404).build())
            val sleeps = mutableListOf<Long>()
            val retryPolicy = retryPolicy(maxAttempts = 3)

            val result =
                engine(retryPolicy = retryPolicy, sleeps = sleeps)
                    .execute(spec(), policy(), RecordingObserver())

            val failure = (result as DownloadResult.Failed).failure
            assertEquals("http_404", failure.code)
            assertFalse(failure.retryable)
            assertTrue(sleeps.isEmpty())
            assertEquals(1, server.requestCount)
        }

    @Test
    fun `fails over to a mirror within one attempt`() =
        runBlocking {
            server.enqueue(MockResponse.Builder().code(500).build())
            server.enqueue(ok(payload))
            val mirrorSpec =
                spec(
                    url = server.url("/primary/ukraine.map").toString(),
                    mirrors = listOf(server.url("/mirror/ukraine.map").toString()),
                )
            val sleeps = mutableListOf<Long>()

            val result = engine(sleeps = sleeps).execute(mirrorSpec, policy(), RecordingObserver())

            assertTrue(result is DownloadResult.Completed)
            assertTrue(sleeps.isEmpty())
            assertEquals("/primary/ukraine.map", server.takeRequest().url.encodedPath)
            assertEquals("/mirror/ukraine.map", server.takeRequest().url.encodedPath)
        }

    @Test
    fun `fails before any request when free space is insufficient`() =
        runBlocking {
            val available = payloadSize - 1L

            val result = engine(freeSpace = available).execute(spec(), policy(), RecordingObserver())

            val failure = (result as DownloadResult.Failed).failure
            assertTrue(failure is DownloadFailure.InsufficientSpace)
            assertEquals(payloadSize, (failure as DownloadFailure.InsufficientSpace).requiredBytes)
            assertEquals(available, failure.availableBytes)
            assertEquals("insufficient_space", failure.code)
            assertFalse(failure.retryable)
            assertEquals(0, server.requestCount)
            assertFalse(partFile().exists())
        }

    @Test
    fun `counts existing part bytes against the free space requirement`() =
        runBlocking {
            val split = 65_536
            partFile().apply {
                parentFile?.mkdirs()
                writeBytes(payloadBytes.copyOfRange(0, split))
            }
            val insufficient = engine(freeSpace = payloadSize - split - 1L)

            val failed = insufficient.execute(spec(), policy(), RecordingObserver())

            assertTrue((failed as DownloadResult.Failed).failure is DownloadFailure.InsufficientSpace)
            assertEquals(0, server.requestCount)

            server.enqueue(partial(split.toLong(), payloadSize, payload.substring(split).toByteArray()))
            val sufficient = engine(freeSpace = payloadSize - split)

            val completed = sufficient.execute(spec(), policy(), RecordingObserver())

            assertTrue(completed is DownloadResult.Completed)
            assertArrayEquals(payloadBytes, targetFile().readBytes())
        }

    @Test
    fun `respects the wifi-only toggle and the network gate`() =
        runBlocking {
            val blocked =
                engine(network = NetworkStatus.CELLULAR)
                    .execute(spec(), policy(wifiOnly = true), RecordingObserver())
            val blockedFailure = (blocked as DownloadResult.Failed).failure as DownloadFailure.NetworkUnavailable
            assertEquals(NetworkBlockReason.WIFI_REQUIRED, blockedFailure.reason)
            assertEquals("wifi_required", blockedFailure.code)
            assertEquals(0, server.requestCount)

            val noNetwork =
                engine(network = NetworkStatus.NONE)
                    .execute(spec(), policy(wifiOnly = false), RecordingObserver())
            assertEquals("no_network", (noNetwork as DownloadResult.Failed).failure.code)
            assertEquals(0, server.requestCount)

            server.enqueue(ok(payload))
            val allowed =
                engine(network = NetworkStatus.CELLULAR)
                    .execute(spec(), policy(wifiOnly = false), RecordingObserver())
            assertTrue(allowed is DownloadResult.Completed)
        }

    @Test
    fun `pauses mid-transfer keeps the part file and resumes in a new engine instance`() =
        runBlocking {
            server.enqueue(ok(payload))
            val control = PauseControl()
            var now = 0L
            val observer = RecordingObserver()
            observer.onProgressHook = { _, _ -> control.requestPause() }

            val paused =
                engine(clock = {
                    now += 300L
                    now
                }).execute(spec(), policy(), observer, control)

            val pause = paused as DownloadResult.Paused
            assertTrue("expected some bytes in part", pause.downloadedBytes in 1 until payloadSize)
            assertEquals(payloadSize, pause.totalBytes)
            assertFalse("target must not exist after pause", targetFile().exists())
            assertTrue(partFile().isFile)
            assertEquals(pause.downloadedBytes, partFile().length())
            assertArrayEquals(
                payloadBytes.copyOfRange(0, pause.downloadedBytes.toInt()),
                partFile().readBytes(),
            )

            val remainingStart = pause.downloadedBytes
            server.enqueue(
                partial(remainingStart, payloadSize, payload.substring(remainingStart.toInt()).toByteArray()),
            )
            val resumed = engine().execute(spec(), policy(), RecordingObserver())

            assertTrue(resumed is DownloadResult.Completed)
            assertArrayEquals(payloadBytes, targetFile().readBytes())
            assertNull(server.takeRequest().headers["Range"])
            assertEquals("bytes=$remainingStart-", server.takeRequest().headers["Range"])
            assertEquals(2, server.requestCount)
        }

    @Test
    fun `cancellation keeps the part file so the next run resumes`() =
        runBlocking {
            server.enqueue(ok(payload))
            var now = 0L
            val observer = RecordingObserver()
            observer.onProgressHook = { _, _ -> throw CancellationException("worker stopped") }

            val paused =
                engine(clock = {
                    now += 300L
                    now
                }).execute(spec(), policy(), observer)

            val pause = paused as DownloadResult.Paused
            assertTrue(pause.downloadedBytes > 0L)
            assertEquals(pause.downloadedBytes, partFile().length())
            assertFalse(targetFile().exists())

            val remainingStart = pause.downloadedBytes
            server.enqueue(
                partial(remainingStart, payloadSize, payload.substring(remainingStart.toInt()).toByteArray()),
            )
            val resumed = engine().execute(spec(), policy(), RecordingObserver())

            assertTrue(resumed is DownloadResult.Completed)
            assertArrayEquals(payloadBytes, targetFile().readBytes())
        }

    @Test
    fun `retries with a fresh download after a checksum mismatch`() =
        runBlocking {
            val corrupted = payload.dropLast(1) + "X"
            server.enqueue(ok(corrupted))
            server.enqueue(ok(payload))
            val retryPolicy = retryPolicy(maxAttempts = 2, initialDelayMs = 0L)

            val result =
                engine(retryPolicy = retryPolicy)
                    .execute(spec(), policy(), RecordingObserver())

            assertTrue(result is DownloadResult.Completed)
            assertArrayEquals(payloadBytes, targetFile().readBytes())
            assertNull(server.takeRequest().headers["Range"])
            assertNull("corrupt part must not be resumed", server.takeRequest().headers["Range"])
        }

    @Test
    fun `checksum mismatch keeps the old version intact when attempts are exhausted`() =
        runBlocking {
            val target =
                targetFile().apply {
                    parentFile?.mkdirs()
                    writeBytes("old-version".toByteArray())
                }
            val corrupted = payload.dropLast(1) + "X"
            server.enqueue(ok(corrupted))

            val result = engine().execute(spec(), policy(), RecordingObserver())

            val failure = (result as DownloadResult.Failed).failure
            assertTrue(failure is DownloadFailure.Integrity)
            assertTrue((failure as DownloadFailure.Integrity).failure is IntegrityFailure.ChecksumMismatch)
            assertEquals("integrity_failed", failure.code)
            assertArrayEquals("old-version".toByteArray(), target.readBytes())
            assertFalse("corrupt part must be deleted", partFile().exists())
        }

    @Test
    fun `truncated response keeps the old version intact and keeps the partial part for resume`() =
        runBlocking {
            val target =
                targetFile().apply {
                    parentFile?.mkdirs()
                    writeBytes("old-version".toByteArray())
                }
            val declaredTotal = 200L
            val truncated = payload.substring(0, 50).toByteArray()
            server.enqueue(partial(0L, declaredTotal, truncated))
            val truncatedSpec = spec(expectedSha256 = null, expectedSizeBytes = declaredTotal)

            val result = engine().execute(truncatedSpec, policy(), RecordingObserver())

            val failure = (result as DownloadResult.Failed).failure
            assertEquals("io_error", failure.code)
            assertTrue(failure.retryable)
            assertArrayEquals("old-version".toByteArray(), target.readBytes())
            assertEquals(50L, partFile().length())
        }

    @Test
    fun `rejects a response whose announced size differs from the expected version size`() =
        runBlocking {
            val target =
                targetFile().apply {
                    parentFile?.mkdirs()
                    writeBytes("old-version".toByteArray())
                }
            server.enqueue(partial(0L, 50L, payload.substring(0, 50).toByteArray()))
            val sleeps = mutableListOf<Long>()
            val retryPolicy = retryPolicy(maxAttempts = 3)

            val result =
                engine(retryPolicy = retryPolicy, sleeps = sleeps)
                    .execute(spec(expectedSha256 = null, expectedSizeBytes = 100L), policy(), RecordingObserver())

            val failure = (result as DownloadResult.Failed).failure
            assertTrue(failure is DownloadFailure.Integrity)
            assertEquals("integrity_failed", failure.code)
            assertArrayEquals("old-version".toByteArray(), target.readBytes())
            assertTrue("a version size conflict must not retry within one run", sleeps.isEmpty())
            assertEquals(1, server.requestCount)
        }

    @Test
    fun `rejects a corrupt zip when no checksum is available`() =
        runBlocking {
            val target =
                targetFile().apply {
                    parentFile?.mkdirs()
                    writeBytes("old-version".toByteArray())
                }
            val validZip = zipBytes()
            val truncatedZip = validZip.copyOf(validZip.size / 2)
            server.enqueue(okBytes(truncatedZip))
            val zipSpec = spec(expectedSha256 = null, expectedSizeBytes = truncatedZip.size.toLong())

            val result = engine().execute(zipSpec, policy(), RecordingObserver())

            val failure = (result as DownloadResult.Failed).failure
            assertTrue(failure is DownloadFailure.Integrity)
            assertTrue((failure as DownloadFailure.Integrity).failure is IntegrityFailure.Unreadable)
            assertArrayEquals("old-version".toByteArray(), target.readBytes())
            assertFalse(partFile().exists())
        }

    @Test
    fun `complete part file matching expected size is verified and installed without network`() =
        runBlocking {
            partFile().apply {
                parentFile?.mkdirs()
                writeBytes(payloadBytes)
            }

            val result = engine().execute(spec(), policy(), RecordingObserver())

            assertTrue(result is DownloadResult.Completed)
            assertEquals(0, server.requestCount)
            assertArrayEquals(payloadBytes, targetFile().readBytes())
            assertFalse(partFile().exists())
        }

    @Test
    fun `mirror failover continues when first mirror returns conflicting content length`() =
        runBlocking {
            server.enqueue(okBytes("wrong".toByteArray()))
            server.enqueue(okBytes(payloadBytes))
            val mirrorSpec =
                spec().copy(
                    url = server.url("/primary.map").toString(),
                    mirrors = listOf(server.url("/mirror.map").toString()),
                )

            val result = engine().execute(mirrorSpec, policy(), RecordingObserver())

            assertTrue(result is DownloadResult.Completed)
            assertEquals(2, server.requestCount)
            assertArrayEquals(payloadBytes, targetFile().readBytes())
        }

    private fun zipBytes(): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("ukraine.map"))
            zip.write("Stozhar archive payload".toByteArray())
            zip.closeEntry()
        }
        return output.toByteArray()
    }

    private companion object {
        const val USER_AGENT = "Stozhar/0.1.0 (Android)"
    }
}

internal class RecordingObserver : DownloadObserver {
    val states = mutableListOf<PackState>()
    val progress = mutableListOf<Pair<Long, Long?>>()
    var onProgressHook: (suspend (Long, Long?) -> Unit)? = null

    override suspend fun onState(
        state: PackState,
        failure: DownloadFailure?,
    ) {
        states += state
    }

    override suspend fun onProgress(
        downloadedBytes: Long,
        totalBytes: Long?,
    ) {
        progress += downloadedBytes to totalBytes
        onProgressHook?.invoke(downloadedBytes, totalBytes)
    }
}
