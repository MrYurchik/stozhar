package ua.stozhar.core.zim

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Instrumented tests that exercise the real `org.kiwix:libkiwix` native
 * library on an Android device or emulator.
 *
 * To run the full ZIM read/search test without committing a binary ZIM to git,
 * pass a device-local ZIM file path and optional search term via instrumentation
 * arguments:
 *
 * ```
 * am instrument -w \
 *   -e zimPath /data/local/tmp/wikibooks_be_all_nopic_2017-02.zim
 *   -e searchQuery Wiki
 *   ua.stozhar.core.zim.test/androidx.test.runner.AndroidJUnitRunner
 * ```
 */
@RunWith(AndroidJUnit4::class)
class ZimEngineInstrumentedTest {
    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun openMissingAndCorruptFilesFailCleanly() =
        runBlocking {
            val engine = ZimEngine(context)
            val missing = File(context.cacheDir, "missing.zim")
            assertFalse(engine.isValidZim(missing))

            val corrupt = File(context.cacheDir, "corrupt.zim").apply { writeText("not a zim file") }
            try {
                assertFalse(engine.isValidZim(corrupt))
            } finally {
                corrupt.delete()
            }
        }

    @Test
    fun openReadAndSearchRealZimOffline() =
        runBlocking {
            val args = InstrumentationRegistry.getArguments()
            val zimPath = args.getString("zimPath")
            assumeTrue("Pass -e zimPath <device-path> to run against a real ZIM file", !zimPath.isNullOrBlank())

            val file = File(zimPath!!)
            assertTrue("ZIM file does not exist: $zimPath", file.isFile)

            val engine = ZimEngine(context)
            assertTrue(engine.isValidZim(file))

            engine.open(file).use { archive ->
                assertTrue(archive.info.entryCount > 0)
                assertTrue(archive.info.hasChecksum)
                assertTrue(archive.verifyIntegrity())

                val main = archive.readMainEntry()
                assertTrue(main.content.isNotEmpty())

                val byPath = archive.readByPath(main.path)
                assertTrue(byPath.content.isNotEmpty())

                val query = args.getString("searchQuery")?.takeIf { it.isNotBlank() } ?: main.title.ifBlank { "a" }
                if (archive.info.hasFulltextIndex) {
                    val result = archive.search(query, offset = 0, limit = 10)
                    assertTrue(
                        "Expected at least one full-text hit for '$query'",
                        result.hits.isNotEmpty(),
                    )
                    assertTrue(result.estimatedMatches >= result.hits.size.toLong())
                    val firstHit = result.hits.first()
                    assertNotNull(archive.readByPath(firstHit.path))
                }

                val suggestions = archive.suggest(query, offset = 0, limit = 5)
                assertTrue(suggestions.isNotEmpty())
            }
        }
}
