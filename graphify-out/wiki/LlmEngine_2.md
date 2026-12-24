# LlmEngine

> God node · 24 connections · `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`

**Community:** [LlmEngine](LlmEngine.md)

## Connections by Relation

### calls
- .cancelBeforeNativeGenerateStartsIsNotLost() `EXTRACTED`
- .runsPromptsRecordsMetricsAndUnloadsModel() `INFERRED`
- .capturesPromptErrorAndStillUnloadsModel() `INFERRED`
- .twentyLoadUnloadCyclesDoNotLeak() `INFERRED`
- .chunkedPromptAndContextLimit() `INFERRED`
- .generatesTextFromPrompt() `INFERRED`
- .ukrainianPromptStreamsValidUtf8() `INFERRED`
- .cancelStopsActiveGeneration() `INFERRED`

### contains
- LlmEngine.kt `EXTRACTED`

### method
- .generate() `EXTRACTED`
- .cancelGeneration() `EXTRACTED`
- .load() `EXTRACTED`
- .stopReasonFor() `EXTRACTED`
- .releaseLoadedHandle() `EXTRACTED`
- .beginGeneration() `EXTRACTED`
- .unload() `EXTRACTED`
- .cancel() `EXTRACTED`
- .endGeneration() `EXTRACTED`
- .trimHeap() `EXTRACTED`

### references
- .engineWithFake() `EXTRACTED`
- Generation `EXTRACTED`
- Boolean `EXTRACTED`
- [String](String.md) `EXTRACTED`
- Long `EXTRACTED`

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*