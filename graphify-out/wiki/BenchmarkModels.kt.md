# BenchmarkModels.kt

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

- [.runsPromptsRecordsMetricsAndUnloadsModel](runsPromptsRecordsMetricsAndUnloadsModel.md) (7 shared connections)
- [.sampleReport](sampleReport.md) (5 shared connections)
- [LlmConfig](LlmConfig.md) (5 shared connections)
- [BenchmarkReportFormatter](BenchmarkReportFormatter.md) (3 shared connections)
- [BenchmarkActivity](BenchmarkActivity.md) (3 shared connections)
- [AndroidBenchmarkMetricsSampler](AndroidBenchmarkMetricsSampler.md) (2 shared connections)
- [GenerationParams](GenerationParams.md) (2 shared connections)
- [LlmEngine](LlmEngine.md) (2 shared connections)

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