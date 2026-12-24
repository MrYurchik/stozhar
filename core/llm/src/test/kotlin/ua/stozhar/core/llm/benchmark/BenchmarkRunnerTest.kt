package ua.stozhar.core.llm.benchmark

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.stozhar.core.llm.GenerationParams
import ua.stozhar.core.llm.LlmConfig
import ua.stozhar.core.llm.LlmEngine
import ua.stozhar.core.llm.LlmNativeBridge
import ua.stozhar.core.llm.LlmNativeException
import ua.stozhar.core.llm.LlmTokenSink
import ua.stozhar.core.llm.NativeGenerationResult
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

class BenchmarkRunnerTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun runsPromptsRecordsMetricsAndUnloadsModel() =
        runBlocking {
            val modelFile = createFakeModel("Qwen3-1.7B-Q8_0.gguf")
            val bridge = FakeBenchmarkBridge()
            val engine = LlmEngine(bridge, Dispatchers.Unconfined)
            val nowNanos = AtomicInteger(0)
            val runner =
                BenchmarkRunner(
                    engine = engine,
                    sampler = FakeMetricsSampler(),
                    clockNanos = { nowNanos.addAndGet(50_000_000).toLong() },
                )
            val progressSteps = mutableListOf<BenchmarkProgress>()
            val summary =
                runner.runModel(
                    modelFile = modelFile,
                    options =
                        BenchmarkRunOptions(
                            prompts = BenchmarkPrompts.all.take(2),
                            config = LlmConfig(contextSize = 512, batchSize = 128, threadCount = 4),
                            params = GenerationParams(maxTokens = 64),
                        ),
                    onProgress = progressSteps::add,
                )

            assertEquals("qwen3-1.7b-q8_0", summary.candidateId)
            assertEquals(2, summary.completedPrompts)
            assertEquals(0, summary.failedPrompts)
            assertEquals(2, progressSteps.size)
            assertEquals(1, progressSteps[0].promptIndex)
            assertEquals(2, progressSteps[1].promptIndex)
            assertTrue(summary.avgTokensPerSecond > 0.0)
            assertNotNull(summary.avgTtftMs)
            assertFalse(engine.isLoaded)
            assertEquals(1, bridge.unloadCount)
            assertEquals(1, bridge.trimHeapCount)
            assertEquals("Привіт", summary.results[0].answerText)
        }

    @Test
    fun capturesPromptErrorAndStillUnloadsModel() =
        runBlocking {
            val modelFile = createFakeModel("custom.gguf")
            val bridge = FakeBenchmarkBridge(failOnCall = 1)
            val engine = LlmEngine(bridge, Dispatchers.Unconfined)
            val runner = BenchmarkRunner(engine, FakeMetricsSampler())

            val summary =
                runner.runModel(
                    modelFile = modelFile,
                    options = BenchmarkRunOptions(prompts = BenchmarkPrompts.all.take(2)),
                )

            assertEquals(1, summary.completedPrompts)
            assertEquals(1, summary.failedPrompts)
            assertEquals("decode failed", summary.results[0].errorMessage)
            assertEquals(null, summary.results[1].errorMessage)
            assertFalse(engine.isLoaded)
            assertEquals(1, bridge.unloadCount)
        }

    private fun createFakeModel(name: String): File = tempFolder.newFile(name).apply { writeText("gguf") }

    private class FakeMetricsSampler : BenchmarkMetricsSampler {
        override fun sampleMemory(): MemorySnapshot =
            MemorySnapshot(
                totalPssKb = 500_000L,
                totalRssKb = 600_000L,
                availMemBytes = 2_000_000_000L,
                totalMemBytes = 6_000_000_000L,
                lowMemory = false,
            )

        override fun sampleThermal(): ThermalSnapshot =
            ThermalSnapshot(
                thermalStatusCode = 1,
                thermalStatusLabel = "LIGHT",
                batteryTempCelsius = 35.0f,
                batteryLevelPercent = 90,
            )

        override fun sampleDevice(): DeviceSnapshot =
            DeviceSnapshot(
                manufacturer = "Test",
                model = "Device",
                androidRelease = "17",
                sdkInt = 37,
                supportedAbis = listOf("arm64-v8a"),
                totalRamBytes = 6_000_000_000L,
                availableCores = 8,
            )
    }

    private class FakeBenchmarkBridge(
        private val failOnCall: Int = -1,
    ) : LlmNativeBridge {
        var unloadCount: Int = 0
        var trimHeapCount: Int = 0
        private var calls = 0

        override fun version(): String = "b13666"

        override fun load(
            modelPath: String,
            config: LlmConfig,
        ): Long = 1L

        override fun generate(
            handle: Long,
            prompt: String,
            params: GenerationParams,
            sink: LlmTokenSink,
        ): NativeGenerationResult {
            calls += 1
            if (calls == failOnCall) {
                throw LlmNativeException("decode failed")
            }
            Thread.sleep(2L)
            sink.onToken("Привіт".toByteArray(Charsets.UTF_8))
            return NativeGenerationResult(stopCode = 0, generatedTokens = 10)
        }

        override fun cancel(handle: Long) = Unit

        override fun resetCancel(handle: Long) = Unit

        override fun unload(handle: Long) {
            unloadCount += 1
        }

        override fun trimHeap() {
            trimHeapCount += 1
        }
    }
}
