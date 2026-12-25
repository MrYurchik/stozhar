# LlmEngineTest

> 44 nodes · cohesion 0.18

## Key Concepts

- **LlmEngineTest** (28 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **FakeNativeBridge** (25 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.load()** (24 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.generate()** (20 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.engineWithFake()** (20 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.withModelFile()** (20 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **NativeGenerationResult** (17 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.assertFailsWith()** (13 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.unload()** (12 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.externalCancelProducesCancelledCompletion()** (10 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.cancelBeforeNativeGenerateStartsIsNotLost()** (10 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.applyPowerSaveCancelsActiveGenerationAndUnloads()** (10 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.isCancelled()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.beginGenerationClearsStaleCancelFlag()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.flowCancellationAbortsNativeGenerationAndAllowsUnload()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.unloadCancelsAndWaitsForActiveGeneration()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.generationFailurePropagatesAndResetsState()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **Long** (8 connections)
- **.generateIsRejectedWhileBatterySaverIsOn()** (8 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.loadAndUnloadTrackNativeHandle()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.generateStreamsTokensAndCompletes()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.concurrentGenerationIsRejectedAndStateRecovers()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.loadFailureResetsBusyFlag()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.reloadAfterUnloadUsesFreshHandle()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.applyPowerSaveUnloadsResidentModelImmediately()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- *... and 19 more nodes in this community*

## Relationships

- [LlmEngine](LlmEngine.md) (10 shared connections)
- [JniLlmBridge](JniLlmBridge.md) (6 shared connections)
- [GenerationParams](GenerationParams.md) (5 shared connections)
- [FakeBenchmarkBridge](FakeBenchmarkBridge.md) (4 shared connections)
- [.cancelBeforeNativeGenerateStartsIsNotLost](cancelBeforeNativeGenerateStartsIsNotLost.md) (4 shared connections)
- [LlmPowerSaveController](LlmPowerSaveController.md) (3 shared connections)

## Source Files

- `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`

## Audit Trail

- EXTRACTED: 374 (98%)
- INFERRED: 6 (2%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*