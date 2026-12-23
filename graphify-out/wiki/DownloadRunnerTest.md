# DownloadRunnerTest

> 70 nodes · cohesion 0.07

## Key Concepts

- **DownloadRunnerTest** (17 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **DownloadRunner** (14 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **.engine()** (13 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.persistOutcome()** (12 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **InMemoryDownloadStore** (12 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.run()** (11 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **.runDownload()** (11 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **.spec()** (10 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.find()** (10 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.upsert()** (9 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`pause keeps a paused record and a fresh runner resumes after process death`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **DownloadRunner.kt** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **DownloadRunOutcome** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **.enqueue()** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **.finish()** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **.`failure persists the error code and keeps the installed version intact`()** (7 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`run persists downloading verifying and installed states`()** (7 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`run resumes a part file left by a killed worker`()** (7 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`superseded paused run does not overwrite a newer queued resume`()** (7 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **DownloadRunListener** (6 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **DownloadWork** (6 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **DownloadWorker** (6 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **String** (6 connections)
- **WorkerListener** (6 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **.`failure persists insufficient space without touching the network`()** (6 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- *... and 45 more nodes in this community*

## Relationships

- [DownloadRecord](DownloadRecord.md) (12 shared connections)
- [PauseControl](PauseControl.md) (7 shared connections)
- [DownloadSpec](DownloadSpec.md) (4 shared connections)
- [PackState](PackState.md) (3 shared connections)
- [TransferSession](TransferSession.md) (3 shared connections)
- [FileVerifier.kt](FileVerifier.kt.md) (1 shared connections)
- [DownloadEngineTest](DownloadEngineTest.md) (1 shared connections)
- [DownloadStore](DownloadStore.md) (1 shared connections)

## Source Files

- `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`

## Audit Trail

- EXTRACTED: 337 (94%)
- INFERRED: 23 (6%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*