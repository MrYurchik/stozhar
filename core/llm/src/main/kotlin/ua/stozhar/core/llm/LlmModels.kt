package ua.stozhar.core.llm

/**
 * Runtime configuration of a loaded llama.cpp session.
 *
 * @property contextSize number of tokens the KV cache can hold.
 * @property batchSize maximum number of prompt tokens processed per decode
 *   step; must not exceed [contextSize].
 * @property threadCount worker threads used for prompt processing and
 *   token generation.
 */
data class LlmConfig(
    val contextSize: Int = DEFAULT_CONTEXT_SIZE,
    val batchSize: Int = DEFAULT_BATCH_SIZE,
    val threadCount: Int = DEFAULT_THREAD_COUNT,
) {
    init {
        require(contextSize >= MIN_CONTEXT_SIZE) {
            "contextSize must be at least $MIN_CONTEXT_SIZE"
        }
        require(batchSize in 1..contextSize) {
            "batchSize must be between 1 and contextSize"
        }
        require(threadCount in 1..MAX_THREAD_COUNT) {
            "threadCount must be between 1 and $MAX_THREAD_COUNT"
        }
    }

    companion object {
        const val DEFAULT_CONTEXT_SIZE = 2048
        const val DEFAULT_BATCH_SIZE = 512
        const val DEFAULT_THREAD_COUNT = 4
        const val MIN_CONTEXT_SIZE = 64
        const val MAX_THREAD_COUNT = 64
    }
}

/**
 * Sampling settings for one generation request.
 *
 * @property maxTokens hard upper bound of generated tokens.
 * @property temperature sampling temperature; 0 selects greedy decoding.
 * @property topK top-K cutoff; 0 disables it.
 * @property topP nucleus sampling probability in (0, 1].
 * @property repeatPenalty repetition penalty; 1 disables it.
 * @property seed sampler seed; negative values pick a fresh random seed.
 */
data class GenerationParams(
    val maxTokens: Int = DEFAULT_MAX_TOKENS,
    val temperature: Float = DEFAULT_TEMPERATURE,
    val topK: Int = DEFAULT_TOP_K,
    val topP: Float = DEFAULT_TOP_P,
    val repeatPenalty: Float = DEFAULT_REPEAT_PENALTY,
    val seed: Int = DEFAULT_SEED,
) {
    init {
        require(maxTokens > 0) { "maxTokens must be positive" }
        require(temperature >= 0f) { "temperature must not be negative" }
        require(topK >= 0) { "topK must not be negative" }
        require(topP > 0f && topP <= 1f) { "topP must be in (0, 1]" }
        require(repeatPenalty > 0f) { "repeatPenalty must be positive" }
    }

    companion object {
        const val DEFAULT_MAX_TOKENS = 256
        const val DEFAULT_TEMPERATURE = 0.7f
        const val DEFAULT_TOP_K = 40
        const val DEFAULT_TOP_P = 0.95f
        const val DEFAULT_REPEAT_PENALTY = 1.1f
        const val DEFAULT_SEED = -1
    }
}

/** Events emitted while a prompt is being answered. */
sealed interface GenerationEvent {
    /** A valid UTF-8 text chunk produced from one or more model tokens. */
    data class Token(
        val text: String,
    ) : GenerationEvent

    /** Terminal event emitted once generation stops for any non-error reason. */
    data class Completed(
        val stopReason: StopReason,
        val generatedTokens: Int,
        val durationMs: Long,
    ) : GenerationEvent
}

/** Why generation stopped. */
enum class StopReason {
    /** The model produced an end-of-generation token. */
    END_OF_GENERATION,

    /** [GenerationParams.maxTokens] was reached. */
    MAX_TOKENS,

    /** The context window filled up before maxTokens was reached. */
    CONTEXT_LIMIT,

    /** Generation was stopped through [LlmEngine.cancel]. */
    CANCELLED,
}

/** Base class for engine failures. */
open class LlmException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

/** Native llama.cpp failure reported by the JNI layer. */
class LlmNativeException(
    message: String,
) : LlmException(message)
