# BenchmarkMetrics

> 31 nodes · cohesion 0.18

## Key Concepts

- **DownloadRunnerTest** (17 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **DownloadRunner** (14 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **InMemoryDownloadStore** (14 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.engine()** (13 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.spec()** (10 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.find()** (10 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.upsert()** (9 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`pause keeps a paused record and a fresh runner resumes after process death`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`run persists downloading verifying and installed states`()** (7 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`run resumes a part file left by a killed worker`()** (7 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`failure persists the error code and keeps the installed version intact`()** (7 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`superseded paused run does not overwrite a newer queued resume`()** (7 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.targetFile()** (6 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`failure persists insufficient space without touching the network`()** (6 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`failure persists wifi required when wifi-only blocks cellular`()** (6 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **String** (6 connections)
- **Long** (5 connections)
- **.setUp()** (4 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.updateState()** (4 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.updateAttempts()** (4 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.observe()** (4 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.observeAll()** (4 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.updateProgress()** (3 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **DownloadRunnerTest.kt** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **MockWebServer** (2 connections)
- *... and 6 more nodes in this community*

## Relationships

- [Database (`:core:database`)](Database_%28%60-core-database%60%29.md) (5 shared connections)
- [build_guide_embeddings.py](build_guide_embeddings.py.md) (5 shared connections)
- [AndroidCompassSensorSource](AndroidCompassSensorSource.md) (4 shared connections)
- [StozharBottomBar](StozharBottomBar.md) (2 shared connections)
- [PackItemUiModel](PackItemUiModel.md) (2 shared connections)
- [GuideContentBlock](GuideContentBlock.md) (1 shared connections)
- [PoiRepositoryTest](PoiRepositoryTest.md) (1 shared connections)
- [GuideDomainTest](GuideDomainTest.md) (1 shared connections)
- [__init__.py](__init__.py.md) (1 shared connections)
- [OnboardingGateway](OnboardingGateway.md) (1 shared connections)
- [RadioDirectoryViewModel](RadioDirectoryViewModel.md) (1 shared connections)

## Source Files

- `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`

## Audit Trail

- EXTRACTED: 168 (89%)
- INFERRED: 20 (11%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*