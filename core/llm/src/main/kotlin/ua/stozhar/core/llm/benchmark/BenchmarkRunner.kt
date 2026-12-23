package ua.stozhar.core.llm.benchmark

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import ua.stozhar.core.llm.GenerationEvent
import ua.stozhar.core.llm.GenerationParams
import ua.stozhar.core.llm.LlmConfig
import ua.stozhar.core.llm.LlmEngine
import ua.stozhar.core.llm.LlmException
import ua.stozhar.core.llm.StopReason
import java.io.File

/** Options controlling a single [BenchmarkRunner.runModel] execution. */
data class BenchmarkRunOptions(
    val displayName: String? = null,
    val candidateId: String? = null,
    val prompts: List<BenchmarkPrompt> = BenchmarkPrompts.all,
    val config: LlmConfig = LlmConfig(),
    val params: GenerationParams = GenerationParams(),
)

/** Samples device RAM and thermal telemetry around benchmark runs. */
interface BenchmarkMetricsSampler {
    fun sampleMemory(): MemorySnapshot

    fun sampleThermal(): ThermalSnapshot

    fun sampleDevice(): DeviceSnapshot
}

/**
 * Executes a prompt suite against one local GGUF model via [LlmEngine] and
 * records answers, TTFT, tokens/second, RAM, and thermal measurements.
 */
class BenchmarkRunner(
    private val engine: LlmEngine,
    private val sampler: BenchmarkMetricsSampler,
    private val clockNanos: () -> Long = System::nanoTime,
) {
    /**
     * Loads [modelFile], runs [prompts], always unloads the model afterward,
     * and returns the aggregated [ModelBenchmarkSummary].
     */
    suspend fun runModel(
        modelFile: File,
        options: BenchmarkRunOptions = BenchmarkRunOptions(),
        onProgress: (BenchmarkProgress) -> Unit = {},
    ): ModelBenchmarkSummary {
        val displayName = options.displayName ?: defaultDisplayName(modelFile)
        val candidateId = options.candidateId ?: BenchmarkCandidates.findByFileName(modelFile.name)?.id
        val totalStartNanos = clockNanos()
        val loadStartNanos = clockNanos()
        engine.load(modelFile.absolutePath, options.config)
        val loadDurationMs = nanosToMillis(clockNanos() - loadStartNanos)

        val results = mutableListOf<PromptBenchmarkResult>()
        try {
            for ((index, prompt) in options.prompts.withIndex()) {
                val result = runSinglePrompt(prompt, options.params)
                results.add(result)
                onProgress(
                    BenchmarkProgress(
                        modelName = displayName,
                        promptIndex = index + 1,
                        totalPrompts = options.prompts.size,
                        currentPromptId = prompt.id,
                        lastTokensPerSecond = if (result.errorMessage == null) result.tokensPerSecond else null,
                        currentPssKb = result.memoryAfter.totalPssKb,
                        currentThermalLabel = result.thermalAfter.thermalStatusLabel,
                        currentBatteryTempCelsius = result.thermalAfter.batteryTempCelsius,
                    ),
                )
            }
        } finally {
            if (engine.isLoaded) {
                engine.unload()
            }
            engine.trimHeap()
        }

        val totalDurationMs = nanosToMillis(clockNanos() - totalStartNanos)
        return summarize(
            RunMeta(
                candidateId = candidateId,
                displayName = displayName,
                modelFile = modelFile,
                loadDurationMs = loadDurationMs,
                totalDurationMs = totalDurationMs,
            ),
            results = results,
        )
    }

    private suspend fun runSinglePrompt(
        prompt: BenchmarkPrompt,
        params: GenerationParams,
    ): PromptBenchmarkResult {
        val memoryBefore = sampler.sampleMemory()
        val thermalBefore = sampler.sampleThermal()
        val startedNanos = clockNanos()
        var firstTokenNanos: Long? = null
        val answer = StringBuilder()
        var stopReason: StopReason? = null
        var generatedTokens = 0
        var durationMs = 0L
        var errorMessage: String? = null
        var sawCompleted = false

        try {
            engine.generate(prompt.question, params).collect { event ->
                when (event) {
                    is GenerationEvent.Token -> {
                        if (firstTokenNanos == null) {
                            firstTokenNanos = clockNanos()
                        }
                        answer.append(event.text)
                    }

                    is GenerationEvent.Completed -> {
                        sawCompleted = true
                        stopReason = event.stopReason
                        generatedTokens = event.generatedTokens
                        durationMs = event.durationMs
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            engine.cancel()
            throw cancelled
        } catch (failure: LlmException) {
            errorMessage = failure.message ?: failure::class.java.simpleName
            durationMs = nanosToMillis(clockNanos() - startedNanos)
        }

        val resolvedError = errorMessage ?: MISSING_COMPLETION_ERROR.takeIf { !sawCompleted }
        val resolvedDuration =
            if (errorMessage == null && !sawCompleted) nanosToMillis(clockNanos() - startedNanos) else durationMs
        return PromptBenchmarkResult(
            promptId = prompt.id,
            category = prompt.category,
            promptText = prompt.question,
            answerText = answer.toString(),
            stopReason = stopReason,
            generatedTokens = generatedTokens,
            durationMs = resolvedDuration,
            ttftMs = firstTokenNanos?.let { nanosToMillis(it - startedNanos) },
            tokensPerSecond = BenchmarkMetrics.computeTokensPerSecond(generatedTokens, resolvedDuration),
            memoryBefore = memoryBefore,
            memoryAfter = sampler.sampleMemory(),
            thermalBefore = thermalBefore,
            thermalAfter = sampler.sampleThermal(),
            errorMessage = resolvedError,
        )
    }

    private data class RunMeta(
        val candidateId: String?,
        val displayName: String,
        val modelFile: File,
        val loadDurationMs: Long,
        val totalDurationMs: Long,
    )

    private fun summarize(
        meta: RunMeta,
        results: List<PromptBenchmarkResult>,
    ): ModelBenchmarkSummary {
        val successful = results.filter { it.errorMessage == null }
        val tpsValues = successful.map { it.tokensPerSecond }
        val ttftValues = successful.mapNotNull { it.ttftMs?.toDouble() }
        val peakPssKb = results.maxOfOrNull { maxOf(it.memoryBefore.totalPssKb, it.memoryAfter.totalPssKb) } ?: 0L
        val peakRssKb = results.maxOfOrNull { maxOf(it.memoryBefore.totalRssKb, it.memoryAfter.totalRssKb) } ?: 0L
        val maxThermal =
            results.maxOfOrNull { maxOf(it.thermalBefore.thermalStatusCode, it.thermalAfter.thermalStatusCode) } ?: 0
        val maxBatteryTemp =
            results
                .flatMap { listOfNotNull(it.thermalBefore.batteryTempCelsius, it.thermalAfter.batteryTempCelsius) }
                .maxOrNull()

        return ModelBenchmarkSummary(
            candidateId = meta.candidateId,
            displayName = meta.displayName,
            modelFileName = meta.modelFile.name,
            modelFileSizeBytes = meta.modelFile.length(),
            loadDurationMs = meta.loadDurationMs,
            peakPssKb = peakPssKb,
            peakRssKb = peakRssKb,
            avgTokensPerSecond = BenchmarkMetrics.computeAverage(tpsValues),
            medianTokensPerSecond = BenchmarkMetrics.computeMedian(tpsValues),
            avgTtftMs = if (ttftValues.isEmpty()) null else ttftValues.average(),
            maxThermalStatusCode = maxThermal,
            maxThermalStatusLabel = BenchmarkMetrics.thermalStatusLabel(maxThermal),
            maxBatteryTempCelsius = maxBatteryTemp,
            completedPrompts = successful.size,
            failedPrompts = results.size - successful.size,
            totalDurationMs = meta.totalDurationMs,
            results = results,
        )
    }

    private fun defaultDisplayName(modelFile: File): String =
        BenchmarkCandidates.findByFileName(modelFile.name)?.displayName ?: modelFile.nameWithoutExtension

    private fun nanosToMillis(nanos: Long): Long = (nanos.coerceAtLeast(0L) / NANOS_PER_MILLI)

    companion object {
        private const val NANOS_PER_MILLI = 1_000_000L
        private const val MISSING_COMPLETION_ERROR = "Generation ended without completion event"
    }
}
