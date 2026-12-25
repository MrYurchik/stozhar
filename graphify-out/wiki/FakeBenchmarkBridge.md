# FakeBenchmarkBridge

> 19 nodes · cohesion 0.18

## Key Concepts

- **LlmConfig** (12 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- **FakeBenchmarkBridge** (12 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.runsPromptsRecordsMetricsAndUnloadsModel()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.capturesPromptErrorAndStillUnloadsModel()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.generate()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **BenchmarkRunOptions** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **.createFakeModel()** (5 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **Long** (5 connections)
- **BenchmarkRunnerTest** (4 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **String** (4 connections)
- **.load()** (4 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.configRejectsInvalidValues()** (2 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.version()** (2 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.cancel()** (2 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.resetCancel()** (2 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.unload()** (2 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **File** (1 connections)
- **Int** (1 connections)
- **.trimHeap()** (1 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`

## Relationships

- [LlmEngine](LlmEngine.md) (5 shared connections)
- [JniLlmBridge](JniLlmBridge.md) (4 shared connections)
- [LlmEngineTest](LlmEngineTest.md) (4 shared connections)
- [BenchmarkModels.kt](BenchmarkModels.kt.md) (4 shared connections)
- [AndroidBenchmarkMetricsSampler](AndroidBenchmarkMetricsSampler.md) (4 shared connections)
- [GenerationParams](GenerationParams.md) (3 shared connections)
- [BenchmarkActivity](BenchmarkActivity.md) (2 shared connections)
- [.sampleReport](sampleReport.md) (1 shared connections)

## Source Files

- `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`

## Audit Trail

- EXTRACTED: 75 (86%)
- INFERRED: 12 (14%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*