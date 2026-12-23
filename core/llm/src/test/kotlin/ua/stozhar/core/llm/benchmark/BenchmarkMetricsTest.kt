package ua.stozhar.core.llm.benchmark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.stozhar.core.llm.GenerationParams
import ua.stozhar.core.llm.LlmConfig
import ua.stozhar.core.llm.StopReason

class BenchmarkMetricsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parsesProcRssFromSmapsRollupWithStatusFallback() {
        val smaps =
            tempFolder.newFile("smaps_rollup").apply {
                writeText(
                    """
                    555555554000-7ffffffff000 ---p 00000000 00:00 0 [rollup]
                    Rss:              154320 kB
                    Pss:               98112 kB
                    """.trimIndent(),
                )
            }
        val status =
            tempFolder.newFile("status").apply {
                writeText(
                    """
                    Name:	stozhar
                    VmRSS:	  123456 kB
                    """.trimIndent(),
                )
            }
        assertEquals(154_320L, AndroidBenchmarkMetricsSampler.readProcessRssKb(smaps, status))

        val emptySmaps = tempFolder.newFile("smaps_empty").apply { writeText("Pss: 100 kB\n") }
        assertEquals(123_456L, AndroidBenchmarkMetricsSampler.readProcessRssKb(emptySmaps, status))

        val badStatus = tempFolder.newFile("status_bad").apply { writeText("VmRSS: not-a-number kB\n") }
        assertEquals(0L, AndroidBenchmarkMetricsSampler.readProcessRssKb(emptySmaps, badStatus))
    }

    @Test
    fun escapesPipeInMarkdownTableCells() {
        val base = sampleReport()
        val report = base.copy(models = listOf(base.models.first().copy(displayName = "Qwen|3 4B")))
        val md = BenchmarkReportFormatter.formatMarkdown(report)
        assertTrue(md.contains("| Qwen\\|3 4B |"))
    }

    @Test
    fun computesTokensPerSecondAndHandlesEdgeCases() {
        assertEquals(20.0, BenchmarkMetrics.computeTokensPerSecond(40, 2000L), 0.001)
        assertEquals(0.0, BenchmarkMetrics.computeTokensPerSecond(0, 1000L), 0.001)
        assertEquals(0.0, BenchmarkMetrics.computeTokensPerSecond(10, 0L), 0.001)
        assertEquals(0.0, BenchmarkMetrics.computeTokensPerSecond(10, -5L), 0.001)
    }

    @Test
    fun computesAverageAndMedian() {
        assertEquals(0.0, BenchmarkMetrics.computeAverage(emptyList()), 0.001)
        assertEquals(0.0, BenchmarkMetrics.computeMedian(emptyList()), 0.001)
        assertEquals(3.0, BenchmarkMetrics.computeMedian(listOf(1.0, 9.0, 3.0)), 0.001)
        assertEquals(4.0, BenchmarkMetrics.computeMedian(listOf(1.0, 3.0, 5.0, 9.0)), 0.001)
        assertEquals(4.5, BenchmarkMetrics.computeAverage(listOf(1.0, 3.0, 5.0, 9.0)), 0.001)
    }

    @Test
    fun mapsThermalStatusCodes() {
        assertEquals("NONE", BenchmarkMetrics.thermalStatusLabel(0))
        assertEquals("LIGHT", BenchmarkMetrics.thermalStatusLabel(1))
        assertEquals("MODERATE", BenchmarkMetrics.thermalStatusLabel(2))
        assertEquals("SEVERE", BenchmarkMetrics.thermalStatusLabel(3))
        assertEquals("CRITICAL", BenchmarkMetrics.thermalStatusLabel(4))
        assertEquals("EMERGENCY", BenchmarkMetrics.thermalStatusLabel(5))
        assertEquals("SHUTDOWN", BenchmarkMetrics.thermalStatusLabel(6))
        assertEquals("UNKNOWN", BenchmarkMetrics.thermalStatusLabel(99))
    }

    @Test
    fun formatsJsonWithEscapedUkrainianText() {
        val json = BenchmarkReportFormatter.formatJson(sampleReport())
        assertTrue(json.contains("\"schemaVersion\": 1"))
        assertTrue(json.contains("\"promptText\": \"Питання \\\"тест\\\"\""))
        assertTrue(json.contains("\"answerText\": \"Рядок 1\\nРядок 2\\tok\""))
        assertTrue(json.contains("\"maxThermalStatusLabel\": \"LIGHT\""))
    }

    @Test
    fun formatsMarkdownSummaryAndPromptDetails() {
        val md = BenchmarkReportFormatter.formatMarkdown(sampleReport())
        assertTrue(md.contains("# Stozhar On-Device LLM Benchmark Report"))
        assertTrue(md.contains("Qwen3 1.7B (Q8_0)"))
        assertTrue(md.contains("12.00"))
        assertTrue(md.contains("LIGHT"))
        assertTrue(md.contains("uk-01"))
    }

    private fun sampleReport(): BenchmarkReport {
        val mem = MemorySnapshot(100_000L, 120_000L, 2_000_000_000L, 4_000_000_000L, false)
        val thermal = ThermalSnapshot(1, "LIGHT", 36.5f, 82)
        val result =
            PromptBenchmarkResult(
                promptId = "uk-01",
                category = PromptCategory.FIRST_AID,
                promptText = "Питання \"тест\"",
                answerText = "Рядок 1\nРядок 2\tok",
                stopReason = StopReason.END_OF_GENERATION,
                generatedTokens = 12,
                durationMs = 1000L,
                ttftMs = 200L,
                tokensPerSecond = 12.0,
                memoryBefore = mem,
                memoryAfter = mem,
                thermalBefore = thermal,
                thermalAfter = thermal,
            )
        val summary =
            ModelBenchmarkSummary(
                candidateId = "qwen3-1.7b-q8_0",
                displayName = "Qwen3 1.7B (Q8_0)",
                modelFileName = "Qwen3-1.7B-Q8_0.gguf",
                modelFileSizeBytes = 1024L * 1024L,
                loadDurationMs = 500L,
                peakPssKb = 100_000L,
                peakRssKb = 120_000L,
                avgTokensPerSecond = 12.0,
                medianTokensPerSecond = 12.0,
                avgTtftMs = 200.0,
                maxThermalStatusCode = 1,
                maxThermalStatusLabel = "LIGHT",
                maxBatteryTempCelsius = 36.5f,
                completedPrompts = 1,
                failedPrompts = 0,
                totalDurationMs = 1500L,
                results = listOf(result),
            )
        return BenchmarkReport(
            schemaVersion = BenchmarkReport.SCHEMA_VERSION,
            generatedAtIso = "2026-12-24T00:00:00Z",
            appVersion = "0.1.0 (1)",
            llamaCppVersion = "b13666",
            device =
                DeviceSnapshot(
                    manufacturer = "Google",
                    model = "Pixel",
                    androidRelease = "17",
                    sdkInt = 37,
                    supportedAbis = listOf("arm64-v8a"),
                    totalRamBytes = 8_000_000_000L,
                    availableCores = 8,
                ),
            config = LlmConfig(),
            generationParams = GenerationParams(),
            models = listOf(summary),
        )
    }
}
