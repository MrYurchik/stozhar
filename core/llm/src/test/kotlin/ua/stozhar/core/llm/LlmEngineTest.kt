package ua.stozhar.core.llm

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class LlmEngineTest {
    private class FakeNativeBridge : LlmNativeBridge {
        private val nextHandle = AtomicLong(1L)
        val loadCalls = CopyOnWriteArrayList<Pair<String, LlmConfig>>()
        val unloadedHandles = CopyOnWriteArrayList<Long>()
        val events = CopyOnWriteArrayList<String>()
        val cancelCalls = AtomicInteger()
        val trimCalls = AtomicInteger()
        private val cancelled = ConcurrentHashMap<Long, AtomicBoolean>()

        @Volatile
        var loadFailure: Throwable? = null

        @Volatile
        var generateBlock: ((Long, String, GenerationParams, LlmTokenSink) -> NativeGenerationResult)? = null

        override fun load(
            modelPath: String,
            config: LlmConfig,
        ): Long {
            loadFailure?.let { throw it }
            loadCalls += modelPath to config
            return nextHandle.getAndIncrement()
        }

        override fun generate(
            handle: Long,
            prompt: String,
            params: GenerationParams,
            sink: LlmTokenSink,
        ): NativeGenerationResult {
            events += "generate-start"
            try {
                val block =
                    generateBlock
                        ?: return NativeGenerationResult(STOP_END_OF_GENERATION, 0)
                return block(handle, prompt, params, sink)
            } finally {
                events += "generate-end"
            }
        }

        override fun cancel(handle: Long) {
            cancelCalls.incrementAndGet()
            cancelled[handle]?.set(true)
        }

        override fun unload(handle: Long) {
            events += "unload"
            unloadedHandles += handle
        }

        override fun trimHeap() {
            trimCalls.incrementAndGet()
        }

        override fun version(): String = "test-version"

        fun registerHandle(handle: Long) {
            cancelled[handle] = AtomicBoolean(false)
        }

        fun isCancelled(handle: Long): Boolean = cancelled[handle]?.get() ?: false
    }

    private suspend fun assertFailsWith(
        expected: Class<out Throwable>,
        block: suspend () -> Unit,
    ): Throwable {
        try {
            block()
        } catch (failure: Throwable) {
            if (expected.isInstance(failure)) {
                return failure
            }
            throw failure
        }
        throw AssertionError("Expected ${expected.simpleName} to be thrown")
    }

    private fun engineWithFake(): Pair<LlmEngine, FakeNativeBridge> {
        val bridge = FakeNativeBridge()
        return LlmEngine(bridge) to bridge
    }

    private fun withModelFile(block: suspend CoroutineScope.(String) -> Unit) =
        runBlocking {
            val file = Files.createTempFile("stozhar-llm-test", ".gguf").toFile()
            try {
                file.writeText("fake-model")
                block(file.absolutePath)
            } finally {
                file.delete()
            }
        }

    @Test
    fun configRejectsInvalidValues() {
        assertThrows(IllegalArgumentException::class.java) { LlmConfig(contextSize = 8) }
        assertThrows(IllegalArgumentException::class.java) {
            LlmConfig(contextSize = 128, batchSize = 256)
        }
        assertThrows(IllegalArgumentException::class.java) { LlmConfig(threadCount = 0) }
    }

    @Test
    fun generationParamsRejectInvalidValues() {
        assertThrows(IllegalArgumentException::class.java) { GenerationParams(maxTokens = 0) }
        assertThrows(IllegalArgumentException::class.java) { GenerationParams(temperature = -0.1f) }
        assertThrows(IllegalArgumentException::class.java) { GenerationParams(topK = -1) }
        assertThrows(IllegalArgumentException::class.java) { GenerationParams(topP = 0f) }
        assertThrows(IllegalArgumentException::class.java) { GenerationParams(topP = 1.5f) }
        assertThrows(IllegalArgumentException::class.java) { GenerationParams(repeatPenalty = 0f) }
    }

    @Test
    fun loadRejectsMissingModelFile() =
        runBlocking {
            val (engine, bridge) = engineWithFake()
            assertFailsWith(LlmException::class.java) {
                engine.load(File("missing-model.gguf").absolutePath)
            }
            assertFalse(engine.isLoaded)
            assertTrue(bridge.loadCalls.isEmpty())
        }

    @Test
    fun loadAndUnloadTrackNativeHandle() =
        withModelFile { path ->
            val (engine, bridge) = engineWithFake()
            val config = LlmConfig(contextSize = 512, batchSize = 128, threadCount = 2)
            engine.load(path, config)
            assertTrue(engine.isLoaded)
            assertEquals(1, bridge.loadCalls.size)
            assertEquals(path, bridge.loadCalls.first().first)
            assertEquals(config, bridge.loadCalls.first().second)

            assertFailsWith(IllegalStateException::class.java) { engine.load(path, config) }

            engine.unload()
            assertFalse(engine.isLoaded)
            assertEquals(listOf(1L), bridge.unloadedHandles)
            assertFailsWith(IllegalStateException::class.java) { engine.unload() }
        }

    @Test
    fun generateStreamsTokensAndCompletes() =
        withModelFile { path ->
            val (engine, bridge) = engineWithFake()
            bridge.generateBlock = { _, _, _, sink ->
                sink.onToken("Привіт, ".toByteArray(Charsets.UTF_8))
                sink.onToken("світ 🙂".toByteArray(Charsets.UTF_8))
                NativeGenerationResult(STOP_END_OF_GENERATION, 2)
            }
            val params = GenerationParams(maxTokens = 16, temperature = 0f, seed = 7)
            engine.load(path)
            val events = engine.generate("prompt", params).toList()

            assertEquals(3, events.size)
            assertEquals(GenerationEvent.Token("Привіт, "), events[0])
            assertEquals(GenerationEvent.Token("світ 🙂"), events[1])
            val completed = events[2] as GenerationEvent.Completed
            assertEquals(StopReason.END_OF_GENERATION, completed.stopReason)
            assertEquals(2, completed.generatedTokens)
            assertTrue(completed.durationMs >= 0L)
        }

    @Test
    fun generateBeforeLoadFails() {
        runBlocking {
            val (engine, _) = engineWithFake()
            assertFailsWith(IllegalStateException::class.java) {
                engine.generate("hello").toList()
            }
        }
    }

    @Test
    fun contextLimitStopReasonIsMapped() =
        withModelFile { path ->
            val (engine, bridge) = engineWithFake()
            bridge.generateBlock = { _, _, _, sink ->
                sink.onToken("x".toByteArray(Charsets.UTF_8))
                NativeGenerationResult(STOP_CONTEXT_LIMIT, 1)
            }
            engine.load(path)
            val events = engine.generate("prompt").toList()
            val completed = events.last() as GenerationEvent.Completed
            assertEquals(StopReason.CONTEXT_LIMIT, completed.stopReason)
            assertEquals(1, completed.generatedTokens)
        }

    @Test
    fun externalCancelProducesCancelledCompletion() =
        withModelFile { path ->
            val (engine, bridge) = engineWithFake()
            val started = CountDownLatch(1)
            bridge.generateBlock = { handle, _, _, sink ->
                bridge.registerHandle(handle)
                started.countDown()
                sink.onToken("a".toByteArray(Charsets.UTF_8))
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
                while (!bridge.isCancelled(handle) && System.nanoTime() < deadline) {
                    Thread.sleep(5)
                }
                NativeGenerationResult(STOP_CANCELLED, 1)
            }
            engine.load(path)
            val result =
                async(Dispatchers.Default) {
                    engine.generate("hello", GenerationParams(maxTokens = 100)).toList()
                }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            while (result.isActive && bridge.cancelCalls.get() == 0) {
                // Wait until the generation is running before requesting cancel.
                Thread.sleep(5)
            }
            engine.cancel()
            val events = result.await()

            assertTrue(bridge.cancelCalls.get() >= 1)
            val completed = events.last() as GenerationEvent.Completed
            assertEquals(StopReason.CANCELLED, completed.stopReason)
            assertEquals(1, completed.generatedTokens)
        }

    @Test
    fun flowCancellationAbortsNativeGenerationAndAllowsUnload() =
        withModelFile { path ->
            val (engine, bridge) = engineWithFake()
            val started = CountDownLatch(1)
            bridge.generateBlock = { handle, _, _, sink ->
                bridge.registerHandle(handle)
                started.countDown()
                sink.onToken("x".toByteArray(Charsets.UTF_8))
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
                while (!bridge.isCancelled(handle) && System.nanoTime() < deadline) {
                    Thread.sleep(5)
                }
                NativeGenerationResult(STOP_CANCELLED, 1)
            }
            engine.load(path)
            val first = engine.generate("hello").first()

            assertTrue(first is GenerationEvent.Token)
            assertTrue(started.await(1, TimeUnit.SECONDS))
            assertTrue(bridge.cancelCalls.get() >= 1)
            engine.unload()
            assertFalse(engine.isLoaded)
            assertEquals(1, bridge.unloadedHandles.size)
        }

    @Test
    fun concurrentGenerationIsRejectedAndStateRecovers() =
        withModelFile { path ->
            val (engine, bridge) = engineWithFake()
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
            bridge.generateBlock = { _, _, _, sink ->
                entered.countDown()
                assertTrue(release.await(5, TimeUnit.SECONDS))
                sink.onToken("ok".toByteArray(Charsets.UTF_8))
                NativeGenerationResult(STOP_MAX_TOKENS, 1)
            }
            engine.load(path)
            val first = async(Dispatchers.Default) { engine.generate("one").toList() }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            assertFailsWith(IllegalStateException::class.java) { engine.generate("two").toList() }
            release.countDown()
            val events = first.await()

            assertEquals(GenerationEvent.Token("ok"), events.first())
            assertEquals(
                StopReason.MAX_TOKENS,
                (events.last() as GenerationEvent.Completed).stopReason,
            )
            assertFalse(engine.generate("three").toList().isEmpty())
        }

    @Test
    fun unloadCancelsAndWaitsForActiveGeneration() =
        withModelFile { path ->
            val (engine, bridge) = engineWithFake()
            val started = CountDownLatch(1)
            bridge.generateBlock = { handle, _, _, _ ->
                bridge.registerHandle(handle)
                started.countDown()
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
                while (!bridge.isCancelled(handle) && System.nanoTime() < deadline) {
                    Thread.sleep(5)
                }
                NativeGenerationResult(STOP_CANCELLED, 0)
            }
            engine.load(path)
            val generation = async(Dispatchers.Default) { engine.generate("slow").toList() }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            engine.unload()
            generation.await()

            assertFalse(engine.isLoaded)
            assertEquals(listOf("generate-start", "generate-end", "unload"), bridge.events.toList())
            assertTrue(bridge.cancelCalls.get() >= 1)
        }

    @Test
    fun generationFailurePropagatesAndResetsState() =
        withModelFile { path ->
            val (engine, bridge) = engineWithFake()
            bridge.generateBlock = { _, _, _, _ -> throw LlmNativeException("boom") }
            engine.load(path)
            val failure = assertFailsWith(LlmException::class.java) { engine.generate("hello").toList() }
            assertEquals("boom", failure.message)

            bridge.generateBlock = { _, _, _, sink ->
                sink.onToken("recovered".toByteArray(Charsets.UTF_8))
                NativeGenerationResult(STOP_END_OF_GENERATION, 1)
            }
            val events = engine.generate("again").toList()
            assertEquals(GenerationEvent.Token("recovered"), events.first())
            engine.unload()
        }

    @Test
    fun loadFailureResetsBusyFlag() =
        withModelFile { path ->
            val (engine, bridge) = engineWithFake()
            bridge.loadFailure = LlmNativeException("cannot load")
            val failure = assertFailsWith(LlmException::class.java) { engine.load(path) }
            assertEquals("cannot load", failure.message)
            assertFalse(engine.isLoaded)

            bridge.loadFailure = null
            engine.load(path)
            assertTrue(engine.isLoaded)
            engine.unload()
        }

    @Test
    fun reloadAfterUnloadUsesFreshHandle() =
        withModelFile { path ->
            val (engine, bridge) = engineWithFake()
            bridge.generateBlock = { _, _, _, sink ->
                sink.onToken("ok".toByteArray(Charsets.UTF_8))
                NativeGenerationResult(STOP_END_OF_GENERATION, 1)
            }
            engine.load(path)
            val first = engine.generate("hi").toList()
            engine.unload()
            engine.load(path)
            val second = engine.generate("hi").toList()

            assertEquals(1, (first.last() as GenerationEvent.Completed).generatedTokens)
            assertEquals(1, (second.last() as GenerationEvent.Completed).generatedTokens)
            assertEquals(listOf(1L), bridge.unloadedHandles)
            engine.unload()
            assertEquals(listOf(1L, 2L), bridge.unloadedHandles)
            assertNotEquals(bridge.unloadedHandles[0], bridge.unloadedHandles[1])
        }

    @Test
    fun trimHeapDelegatesToBridge() {
        val (engine, bridge) = engineWithFake()
        engine.trimHeap()
        assertEquals(1, bridge.trimCalls.get())
        assertEquals("test-version", engine.nativeVersion)
    }

    private companion object {
        const val STOP_END_OF_GENERATION = 0
        const val STOP_MAX_TOKENS = 1
        const val STOP_CANCELLED = 2
        const val STOP_CONTEXT_LIMIT = 3
    }
}
