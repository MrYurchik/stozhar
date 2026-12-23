package ua.stozhar.core.llm

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Offline text generation engine backed by the JNI llama.cpp bridge.
 *
 * A single model can be loaded at a time. [generate] streams valid UTF-8 text
 * chunks as [GenerationEvent.Token] and finishes with a single
 * [GenerationEvent.Completed]. Cancelling the collecting coroutine or calling
 * [cancel] aborts native decoding promptly; [unload] waits for an active
 * generation to stop before releasing the model memory.
 */
class LlmEngine internal constructor(
    private val bridge: LlmNativeBridge,
) {
    constructor() : this(JniLlmBridge)

    private val lock = Any()
    private var handle: Long = 0L
    private var busy = false
    private var activeGeneration: CompletableDeferred<Unit>? = null

    /** True while a model is loaded and not being unloaded. */
    val isLoaded: Boolean
        get() = synchronized(lock) { handle != 0L }

    /** llama.cpp library version string reported by the native layer. */
    val nativeVersion: String
        get() = bridge.version()

    /**
     * Loads [modelPath] into memory.
     *
     * @throws LlmException when the model file is missing or native loading fails.
     * @throws IllegalStateException when a model is already loaded or the engine is busy.
     */
    suspend fun load(
        modelPath: String,
        config: LlmConfig = LlmConfig(),
    ) {
        require(modelPath.isNotBlank()) { "modelPath must not be blank" }
        if (!File(modelPath).isFile) {
            throw LlmException("Model file not found: $modelPath")
        }
        synchronized(lock) {
            check(handle == 0L) { "Model is already loaded" }
            check(!busy) { "Engine is busy" }
            busy = true
        }

        var loadedHandle = 0L
        try {
            withContext(Dispatchers.IO) {
                loadedHandle = bridge.load(modelPath, config)
            }
            synchronized(lock) {
                handle = loadedHandle
                loadedHandle = 0L
            }
        } finally {
            synchronized(lock) { busy = false }
            // Covers cancellation between native load and handle publication.
            releaseLoadedHandle(loadedHandle)
        }
    }

    /**
     * Streams a completion for [prompt].
     *
     * The flow is cold: the model must already be loaded when collection
     * starts. Only one generation may run at a time. Cancelling collection
     * stops native decoding; calling [cancel] produces a final
     * [GenerationEvent.Completed] with [StopReason.CANCELLED].
     */
    fun generate(
        prompt: String,
        params: GenerationParams = GenerationParams(),
    ): Flow<GenerationEvent> =
        callbackFlow {
            val sessionHandle = beginGeneration()
            val startedAtNanos = System.nanoTime()
            val sink =
                LlmTokenSink { utf8 ->
                    trySend(GenerationEvent.Token(String(utf8, Charsets.UTF_8)))
                }
            val worker =
                launch(Dispatchers.IO) {
                    try {
                        val result = bridge.generate(sessionHandle, prompt, params, sink)
                        val reason = stopReasonFor(result.stopCode)
                        val elapsedMs = (System.nanoTime() - startedAtNanos) / NANOS_PER_MILLI
                        trySend(GenerationEvent.Completed(reason, result.generatedTokens, elapsedMs))
                        close()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: LlmException) {
                        close(failure)
                    }
                }
            try {
                awaitClose {
                    bridge.cancel(sessionHandle)
                }
            } finally {
                withContext(NonCancellable) {
                    worker.join()
                    endGeneration()
                }
            }
        }

    /**
     * Requests cancellation of the running generation, if any.
     *
     * Safe to call from any thread; the native decode loop observes the flag
     * between tokens and aborts prompt processing through its abort callback.
     */
    fun cancel() {
        val current = synchronized(lock) { handle }
        if (current != 0L) {
            bridge.cancel(current)
        }
    }

    /**
     * Cancels any active generation, waits for it to stop and frees the model.
     *
     * @throws IllegalStateException when no model is loaded or the engine is busy.
     */
    suspend fun unload() {
        val currentHandle: Long
        val pending: CompletableDeferred<Unit>?
        synchronized(lock) {
            check(handle != 0L) { "Model is not loaded" }
            check(!busy) { "Engine is busy" }
            busy = true
            currentHandle = handle
            pending = activeGeneration
        }
        if (pending != null) {
            bridge.cancel(currentHandle)
        }
        withContext(NonCancellable) {
            try {
                pending?.await()
                synchronized(lock) { handle = 0L }
                withContext(Dispatchers.IO) { bridge.unload(currentHandle) }
            } finally {
                synchronized(lock) {
                    if (handle == currentHandle) {
                        handle = 0L
                    }
                    busy = false
                }
            }
        }
    }

    /** Asks the native allocator to return unused heap pages to the OS. */
    fun trimHeap() = bridge.trimHeap()

    private suspend fun releaseLoadedHandle(loadedHandle: Long) {
        if (loadedHandle != 0L) {
            withContext(NonCancellable + Dispatchers.IO) { bridge.unload(loadedHandle) }
        }
    }

    private fun beginGeneration(): Long {
        synchronized(lock) {
            check(handle != 0L) { "Model is not loaded" }
            check(!busy) { "Engine is busy" }
            check(activeGeneration == null) { "Generation is already running" }
            activeGeneration = CompletableDeferred()
            return handle
        }
    }

    private fun endGeneration() {
        val pending =
            synchronized(lock) {
                val current = activeGeneration
                activeGeneration = null
                current
            }
        pending?.complete(Unit)
    }

    private fun stopReasonFor(stopCode: Int): StopReason =
        when (stopCode) {
            STOP_CODE_END_OF_GENERATION -> StopReason.END_OF_GENERATION
            STOP_CODE_MAX_TOKENS -> StopReason.MAX_TOKENS
            STOP_CODE_CANCELLED -> StopReason.CANCELLED
            STOP_CODE_CONTEXT_LIMIT -> StopReason.CONTEXT_LIMIT
            else -> throw LlmException("Unexpected native stop code: $stopCode")
        }

    private companion object {
        const val STOP_CODE_END_OF_GENERATION = 0
        const val STOP_CODE_MAX_TOKENS = 1
        const val STOP_CODE_CANCELLED = 2
        const val STOP_CODE_CONTEXT_LIMIT = 3
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
