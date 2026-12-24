# DownloadRunnerTest

> 18 nodes · cohesion 0.36

## Key Concepts

- **DownloadRunnerTest** (17 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **DownloadRunner** (14 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **.engine()** (13 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.spec()** (10 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.find()** (10 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.upsert()** (9 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`pause keeps a paused record and a fresh runner resumes after process death`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`failure persists the error code and keeps the installed version intact`()** (7 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`run persists downloading verifying and installed states`()** (7 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`run resumes a part file left by a killed worker`()** (7 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`superseded paused run does not overwrite a newer queued resume`()** (7 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`failure persists insufficient space without touching the network`()** (6 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.`failure persists wifi required when wifi-only blocks cellular`()** (6 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.targetFile()** (6 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **.setUp()** (4 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`
- **File** (2 connections)
- **MockWebServer** (2 connections)
- **.tearDown()** (1 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`

## Relationships

- [executeSearch](executeSearch.md) (8 shared connections)
- [FakeArchiveHandle](FakeArchiveHandle.md) (5 shared connections)
- [DownloadSpec](DownloadSpec.md) (3 shared connections)
- [PauseControl](PauseControl.md) (3 shared connections)
- [DownloadStore](DownloadStore.md) (2 shared connections)
- [DownloadRecord](DownloadRecord.md) (1 shared connections)
<<<<<<< HEAD
- [ZimArchive](ZimArchive.md) (1 shared connections)
=======
- [.runDownload](runDownload.md) (1 shared connections)
>>>>>>> origin/main
- [TransferSession](TransferSession.md) (1 shared connections)
- [FileVerifier.kt](FileVerifier.kt.md) (1 shared connections)
- [DownloadEngineTest](DownloadEngineTest.md) (1 shared connections)

## Source Files

- `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadRunnerTest.kt`

## Audit Trail

- EXTRACTED: 116 (85%)
- INFERRED: 20 (15%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*