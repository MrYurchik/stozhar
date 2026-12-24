# .spec

> 13 nodes · cohesion 0.28

## Key Concepts

- **.runDownload()** (11 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **.finish()** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **DownloadWorker** (6 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **WorkerListener** (6 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **.trySetForeground()** (5 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **.onProgress()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **.onState()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **DownloadWorker.kt** (3 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **.doWork()** (3 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **Long** (3 connections)
- **Result** (3 connections)
- **ForegroundInfo** (1 connections)
- **CoroutineWorker** (1 connections)

## Relationships

- [DownloadStore](DownloadStore.md) (4 shared connections)
- [PauseControl](PauseControl.md) (3 shared connections)
- [DownloadResumeInstrumentedTest](DownloadResumeInstrumentedTest.md) (2 shared connections)
- [DownloadDao](DownloadDao.md) (2 shared connections)
- [DownloadRunnerTest](DownloadRunnerTest.md) (1 shared connections)
- [DownloadNotifications](DownloadNotifications.md) (1 shared connections)

## Source Files

- `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`

## Audit Trail

- EXTRACTED: 55 (96%)
- INFERRED: 2 (4%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*