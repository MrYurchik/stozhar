package ua.stozhar.core.download

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import ua.stozhar.core.database.StozharDatabase
import ua.stozhar.core.model.PackState
import java.io.File

/**
 * End-to-end check of the production Room store, the engine and the runner on
 * a device: a download interrupted mid-way (simulated by writing a partial
 * `.part` file plus a persisted `downloads` row, then reopening the database
 * as a new process would) resumes with an HTTP `Range` request, verifies the
 * SHA-256 and installs the file.
 */
@RunWith(AndroidJUnit4::class)
class DownloadResumeInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private lateinit var database: StozharDatabase
    private lateinit var store: RoomDownloadStore

    private val payload = "stozhar-device-payload-".repeat(2_000)
    private val payloadBytes = payload.toByteArray()
    private val payloadSize = payloadBytes.size.toLong()
    private val payloadSha =
        Sha256Digest.toHex(
            java.security.MessageDigest
                .getInstance("SHA-256")
                .digest(payloadBytes),
        )

    @Before
    fun setUp() {
        deleteDatabaseFiles()
        database = StozharDatabase.create(context, DATABASE_NAME)
        store = RoomDownloadStore(database.downloadDao())
    }

    @After
    fun tearDown() {
        database.close()
        deleteDatabaseFiles()
    }

    @Test
    fun resumesAfterProcessDeathWithRealRoomStoreAndInstallsVerifiedFile() =
        runBlocking {
            val split = 16_384
            val server = MockWebServer()
            server.start()
            val root = File(context.cacheDir, "download-instrumented-${System.nanoTime()}")
            try {
                val storage = DownloadStorage(root)
                val spec =
                    DownloadSpec(
                        packId = "map-ukraine",
                        sourceId = "mapsforge-map-ukraine",
                        url = server.url("/ukraine.map").toString(),
                        fileName = "ukraine.map",
                        versionValue = "etag-1",
                        validator = "\"etag-1\"",
                        expectedSha256 = payloadSha,
                        expectedSizeBytes = payloadSize,
                    )
                // Simulate a process kill in the middle of the update: the .part
                // file holds the received prefix and the downloads row says so.
                val part = storage.partFile(spec)
                part.parentFile?.mkdirs()
                part.writeBytes(payloadBytes.copyOfRange(0, split))
                store.upsert(
                    DownloadRecord
                        .fromSpec(spec, state = PackState.DOWNLOADING, updatedAt = 1L)
                        .copy(downloadedBytes = split.toLong(), totalBytes = payloadSize, attempts = 1),
                )
                assertFalse("target must not exist before the resume", storage.targetFile(spec).exists())

                // A fresh process would reopen the database file from disk.
                database.close()
                database = StozharDatabase.create(context, DATABASE_NAME)
                store = RoomDownloadStore(database.downloadDao())
                val record = requireNotNull(store.find("map-ukraine"))
                assertEquals(PackState.DOWNLOADING, record.state)
                assertEquals(split.toLong(), record.downloadedBytes)

                server.enqueue(
                    MockResponse
                        .Builder()
                        .code(206)
                        .setHeader("Content-Range", "bytes $split-${payloadSize - 1}/$payloadSize")
                        .body(Buffer().write(payload.substring(split).toByteArray()))
                        .build(),
                )
                val engine =
                    DownloadEngine(
                        client = OkHttpClient(),
                        storage = storage,
                        networkMonitor = { NetworkStatus.WIFI },
                        userAgent = "Stozhar/test (Android)",
                        freeSpaceChecker = { 64L * 1024 * 1024 },
                        retryPolicy = RetryPolicy(1, 0L, 1.0, 0L),
                    )

                val outcome = DownloadRunner(engine, store).run(record, wifiOnly = true)

                assertTrue("expected Installed, was $outcome", outcome is DownloadRunOutcome.Installed)
                assertArrayEquals(payloadBytes, storage.targetFile(spec).readBytes())
                assertFalse("verified .part file must be moved into place", part.exists())
                assertEquals("bytes=$split-", server.takeRequest().headers["Range"])
                val stored = requireNotNull(store.find("map-ukraine"))
                assertEquals(PackState.INSTALLED, stored.state)
                assertEquals(payloadSize, stored.downloadedBytes)
                assertEquals(null, stored.errorCode)
            } finally {
                server.close()
                root.deleteRecursively()
            }
        }

    private fun deleteDatabaseFiles() {
        listOf(
            context.getDatabasePath(DATABASE_NAME),
            File(context.getDatabasePath(DATABASE_NAME).path + "-wal"),
            File(context.getDatabasePath(DATABASE_NAME).path + "-shm"),
        ).forEach { file ->
            if (file.exists()) {
                file.delete()
            }
        }
    }

    private companion object {
        const val DATABASE_NAME = "download-instrumented.db"
    }
}
