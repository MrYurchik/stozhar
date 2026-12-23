# NativeGenerationResult

> God node · 15 connections · `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`

**Community:** [LlmEngineTest](LlmEngineTest.md)

## Connections by Relation

### calls
- .generate() `INFERRED`
- .externalCancelProducesCancelledCompletion() `EXTRACTED`
- .beginGenerationClearsStaleCancelFlag() `EXTRACTED`
- .flowCancellationAbortsNativeGenerationAndAllowsUnload() `EXTRACTED`
- .generationFailurePropagatesAndResetsState() `EXTRACTED`
- .unloadCancelsAndWaitsForActiveGeneration() `EXTRACTED`
- .concurrentGenerationIsRejectedAndStateRecovers() `EXTRACTED`
- .generateStreamsTokensAndCompletes() `EXTRACTED`
- .reloadAfterUnloadUsesFreshHandle() `EXTRACTED`
- .contextLimitStopReasonIsMapped() `EXTRACTED`

### contains
- LlmNativeBridge.kt `EXTRACTED`

### references
- [FakeNativeBridge](FakeNativeBridge.md) `EXTRACTED`
- .generate() `EXTRACTED`
- .generate() `EXTRACTED`
- .generate() `EXTRACTED`

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*