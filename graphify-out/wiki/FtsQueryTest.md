# FtsQueryTest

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

- [Emergency Guide Policy](Emergency_Guide_Policy.md) (5 shared connections)
- [ZimArchive](ZimArchive.md) (4 shared connections)
- [CompassScreen.kt](CompassScreen.kt.md) (4 shared connections)
- [SourceRegistry](SourceRegistry.md) (3 shared connections)
- [StozharDarkRenderTheme](StozharDarkRenderTheme.md) (2 shared connections)
- [MapScreenContent](MapScreenContent.md) (1 shared connections)
- [SensitiveDataFilter](SensitiveDataFilter.md) (1 shared connections)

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