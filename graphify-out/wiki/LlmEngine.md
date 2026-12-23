# LlmEngine

> 43 nodes · cohesion 0.10

## Key Concepts

- **LlmEngine** (22 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **GenerationParams** (14 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- **LlmEngineInstrumentedTest** (12 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.generate()** (12 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **.requireModel()** (8 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **LlmModels.kt** (8 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- **.twentyLoadUnloadCyclesDoNotLeak()** (6 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **Generation** (6 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **.chunkedPromptAndContextLimit()** (5 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.readProcValueKb()** (5 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.load()** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **.cancelGeneration()** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **.stopReasonFor()** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **LlmException** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- **String** (4 connections)
- **.copyModelThroughShell()** (4 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.generatesTextFromPrompt()** (4 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.ukrainianPromptStreamsValidUtf8()** (4 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.cancelStopsActiveGeneration()** (4 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.readPssKb()** (4 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.readRssKb()** (4 connections) — `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- **.releaseLoadedHandle()** (4 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- **GenerationEvent** (4 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- **Long** (3 connections)
- **Boolean** (3 connections)
- *... and 18 more nodes in this community*

## Relationships

- [LlmEngineTest](LlmEngineTest.md) (13 shared connections)
- [JniLlmBridge](JniLlmBridge.md) (3 shared connections)
- [DataSource](DataSource.md) (1 shared connections)

## Source Files

- `core/llm/src/androidTest/kotlin/ua/stozhar/core/llm/LlmEngineInstrumentedTest.kt`
- `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmEngine.kt`
- `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`

## Audit Trail

- EXTRACTED: 168 (86%)
- INFERRED: 27 (14%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*