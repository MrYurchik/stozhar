# CompassScreen.kt

> 41 nodes · cohesion 0.18

## Key Concepts

- **LlmEngineTest** (22 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **FakeNativeBridge** (20 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.engineWithFake()** (19 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.load()** (18 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.generate()** (18 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **NativeGenerationResult** (16 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.withModelFile()** (14 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.unload()** (11 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.externalCancelProducesCancelledCompletion()** (10 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.cancelBeforeNativeGenerateStartsIsNotLost()** (10 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.assertFailsWith()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.beginGenerationClearsStaleCancelFlag()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.flowCancellationAbortsNativeGenerationAndAllowsUnload()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.unloadCancelsAndWaitsForActiveGeneration()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.generationFailurePropagatesAndResetsState()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **Long** (8 connections)
- **.isCancelled()** (8 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.loadAndUnloadTrackNativeHandle()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.generateStreamsTokensAndCompletes()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.concurrentGenerationIsRejectedAndStateRecovers()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.loadFailureResetsBusyFlag()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.reloadAfterUnloadUsesFreshHandle()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.cancel()** (6 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.contextLimitStopReasonIsMapped()** (6 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.cancelWaitsForInFlightUnloadAndSkipsFreedHandle()** (6 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- *... and 16 more nodes in this community*

## Relationships

- [ZimArchive](ZimArchive.md) (6 shared connections)
- [create](create.md) (5 shared connections)
- [StozharDarkRenderTheme](StozharDarkRenderTheme.md) (5 shared connections)
- [FtsQueryTest](FtsQueryTest.md) (4 shared connections)
- [formatAppVersion](formatAppVersion.md) (1 shared connections)
- [Загальні правила мінної безпеки](%D0%97%D0%B0%D0%B3%D0%B0%D0%BB%D1%8C%D0%BD%D1%96_%D0%BF%D1%80%D0%B0%D0%B2%D0%B8%D0%BB%D0%B0_%D0%BC%D1%96%D0%BD%D0%BD%D0%BE%D1%97_%D0%B1%D0%B5%D0%B7%D0%BF%D0%B5%D0%BA%D0%B8.md) (1 shared connections)

## Source Files

- `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`

## Audit Trail

- EXTRACTED: 311 (99%)
- INFERRED: 3 (1%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*