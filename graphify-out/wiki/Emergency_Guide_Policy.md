# Emergency Guide Policy

> 28 nodes · cohesion 0.13

## Key Concepts

- **BenchmarkRunner** (10 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **.runModel()** (10 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **.runsPromptsRecordsMetricsAndUnloadsModel()** (9 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.runSinglePrompt()** (8 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **.capturesPromptErrorAndStillUnloadsModel()** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **FakeMetricsSampler** (7 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **PromptBenchmarkResult** (6 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkModels.kt`
- **BenchmarkMetricsSampler** (6 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **.summarize()** (6 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **MemorySnapshot** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkModels.kt`
- **ModelBenchmarkSummary** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkModels.kt`
- **BenchmarkRunOptions** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **.createFakeModel()** (5 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **BenchmarkRunner.kt** (4 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **.defaultDisplayName()** (4 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **.nanosToMillis()** (4 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **BenchmarkRunnerTest** (4 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.sampleMemory()** (3 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **.sampleThermal()** (3 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **RunMeta** (3 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **BenchmarkRunnerTest.kt** (3 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **.sampleDevice()** (2 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- **File** (2 connections)
- **.sampleMemory()** (2 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`
- **List** (1 connections)
- *... and 3 more nodes in this community*

## Relationships

- [Development Workflow](Development_Workflow.md) (7 shared connections)
- [SensitiveDataFilter](SensitiveDataFilter.md) (5 shared connections)
- [FtsQueryTest](FtsQueryTest.md) (5 shared connections)
- [RadioFrequencyEntity](RadioFrequencyEntity.md) (3 shared connections)
- [MapScreenContent](MapScreenContent.md) (3 shared connections)
- [Алгоритм дій під час обстрілів](%D0%90%D0%BB%D0%B3%D0%BE%D1%80%D0%B8%D1%82%D0%BC_%D0%B4%D1%96%D0%B9_%D0%BF%D1%96%D0%B4_%D1%87%D0%B0%D1%81_%D0%BE%D0%B1%D1%81%D1%82%D1%80%D1%96%D0%BB%D1%96%D0%B2.md) (2 shared connections)
- [StozharDarkRenderTheme](StozharDarkRenderTheme.md) (2 shared connections)
- [SourceRegistry](SourceRegistry.md) (2 shared connections)

## Source Files

- `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkModels.kt`
- `core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunner.kt`
- `core/llm/src/test/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkRunnerTest.kt`

## Audit Trail

- EXTRACTED: 112 (88%)
- INFERRED: 15 (12%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*