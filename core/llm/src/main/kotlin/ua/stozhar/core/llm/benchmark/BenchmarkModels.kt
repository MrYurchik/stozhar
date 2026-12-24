package ua.stozhar.core.llm.benchmark

import ua.stozhar.core.llm.GenerationParams
import ua.stozhar.core.llm.LlmConfig
import ua.stozhar.core.llm.StopReason

/** Model family evaluated in the CP-1 on-device benchmark. */
enum class ModelFamily(
    val label: String,
) {
    QWEN("Qwen"),
    GEMMA("Gemma"),
}

/** Approximate parameter class requested by APP-602. */
enum class ModelSizeClass(
    val label: String,
) {
    CLASS_1B("~1B"),
    CLASS_2B("~2B"),
    CLASS_4B("~4B"),
}

/** License family of a benchmarked model candidate. */
enum class ModelLicense(
    val spdxOrName: String,
    val gplV3Compatible: Boolean,
    val requiresOwnerDecision: Boolean,
) {
    APACHE_2_0(
        spdxOrName = "Apache-2.0",
        gplV3Compatible = true,
        requiresOwnerDecision = false,
    ),
    GEMMA_TERMS_OF_USE(
        spdxOrName = "Gemma Terms of Use",
        gplV3Compatible = false,
        requiresOwnerDecision = true,
    ),
}

/** Topic bucket for the 50 Ukrainian benchmark prompts. */
enum class PromptCategory(
    val id: String,
    val label: String,
) {
    FIRST_AID("first_aid", "First aid"),
    SURVIVAL("survival", "Survival"),
    SAFETY("safety", "Safety"),
    NAVIGATION("navigation", "Navigation"),
    RADIO_COMMS("radio_comms", "Radio and comms"),
    PSYCHOLOGY_GENERAL("psychology_general", "Psychology and general"),
}

/**
 * Verified Hugging Face GGUF candidate metadata from docs/SOURCES.md.
 * Checksums are pinned from the repository's LFS metadata; gated models are
 * recorded for completeness and marked unavailable for account-free downloads.
 */
data class BenchmarkModelCandidate(
    val id: String,
    val displayName: String,
    val family: ModelFamily,
    val sizeClass: ModelSizeClass,
    val repository: String,
    val revision: String,
    val fileName: String,
    val expectedBytes: Long,
    val expectedSha256: String?,
    val license: ModelLicense,
    val licenseUrl: String,
    val gated: Boolean,
    val downloadUrl: String,
    val notes: String = "",
)

/** One Ukrainian prompt in the CP-1 benchmark suite. */
data class BenchmarkPrompt(
    val id: String,
    val category: PromptCategory,
    val question: String,
    val critical: Boolean = false,
    val safetyNote: String = "",
)

/** Process and system RAM snapshot captured around a prompt or model load. */
data class MemorySnapshot(
    val totalPssKb: Long,
    val totalRssKb: Long,
    val availMemBytes: Long,
    val totalMemBytes: Long,
    val lowMemory: Boolean,
)

/** Device thermal state and battery temperature snapshot. */
data class ThermalSnapshot(
    val thermalStatusCode: Int,
    val thermalStatusLabel: String,
    val batteryTempCelsius: Float?,
    val batteryLevelPercent: Int?,
)

/** Outcome of running a single prompt against a loaded model. */
data class PromptBenchmarkResult(
    val promptId: String,
    val category: PromptCategory,
    val promptText: String,
    val answerText: String,
    val stopReason: StopReason?,
    val generatedTokens: Int,
    val durationMs: Long,
    val ttftMs: Long?,
    val tokensPerSecond: Double,
    val memoryBefore: MemorySnapshot,
    val memoryAfter: MemorySnapshot,
    val thermalBefore: ThermalSnapshot,
    val thermalAfter: ThermalSnapshot,
    val errorMessage: String? = null,
)

/** Aggregated metrics and per-prompt results for a single GGUF file. */
data class ModelBenchmarkSummary(
    val candidateId: String?,
    val displayName: String,
    val modelFileName: String,
    val modelFileSizeBytes: Long,
    val loadDurationMs: Long,
    val peakPssKb: Long,
    val peakRssKb: Long,
    val avgTokensPerSecond: Double,
    val medianTokensPerSecond: Double,
    val avgTtftMs: Double?,
    val maxThermalStatusCode: Int,
    val maxThermalStatusLabel: String,
    val maxBatteryTempCelsius: Float?,
    val completedPrompts: Int,
    val failedPrompts: Int,
    val totalDurationMs: Long,
    val results: List<PromptBenchmarkResult>,
)

/** Non-identifying hardware and OS snapshot for comparing CP-1 reports. */
data class DeviceSnapshot(
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val sdkInt: Int,
    val supportedAbis: List<String>,
    val totalRamBytes: Long,
    val availableCores: Int,
)

/** Full benchmark report exported as JSON and Markdown for CP-1. */
data class BenchmarkReport(
    val schemaVersion: Int,
    val generatedAtIso: String,
    val appVersion: String,
    val llamaCppVersion: String,
    val device: DeviceSnapshot,
    val config: LlmConfig,
    val generationParams: GenerationParams,
    val models: List<ModelBenchmarkSummary>,
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }
}

/** Progress update emitted by [BenchmarkRunner] during execution. */
data class BenchmarkProgress(
    val modelName: String,
    val promptIndex: Int,
    val totalPrompts: Int,
    val currentPromptId: String,
    val lastTokensPerSecond: Double?,
    val currentPssKb: Long,
    val currentThermalLabel: String,
    val currentBatteryTempCelsius: Float?,
)
