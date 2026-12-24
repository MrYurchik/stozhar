package ua.stozhar.core.llm

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.stozhar.core.model.PowerSavePolicy
import java.io.File

/**
 * Offline text generation engine backed by the JNI llama.cpp bridge.
 *
 * A single model can be loaded at a time. [generate] streams valid UTF-8 text
 * chunks as [GenerationEvent.Token] and finishes with a single
 * [GenerationEvent.Completed]. Cancelling the collecting coroutine or calling
 * [cancel] aborts native decoding promptly; [unload] waits for an active
 * generation to stop before releasing the model memory.
 *
 * While [isPowerSaveEnabled] reports `true` (battery saver mode, APP-504) the
 * engine refuses to load a model or start a generation with [LlmException]
 * carrying [PowerSavePolicy.LOCAL_AI_DISABLED_MESSAGE]; pair it with
 * [LlmPowerSaveController] to release a resident model as soon as the mode is
 * switched on.
 */
class LlmEngine internal constructor(
    private val bridge: LlmNativeBridge,
    private val workerDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val isPowerSaveEnabled: () -> Boolean = { false },
) {
    constructor() : this(JniLlmBridge)

    /**
     * Serializes native [LlmNativeBridge.cancel], [LlmNativeBridge.resetCancel]
     * and [LlmNativeBridge.unload] calls so a session handle can never be
     * freed while a cancel request is being dispatched to it.
     */
    private val nativeLock = Any()
    private val lock = Any()
    private var handle: Long = 0L
    private var busy = false
    private var activeGeneration: Generation? = null

    /** True while a model is loaded and not being unloaded. */
    val isLoaded: Boolean
        get() = synchronized(lock) { handle != 0L }

    /** llama.cpp library version string reported by the native layer. */
    val nativeVersion: String
        get() = bridge.version()

    /**
     * Loads [modelPath] into memory.
     *
     * @throws LlmException when the model file is missing, native loading fails
     *   or battery saver mode disables local AI.
     * @throws IllegalStateException when a model is already loaded or the engine is busy.
     */
    suspend fun load(
        modelPath: String,
        config: LlmConfig = LlmConfig(),
    ) {
        require(modelPath.isNotBlank()) { "modelPath must not be blank" }
        val preflightFailure =
            when {
                isPowerSaveEnabled() -> LlmException(PowerSavePolicy.LOCAL_AI_DISABLED_MESSAGE)
                !File(modelPath).isFile -> LlmException("Model file not found: $modelPath")
                else -> null
            }
        if (preflightFailure != null) {
            throw preflightFailure
        }
        synchronized(lock) {
            check(handle == 0L) { "Model is already loaded" }
            check(!busy) { "Engine is busy" }
            busy = true
        }

        var loadedHandle = 0L
        var published = false
        try {
            withContext(Dispatchers.IO) {
                loadedHandle = bridge.load(modelPath, config)
            }
            published =
                synchronized(lock) {
                    // Battery saver may have been switched on while the native
                    // load was running: keep the local handle so the finally
                    // block releases it instead of publishing it as loaded.
                    if (isPowerSaveEnabled()) {
                        false
                    } else {
                        handle = loadedHandle
                        loadedHandle = 0L
                        true
                    }
                }
            if (!published) {
                throw LlmException(PowerSavePolicy.LOCAL_AI_DISABLED_MESSAGE)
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
            if (isPowerSaveEnabled()) {
                close(LlmException(PowerSavePolicy.LOCAL_AI_DISABLED_MESSAGE))
                return@callbackFlow
            }
            val generation = beginGeneration()
            val startedAtNanos = System.nanoTime()
            val sink =
                LlmTokenSink { utf8 ->
                    // The native decode thread may outpace the collector; block
                    // instead of dropping tokens when the flow buffer is full.
                    trySendBlocking(GenerationEvent.Token(String(utf8, Charsets.UTF_8)))
                }
            val worker =
                launch(workerDispatcher) {
                    try {
                        val result =
                            if (generation.isCancelled()) {
                                NativeGenerationResult(STOP_CODE_CANCELLED, 0)
                            } else {
                                bridge.generate(generation.handle, prompt, params, sink)
                            }
                        val reason = stopReasonFor(result.stopCode)
                        val elapsedMs = (System.nanoTime() - startedAtNanos) / NANOS_PER_MILLI
                        synchronized(lock) { generation.finished = true }
                        trySendBlocking(
                            GenerationEvent.Completed(reason, result.generatedTokens, elapsedMs),
                        )
                        close()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: LlmException) {
                        close(failure)
                    }
                }
            try {
                awaitClose {
                    cancelGeneration(generation)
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
        synchronized(nativeLock) {
            val target =
                synchronized(lock) {
                    val generation = activeGeneration
                    generation?.cancelled = true
                    generation?.handle ?: handle
                }
            if (target != 0L) {
                bridge.cancel(target)
            }
        }
    }

    /**
     * Cancels any active generation, waits for it to stop and frees the model.
     *
     * @throws IllegalStateException when no model is loaded or the engine is busy.
     */
    suspend fun unload() {
        val currentHandle: Long
        val pending: Generation?
        synchronized(lock) {
            check(handle != 0L) { "Model is not loaded" }
            check(!busy) { "Engine is busy" }
            busy = true
            currentHandle = handle
            pending = activeGeneration
            pending?.cancelled = true
        }
        if (pending != null) {
            cancelGeneration(pending)
        }
        withContext(NonCancellable) {
            try {
                pending?.done?.await()
                withContext(Dispatchers.IO) {
                    // Holding nativeLock while freeing the session keeps
                    // cancel() from dispatching to a handle that no longer
                    // exists; the handle is cleared first so late cancels
                    // observe no loaded model.
                    synchronized(nativeLock) {
                        synchronized(lock) { handle = 0L }
                        bridge.unload(currentHandle)
                    }
                }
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

    private fun beginGeneration(): Generation =
        synchronized(nativeLock) {
            synchronized(lock) {
                check(handle != 0L) { "Model is not loaded" }
                check(!busy) { "Engine is busy" }
                check(activeGeneration == null) { "Generation is already running" }
                // Clear a cancel flag left by a previous generation (or by a
                // cancel() call while idle) before publishing the generation.
                // Holding nativeLock makes this atomic with respect to
                // cancel()/unload(), so a cancel that arrives after
                // publication is never wiped by the native generate call.
                bridge.resetCancel(handle)
                val generation = Generation(handle)
                activeGeneration = generation
                generation
            }
        }

    private fun cancelGeneration(generation: Generation) {
        synchronized(nativeLock) {
            val notifyNative =
                synchronized(lock) {
                    if (generation.finished) {
                        false
                    } else {
                        generation.cancelled = true
                        true
                    }
                }
            // The generation is still active, so unload() cannot have freed
            // the handle yet; nativeLock keeps that ordering even if a
            // concurrent unload is already waiting for this generation.
            if (notifyNative) {
                bridge.cancel(generation.handle)
            }
        }
    }

    private fun endGeneration() {
        val pending =
            synchronized(lock) {
                val current = activeGeneration
                activeGeneration = null
                current
            }
        pending?.done?.complete(Unit)
    }

    /** State of one in-flight generation; fields are guarded by [lock]. */
    private inner class Generation(
        val handle: Long,
    ) {
        val done = CompletableDeferred<Unit>()
        var cancelled: Boolean = false
        var finished: Boolean = false

        fun isCancelled(): Boolean = synchronized(lock) { cancelled }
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
