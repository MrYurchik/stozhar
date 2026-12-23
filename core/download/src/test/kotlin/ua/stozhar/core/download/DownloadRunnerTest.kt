package ua.stozhar.core.download

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.stozhar.core.model.PackState
import java.io.File
import java.nio.file.Files

class DownloadRunnerTest {
    private lateinit var server: MockWebServer
    private lateinit var root: File
    private lateinit var storage: DownloadStorage
    private lateinit var store: InMemoryDownloadStore
    private val client = OkHttpClient()

    private val payload = "stozhar-runner-payload-".repeat(8_000)
    private val payloadBytes = payload.toByteArray()
    private val payloadSize = payloadBytes.size.toLong()
    private val payloadSha = sha256Hex(payloadBytes)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        root = Files.createTempDirectory("stozhar-download-runner").toFile()
        storage = DownloadStorage(File(root, "packs"))
        store = InMemoryDownloadStore()
    }

    @After
    fun tearDown() {
        server.close()
        root.deleteRecursively()
    }

    private fun spec(expectedSizeBytes: Long? = payloadSize): DownloadSpec =
        DownloadSpec(
            packId = "map-ukraine",
            sourceId = "mapsforge-map-ukraine",
            url = server.url("/ukraine.map").toString(),
            fileName = "ukraine.map",
            versionValue = "etag-1",
            validator = "\"etag-1\"",
            expectedSha256 = payloadSha,
            expectedSizeBytes = expectedSizeBytes,
        )

    private fun engine(
        network: NetworkStatus = NetworkStatus.WIFI,
        freeSpace: Long = 64L * 1024 * 1024,
        clock: () -> Long = { 1_798_060_391_000L },
    ): DownloadEngine =
        DownloadEngine(
            client = client,
            storage = storage,
            networkMonitor = { network },
            userAgent = "Stozhar/0.1.0 (Android)",
            freeSpaceChecker = { freeSpace },
            verifier = DefaultFileVerifier(),
            retryPolicy = RetryPolicy(maxAttempts = 1, initialDelayMs = 0L, backoffFactor = 1.0, maxDelayMs = 0L),
            clock = clock,
            sleeper = {},
        )

    private fun targetFile(): File = File(storage.packDir("map-ukraine"), "ukraine.map")

    @Test
    fun `run persists downloading verifying and installed states`() =
        runBlocking {
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(200)
                    .body(payload)
                    .build(),
            )
            val record = DownloadRecord.fromSpec(spec(), state = PackState.QUEUED, updatedAt = 1L)
            store.upsert(record)

            val outcome = DownloadRunner(engine(), store).run(record, wifiOnly = true)

            assertTrue(outcome is DownloadRunOutcome.Installed)
            assertEquals(listOf(PackState.DOWNLOADING, PackState.VERIFYING, PackState.INSTALLED), store.stateHistory)
            val stored = store.find("map-ukraine")!!
            assertEquals(PackState.INSTALLED, stored.state)
            assertEquals(payloadSize, stored.downloadedBytes)
            assertEquals(payloadSize, stored.totalBytes)
            assertEquals(null, stored.errorCode)
            assertArrayEquals(payloadBytes, targetFile().readBytes())
        }

    @Test
    fun `pause keeps a paused record and a fresh runner resumes after process death`() =
        runBlocking {
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(200)
                    .body(payload)
                    .build(),
            )
            val record = DownloadRecord.fromSpec(spec(), state = PackState.QUEUED, updatedAt = 1L)
            store.upsert(record)
            val control = PauseControl()
            var now = 0L
            val listener =
                object : DownloadRunListener {
                    override suspend fun onProgress(
                        record: DownloadRecord,
                        downloadedBytes: Long,
                        totalBytes: Long?,
                    ) {
                        control.requestPause()
                    }
                }

            val first =
                DownloadRunner(
                    engine(clock = {
                        now += 300L
                        now
                    }),
                    store,
                ).run(record, wifiOnly = true, control, listener)

            val paused = first as DownloadRunOutcome.Paused
            assertTrue(paused.downloadedBytes in 1 until payloadSize)
            val storedPaused = store.find("map-ukraine")!!
            assertEquals(PackState.PAUSED, storedPaused.state)
            assertEquals(paused.downloadedBytes, storedPaused.downloadedBytes)
            assertFalse(targetFile().exists())

            // A new process would build new engine/runner objects and read the
            // persisted record and .part file; the store stands in for the DB.
            val remainingStart = paused.downloadedBytes
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(206)
                    .setHeader("Content-Range", "bytes $remainingStart-${payloadSize - 1}/$payloadSize")
                    .body(Buffer().write(payload.substring(remainingStart.toInt()).toByteArray()))
                    .build(),
            )
            val resumedRecord = store.find("map-ukraine")!!
            val second = DownloadRunner(engine(), store).run(resumedRecord, wifiOnly = true)

            assertTrue(second is DownloadRunOutcome.Installed)
            assertEquals(PackState.INSTALLED, store.find("map-ukraine")!!.state)
            assertArrayEquals(payloadBytes, targetFile().readBytes())
            assertEquals(2, server.requestCount)
            assertNull(server.takeRequest().headers["Range"])
            assertEquals("bytes=$remainingStart-", server.takeRequest().headers["Range"])
        }

    @Test
    fun `run resumes a part file left by a killed worker`() =
        runBlocking {
            val split = 65_536
            val target =
                targetFile().apply {
                    parentFile?.mkdirs()
                    writeBytes("installed-old-version".toByteArray())
                }
            val part = storage.partFile(spec())
            part.writeBytes(payloadBytes.copyOfRange(0, split))
            val record =
                DownloadRecord
                    .fromSpec(spec(), state = PackState.DOWNLOADING, updatedAt = 1L)
                    .copy(downloadedBytes = split.toLong(), totalBytes = payloadSize, attempts = 1)
            store.upsert(record)
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(206)
                    .setHeader("Content-Range", "bytes $split-${payloadSize - 1}/$payloadSize")
                    .body(Buffer().write(payload.substring(split).toByteArray()))
                    .build(),
            )

            val outcome = DownloadRunner(engine(), store).run(store.find("map-ukraine")!!, wifiOnly = true)

            assertTrue(outcome is DownloadRunOutcome.Installed)
            assertArrayEquals(payloadBytes, target.readBytes())
            assertEquals("bytes=$split-", server.takeRequest().headers["Range"])
        }

    @Test
    fun `failure persists the error code and keeps the installed version intact`() =
        runBlocking {
            val target =
                targetFile().apply {
                    parentFile?.mkdirs()
                    writeBytes("installed-old-version".toByteArray())
                }
            server.enqueue(MockResponse.Builder().code(500).build())
            val record = DownloadRecord.fromSpec(spec(), state = PackState.QUEUED, updatedAt = 1L)
            store.upsert(record)

            val outcome = DownloadRunner(engine(), store).run(record, wifiOnly = true)

            val failed = outcome as DownloadRunOutcome.Failed
            assertEquals("http_500", failed.failure.code)
            assertTrue(failed.failure.retryable)
            val stored = store.find("map-ukraine")!!
            assertEquals(PackState.FAILED, stored.state)
            assertEquals("http_500", stored.errorCode)
            assertArrayEquals("installed-old-version".toByteArray(), target.readBytes())
            assertFalse(storage.partFile(spec()).exists())
        }

    @Test
    fun `failure persists insufficient space without touching the network`() =
        runBlocking {
            val record = DownloadRecord.fromSpec(spec(), state = PackState.QUEUED, updatedAt = 1L)
            store.upsert(record)

            val outcome = DownloadRunner(engine(freeSpace = 10L), store).run(record, wifiOnly = true)

            val failed = outcome as DownloadRunOutcome.Failed
            assertEquals("insufficient_space", failed.failure.code)
            val stored = store.find("map-ukraine")!!
            assertEquals(PackState.FAILED, stored.state)
            assertEquals("insufficient_space", stored.errorCode)
            assertEquals(0, server.requestCount)
        }

    @Test
    fun `failure persists wifi required when wifi-only blocks cellular`() =
        runBlocking {
            val record = DownloadRecord.fromSpec(spec(), state = PackState.QUEUED, updatedAt = 1L)
            store.upsert(record)

            val outcome = DownloadRunner(engine(network = NetworkStatus.CELLULAR), store).run(record, wifiOnly = true)

            val failed = outcome as DownloadRunOutcome.Failed
            assertEquals("wifi_required", failed.failure.code)
            assertEquals("wifi_required", store.find("map-ukraine")!!.errorCode)
            assertEquals(PackState.FAILED, store.find("map-ukraine")!!.state)
            assertEquals(0, server.requestCount)
        }

    @Test
    fun `superseded paused run does not overwrite a newer queued resume`() =
        runBlocking {
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(200)
                    .body(payload)
                    .build(),
            )
            val record = DownloadRecord.fromSpec(spec(), state = PackState.QUEUED, updatedAt = 1L)
            store.upsert(record)
            val generation =
                java.util.concurrent.atomic
                    .AtomicLong(1L)
            val gen1 = generation.get()
            val control = PauseControl()
            var now = 0L
            val listener =
                object : DownloadRunListener {
                    override suspend fun onProgress(
                        record: DownloadRecord,
                        downloadedBytes: Long,
                        totalBytes: Long?,
                    ) {
                        // Pause and immediately resume before the unwinding run persists Paused.
                        control.requestPause()
                        generation.incrementAndGet()
                        store.updateState(record.packId, PackState.QUEUED, null, 999L)
                    }
                }

            val outcome =
                DownloadRunner(
                    engine(clock = {
                        now += 300L
                        now
                    }),
                    store,
                ).run(
                    record = record,
                    wifiOnly = true,
                    control = control,
                    listener = listener,
                    isCurrentRun = { generation.get() == gen1 },
                )

            assertTrue(outcome is DownloadRunOutcome.Paused)
            val stored = store.find(record.packId)!!
            assertEquals(PackState.QUEUED, stored.state)
            assertEquals(999L, stored.updatedAt)
            assertFalse(store.stateHistory.contains(PackState.PAUSED))
        }
}

/** In-memory [DownloadStore] used to test state persistence without Room. */
internal class InMemoryDownloadStore : DownloadStore {
    private val records = MutableStateFlow<Map<String, DownloadRecord>>(emptyMap())
    val stateHistory = mutableListOf<PackState>()

    override suspend fun find(packId: String): DownloadRecord? = records.value[packId]

    override suspend fun upsert(record: DownloadRecord) {
        records.value = records.value + (record.packId to record)
    }

    override suspend fun updateState(
        packId: String,
        state: PackState,
        errorCode: String?,
        updatedAt: Long,
    ) {
        val current = records.value[packId] ?: return
        stateHistory += state
        records.value =
            records.value + (
                packId to
                    current.copy(
                        state = state,
                        errorCode = errorCode,
                        updatedAt = updatedAt,
                    )
            )
    }

    override suspend fun updateProgress(
        packId: String,
        downloadedBytes: Long,
        totalBytes: Long?,
        updatedAt: Long,
    ) {
        val current = records.value[packId] ?: return
        records.value =
            records.value + (
                packId to
                    current.copy(
                        downloadedBytes = downloadedBytes,
                        totalBytes = totalBytes ?: current.totalBytes,
                        updatedAt = updatedAt,
                    )
            )
    }

    override suspend fun updateAttempts(
        packId: String,
        attempts: Int,
        updatedAt: Long,
    ) {
        val current = records.value[packId] ?: return
        records.value = records.value + (packId to current.copy(attempts = attempts, updatedAt = updatedAt))
    }

    override suspend fun delete(packId: String) {
        records.value = records.value - packId
    }

    override fun observe(packId: String): Flow<DownloadRecord?> = records.map { it[packId] }

    override fun observeAll(): Flow<List<DownloadRecord>> = records.map { it.values.toList() }
}
