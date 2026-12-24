# FakeBenchmarkBridge

> 13 nodes · cohesion 0.23

## Key Concepts

- **LlmConfig** (12 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- **FakeBenchmarkBridge** (12 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.generate()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **Long** (5 connections)
- **String** (4 connections)
- **.load()** (4 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.configRejectsInvalidValues()** (2 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.version()** (2 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.cancel()** (2 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.resetCancel()** (2 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.unload()** (2 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **Int** (1 connections)
- **.trimHeap()** (1 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`

## Relationships

- [BenchmarkRunner](BenchmarkRunner.md) (5 shared connections)
- [JniLlmBridge](JniLlmBridge.md) (4 shared connections)
- [LlmEngineTest](LlmEngineTest.md) (4 shared connections)
- [LlmEngine](LlmEngine.md) (3 shared connections)
- [GenerationParams](GenerationParams.md) (2 shared connections)
- [BenchmarkActivity](BenchmarkActivity.md) (1 shared connections)
- [BenchmarkModels.kt](BenchmarkModels.kt.md) (1 shared connections)

## Source Files

- `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`

## Audit Trail

- EXTRACTED: 53 (95%)
- INFERRED: 3 (5%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*