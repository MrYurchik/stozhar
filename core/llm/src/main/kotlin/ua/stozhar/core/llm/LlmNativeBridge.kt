package ua.stozhar.core.llm

/**
 * Receives raw UTF-8 bytes of a streamed text chunk.
 *
 * Bytes are passed instead of a [String] to avoid JNI modified-UTF-8
 * limitations for characters outside the basic multilingual plane.
 */
fun interface LlmTokenSink {
    fun onToken(utf8: ByteArray)
}

internal data class NativeGenerationResult(
    val stopCode: Int,
    val generatedTokens: Int,
)

internal interface LlmNativeBridge {
    fun load(
        modelPath: String,
        config: LlmConfig,
    ): Long

    fun generate(
        handle: Long,
        prompt: String,
        params: GenerationParams,
        sink: LlmTokenSink,
    ): NativeGenerationResult

    fun cancel(handle: Long)

    /**
     * Clears the native cancel flag before a new generation is published.
     * Called by the engine after the previous generation has stopped, so no
     * decode loop can observe the cleared flag.
     */
    fun resetCancel(handle: Long)

    fun unload(handle: Long)

    fun trimHeap()

    fun version(): String
}

// The bridge mirrors the JNI surface one-to-one: seven interface methods plus
// their seven native entry points.
@Suppress("TooManyFunctions")
internal object JniLlmBridge : LlmNativeBridge {
    init {
        System.loadLibrary("stozhar_llm")
    }

    override fun load(
        modelPath: String,
        config: LlmConfig,
    ): Long = nativeLoad(modelPath, config.contextSize, config.batchSize, config.threadCount)

    override fun generate(
        handle: Long,
        prompt: String,
        params: GenerationParams,
        sink: LlmTokenSink,
    ): NativeGenerationResult {
        val packed =
            nativeGenerate(
                handle,
                prompt,
                params.maxTokens,
                params.temperature,
                params.topK,
                params.topP,
                params.repeatPenalty,
                params.seed,
                sink,
            )
        return NativeGenerationResult(
            stopCode = packed.toInt(),
            generatedTokens = (packed ushr BITS_PER_INT).toInt(),
        )
    }

    override fun cancel(handle: Long) = nativeCancel(handle)

    override fun resetCancel(handle: Long) = nativeResetCancel(handle)

    override fun unload(handle: Long) = nativeUnload(handle)

    override fun trimHeap() = nativeTrimHeap()

    override fun version(): String = nativeVersion()

    private external fun nativeLoad(
        modelPath: String,
        contextSize: Int,
        batchSize: Int,
        threadCount: Int,
    ): Long

    // The flat JNI signature avoids allocating a parameter object per token stream.
    @Suppress("LongParameterList")
    private external fun nativeGenerate(
        handle: Long,
        prompt: String,
        maxTokens: Int,
        temperature: Float,
        topK: Int,
        topP: Float,
        repeatPenalty: Float,
        seed: Int,
        sink: LlmTokenSink,
    ): Long

    private external fun nativeCancel(handle: Long)

    private external fun nativeResetCancel(handle: Long)

    private external fun nativeUnload(handle: Long)

    private external fun nativeTrimHeap()

    private external fun nativeVersion(): String

    private const val BITS_PER_INT = 32
}
