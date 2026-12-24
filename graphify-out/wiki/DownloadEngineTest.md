# DownloadEngineTest

> 63 nodes · cohesion 0.12

## Key Concepts

- **DownloadEngineTest** (39 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.engine()** (29 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **RecordingObserver** (28 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.spec()** (27 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.policy()** (26 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.targetFile()** (20 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.partFile()** (16 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.ok()** (14 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **RetryPolicy** (10 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/RetryPolicy.kt`
- **.partial()** (10 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`pauses mid-transfer keeps the part file and resumes in a new engine instance`()** (10 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`cancellation keeps the part file so the next run resumes`()** (9 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`rejects a corrupt zip when no checksum is available`()** (9 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.retryPolicy()** (9 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`checksum mismatch keeps the old version intact when attempts are exhausted`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`counts existing part bytes against the free space requirement`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`downloads verifies and atomically installs a fresh file`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`installs a zip payload with size and open check when no checksum is published`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`oversized part file is discarded before downloading`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`rejects a response whose announced size differs from the expected version size`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`restarts cleanly when the server ignores the range and answers 200`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`restarts from zero when the server rejects the range with 416`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`resumes from an existing part file after a process kill`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`retries with a fresh download after a checksum mismatch`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- **.`truncated response keeps the old version intact and keeps the partial part for resume`()** (8 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- *... and 38 more nodes in this community*

## Relationships

- [PauseControl](PauseControl.md) (3 shared connections)
- [DownloadSpec](DownloadSpec.md) (3 shared connections)
- [TransferSession](TransferSession.md) (3 shared connections)
- [DownloadRecord](DownloadRecord.md) (1 shared connections)
- [DownloadRunnerTest](DownloadRunnerTest.md) (1 shared connections)
- [FileVerifier.kt](FileVerifier.kt.md) (1 shared connections)
<<<<<<< HEAD
- [DownloadNotifications](DownloadNotifications.md) (1 shared connections)
=======
- [PackState](PackState.md) (1 shared connections)
>>>>>>> origin/main
- [DownloadStore](DownloadStore.md) (1 shared connections)

## Source Files

- `core/download/src/main/kotlin/ua/stozhar/core/download/RetryPolicy.kt`
- `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`
- `core/download/src/test/kotlin/ua/stozhar/core/download/PolicyTest.kt`

## Audit Trail

- EXTRACTED: 457 (98%)
- INFERRED: 9 (2%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*