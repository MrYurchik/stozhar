package ua.stozhar.core.llm

import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * On-device verification of the native llama.cpp engine.
 *
 * Requires a GGUF model on the device. Pass its path with the instrumentation
 * argument `llmModelPath`; the default is `/data/local/tmp/stozhar-llm-test.gguf`.
 * Tests are skipped when the file is not readable so the suite stays safe to
 * run on machines without a model.
 */
@RunWith(AndroidJUnit4::class)
class LlmEngineInstrumentedTest {
    private val modelPath: String
        get() = InstrumentationRegistry.getArguments().getString(ARG_MODEL_PATH) ?: DEFAULT_MODEL_PATH

    private fun requireModel(): String {
        val requested = modelPath
        val source = File(requested)
        if (source.isFile && source.canRead()) {
            return requested
        }
        // Untrusted apps often cannot read /data/local/tmp directly because of
        // SELinux. Stream the model through the shell user into app cache once.
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val cacheDir = instrumentation.context.cacheDir
        val target = File(cacheDir, "stozhar-llm-test.gguf")
        if (!target.isFile || target.length() == 0L) {
            copyModelThroughShell(requested, target)
        }
        assumeTrue(
            "Test model not readable at $requested and shell copy failed; " +
                "push a GGUF model or pass -e $ARG_MODEL_PATH <path>",
            target.isFile && target.length() > 0L,
        )
        return target.absolutePath
    }

    private fun copyModelThroughShell(
        requested: String,
        target: File,
    ) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val partial = File(target.parentFile, "${target.name}.part")
        try {
            val descriptor =
                instrumentation.uiAutomation.executeShellCommand(
                    "cat '" + requested.replace("'", "'\\''") + "'",
                )
            ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { input ->
                partial.outputStream().use { output -> input.copyTo(output) }
            }
            if (partial.length() > 0L) {
                partial.renameTo(target)
            }
        } catch (failure: java.io.IOException) {
            Log.w(TAG, "Unable to copy test model from $requested: ${failure.message}")
        } finally {
            if (partial.exists() && partial != target) {
                partial.delete()
            }
        }
    }

    @Test
    fun generatesTextFromPrompt() =
        runBlocking {
            val path = requireModel()
            val engine = LlmEngine()
            assertTrue(engine.nativeVersion.isNotBlank())
            engine.load(path, TEST_CONFIG)
            try {
                val events =
                    engine
                        .generate(
                            prompt = "The capital of Ukraine is",
                            params = GenerationParams(maxTokens = 24, temperature = 0f, seed = 42),
                        ).toList()
                val text = events.filterIsInstance<GenerationEvent.Token>().joinToString("") { it.text }
                val completed = events.last() as GenerationEvent.Completed
                Log.i(TAG, "Generated ${completed.generatedTokens} tokens in ${completed.durationMs} ms: $text")
                assertTrue("Generation produced no tokens", completed.generatedTokens > 0)
                assertTrue("Generation produced no text", text.isNotBlank())
                assertFalse("Stream contained an invalid UTF-8 sequence", text.contains('\uFFFD'))
                assertTrue(
                    "Unexpected stop reason: ${completed.stopReason}",
                    completed.stopReason == StopReason.END_OF_GENERATION ||
                        completed.stopReason == StopReason.MAX_TOKENS,
                )
            } finally {
                engine.unload()
            }
        }

    @Test
    fun ukrainianPromptStreamsValidUtf8() =
        runBlocking {
            val path = requireModel()
            val engine = LlmEngine()
            engine.load(path, TEST_CONFIG)
            try {
                val events =
                    engine
                        .generate(
                            prompt = "Привіт! Скажи одним реченням, хто ти.",
                            params = GenerationParams(maxTokens = 32, temperature = 0f, seed = 7),
                        ).toList()
                val text = events.filterIsInstance<GenerationEvent.Token>().joinToString("") { it.text }
                val completed = events.last() as GenerationEvent.Completed
                Log.i(TAG, "Ukrainian response (${completed.generatedTokens} tokens): $text")
                assertTrue("Generation produced no tokens", completed.generatedTokens > 0)
                assertTrue("Generation produced no text", text.isNotBlank())
                assertFalse("Stream contained an invalid UTF-8 sequence", text.contains('\uFFFD'))
            } finally {
                engine.unload()
            }
        }

    @Test
    fun cancelStopsActiveGeneration() =
        runBlocking {
            val path = requireModel()
            val engine = LlmEngine()
            engine.load(path, TEST_CONFIG)
            try {
                val firstToken = CompletableDeferred<Unit>()
                val seen = mutableListOf<GenerationEvent>()
                val worker =
                    async(Dispatchers.Default) {
                        engine
                            .generate(
                                prompt = "Write a very long story about a traveler in the mountains.",
                                params = GenerationParams(maxTokens = 512, temperature = 0.8f, seed = 3),
                            ).collect { event ->
                                seen += event
                                if (event is GenerationEvent.Token && !firstToken.isCompleted) {
                                    firstToken.complete(Unit)
                                }
                            }
                    }

                withTimeout(TimeUnit.SECONDS.toMillis(60)) { firstToken.await() }
                val cancelStartedNanos = System.nanoTime()
                engine.cancel()
                withTimeout(TimeUnit.SECONDS.toMillis(15)) { worker.await() }
                val cancelLatencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - cancelStartedNanos)

                val completed = seen.last() as GenerationEvent.Completed
                Log.i(
                    TAG,
                    "Cancelled after ${completed.generatedTokens} tokens, latency $cancelLatencyMs ms",
                )
                assertEquals(StopReason.CANCELLED, completed.stopReason)
                assertTrue("Cancelled generation reached maxTokens", completed.generatedTokens < 512)
                assertTrue("Cancel took too long: $cancelLatencyMs ms", cancelLatencyMs < 5_000)
            } finally {
                engine.unload()
            }
        }

    @Test
    fun twentyLoadUnloadCyclesDoNotLeak() =
        runBlocking {
            val path = requireModel()
            val engine = LlmEngine()
            val pssKb = LongArray(CYCLES + 1)
            val rssKb = LongArray(CYCLES + 1)
            pssKb[0] = readPssKb()
            rssKb[0] = readRssKb()
            val failures = mutableListOf<String>()

            for (cycle in 1..CYCLES) {
                try {
                    engine.load(path, TEST_CONFIG)
                    val events =
                        engine
                            .generate(
                                prompt = "Hello",
                                params = GenerationParams(maxTokens = 2, temperature = 0f, seed = 1),
                            ).toList()
                    val completed = events.last() as GenerationEvent.Completed
                    val text = events.filterIsInstance<GenerationEvent.Token>().joinToString("") { it.text }
                    if (completed.generatedTokens <= 0 || text.isBlank()) {
                        failures += "cycle $cycle produced no output"
                    }
                    if (text.contains('\uFFFD')) {
                        failures += "cycle $cycle produced invalid UTF-8"
                    }
                } finally {
                    if (engine.isLoaded) {
                        engine.unload()
                    }
                }
                engine.trimHeap()
                System.gc()
                Thread.sleep(SETTLE_DELAY_MS)
                if (engine.isLoaded) {
                    failures += "cycle $cycle left the model loaded"
                }
                pssKb[cycle] = readPssKb()
                rssKb[cycle] = readRssKb()
            }

            val pssGrowthKb = pssKb[CYCLES] - pssKb[WARMUP_CYCLES]
            val rssGrowthKb = rssKb[CYCLES] - rssKb[WARMUP_CYCLES]
            Log.i(TAG, "PSS kB after each cycle: ${pssKb.joinToString(prefix = "[", postfix = "]")}")
            Log.i(TAG, "RSS kB after each cycle: ${rssKb.joinToString(prefix = "[", postfix = "]")}")
            Log.i(
                TAG,
                "Growth after warmup cycle $WARMUP_CYCLES through cycle $CYCLES: " +
                    "PSS=$pssGrowthKb kB, RSS=$rssGrowthKb kB",
            )

            assertTrue("Cycle failures: $failures", failures.isEmpty())
            if (pssKb[CYCLES] > 0 && pssKb[WARMUP_CYCLES] > 0) {
                assertTrue(
                    "PSS grew by $pssGrowthKb kB from cycle $WARMUP_CYCLES to $CYCLES " +
                        "(limit $MAX_LEAK_GROWTH_KB kB)",
                    pssGrowthKb < MAX_LEAK_GROWTH_KB,
                )
            } else {
                assertTrue(
                    "RSS grew by $rssGrowthKb kB from cycle $WARMUP_CYCLES to $CYCLES " +
                        "(limit $MAX_LEAK_GROWTH_KB kB)",
                    rssGrowthKb < MAX_LEAK_GROWTH_KB,
                )
            }
        }

    @Test
    fun chunkedPromptAndContextLimit() =
        runBlocking {
            val path = requireModel()
            val engine = LlmEngine()
            engine.load(path, LlmConfig(contextSize = 256, batchSize = 32, threadCount = 4))
            try {
                // Longer than batchSize, so the prompt is decoded in several chunks.
                val prompt = "The quick brown fox jumps over the lazy dog. ".repeat(6)
                val events =
                    engine
                        .generate(prompt, GenerationParams(maxTokens = 1, temperature = 0f, seed = 5))
                        .toList()
                val completed = events.last() as GenerationEvent.Completed
                val text = events.filterIsInstance<GenerationEvent.Token>().joinToString("") { it.text }
                Log.i(
                    TAG,
                    "Chunked prompt generated ${completed.generatedTokens} token(s) " +
                        "in ${completed.durationMs} ms: $text",
                )
                assertTrue("Chunked prompt produced no tokens", completed.generatedTokens > 0)
                assertTrue("Chunked prompt produced blank text", text.isNotBlank())
                assertFalse("Chunked prompt produced invalid UTF-8", text.contains('\uFFFD'))

                val tooLong = "one two three four five ".repeat(120)
                var failure: Throwable? = null
                try {
                    engine.generate(tooLong, GenerationParams(maxTokens = 1)).toList()
                } catch (expected: LlmException) {
                    failure = expected
                }
                assertTrue("Expected context overflow to throw LlmException", failure != null)
            } finally {
                engine.unload()
            }
        }

    private fun readProcValueKb(
        path: String,
        prefix: String,
    ): Long {
        val file = File(path)
        if (!file.canRead()) {
            return 0L
        }
        return try {
            file.useLines { lines ->
                lines
                    .firstOrNull { it.startsWith(prefix) }
                    ?.substringAfter(':')
                    ?.trim()
                    ?.substringBefore(' ')
                    ?.toLongOrNull()
                    ?: 0L
            }
        } catch (failure: java.io.IOException) {
            Log.w(TAG, "Unable to read $path: ${failure.message}")
            0L
        }
    }

    private fun readPssKb(): Long = readProcValueKb("/proc/self/smaps_rollup", "Pss:")

    private fun readRssKb(): Long =
        readProcValueKb("/proc/self/smaps_rollup", "Rss:")
            .takeIf { it > 0L }
            ?: readProcValueKb("/proc/self/status", "VmRSS:")

    private companion object {
        const val TAG = "StozharLlmTest"
        const val ARG_MODEL_PATH = "llmModelPath"
        const val DEFAULT_MODEL_PATH = "/data/local/tmp/stozhar-llm-test.gguf"
        const val CYCLES = 20
        const val WARMUP_CYCLES = 2
        const val SETTLE_DELAY_MS = 50L
        const val MAX_LEAK_GROWTH_KB = 8L * 1024L
        val TEST_CONFIG = LlmConfig(contextSize = 512, batchSize = 128, threadCount = 4)
    }
}
