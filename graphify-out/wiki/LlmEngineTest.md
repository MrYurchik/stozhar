# LlmEngineTest

> 36 nodes · cohesion 0.20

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
- *... and 11 more nodes in this community*

## Relationships

- [Community 37](Community_37.md) (6 shared connections)
- [Community 126](Community_126.md) (5 shared connections)
- [MapScreenContent](MapScreenContent.md) (5 shared connections)
- [.cancelBeforeNativeGenerateStartsIsNotLost](cancelBeforeNativeGenerateStartsIsNotLost.md) (4 shared connections)
- [LlmEngine](LlmEngine.md) (3 shared connections)

## Source Files

- `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`

## Audit Trail

- EXTRACTED: 298 (99%)
- INFERRED: 3 (1%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*