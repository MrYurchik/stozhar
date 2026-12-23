# LlmEngine

> 43 nodes · cohesion 0.10

## Key Concepts

- **LlmEngine** (24 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **GenerationParams** (19 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- **LlmEngineInstrumentedTest** (12 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.generate()** (12 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **.requireModel()** (8 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **LlmModels.kt** (8 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- **.twentyLoadUnloadCyclesDoNotLeak()** (6 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **Generation** (6 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **.chunkedPromptAndContextLimit()** (5 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.readProcValueKb()** (5 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.cancelGeneration()** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **.load()** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **.stopReasonFor()** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **LlmException** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- **String** (4 connections)
- **.cancelStopsActiveGeneration()** (4 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.copyModelThroughShell()** (4 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.generatesTextFromPrompt()** (4 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.readPssKb()** (4 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.readRssKb()** (4 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.ukrainianPromptStreamsValidUtf8()** (4 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.releaseLoadedHandle()** (4 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **GenerationEvent** (4 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- **Long** (3 connections)
- **.isCancelled()** (3 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- *... and 18 more nodes in this community*

## Relationships

- [LlmEngineTest](LlmEngineTest.md) (10 shared connections)
- [BenchmarkReportFormatter](BenchmarkReportFormatter.md) (6 shared connections)
- [SourceEntry](SourceEntry.md) (1 shared connections)

## Source Files

- `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`

## Audit Trail

- EXTRACTED: 172 (85%)
- INFERRED: 30 (15%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*