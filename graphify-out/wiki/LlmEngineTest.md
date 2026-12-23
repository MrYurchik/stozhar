# LlmEngineTest

> 45 nodes · cohesion 0.15

## Key Concepts

- **LlmEngineTest** (22 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **FakeNativeBridge** (20 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.engineWithFake()** (19 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.generate()** (18 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.load()** (18 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **NativeGenerationResult** (16 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.withModelFile()** (14 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.unload()** (11 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.cancelBeforeNativeGenerateStartsIsNotLost()** (10 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.externalCancelProducesCancelledCompletion()** (10 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.assertFailsWith()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.beginGenerationClearsStaleCancelFlag()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.flowCancellationAbortsNativeGenerationAndAllowsUnload()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.generationFailurePropagatesAndResetsState()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.unloadCancelsAndWaitsForActiveGeneration()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.isCancelled()** (8 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **Long** (8 connections)
- **.concurrentGenerationIsRejectedAndStateRecovers()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.generateStreamsTokensAndCompletes()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.loadAndUnloadTrackNativeHandle()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.loadFailureResetsBusyFlag()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.reloadAfterUnloadUsesFreshHandle()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.cancel()** (6 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.cancelWaitsForInFlightUnloadAndSkipsFreedHandle()** (6 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.contextLimitStopReasonIsMapped()** (6 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- *... and 20 more nodes in this community*

## Relationships

- [LlmEngine](LlmEngine.md) (10 shared connections)
- [BenchmarkReportFormatter](BenchmarkReportFormatter.md) (9 shared connections)

## Source Files

- `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`

## Audit Trail

- EXTRACTED: 317 (98%)
- INFERRED: 6 (2%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*