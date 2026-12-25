# UpdateCheckFormatterAndPolicyTest

> 37 nodes · cohesion 0.07

## Key Concepts

- **UpdateCheckFormatterAndPolicyTest** (9 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **UpdateCheckPolicy** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/PackUpdateInfo.kt`
- **UpdateCheckWork** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **resolveUpdateCheckResult()** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **UpdateCheckWorkTest** (6 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckWorkTest.kt`
- **.periodicRequest()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **.manualRequest()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **.schedulePeriodic()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **.enqueueManual()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **.`resolveUpdateCheckResult retries transient failures up to max attempts`()** (4 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckWorkTest.kt`
- **UpdateCheckWorker.kt** (3 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **UpdateCheckWorker** (3 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **.doWork()** (3 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **Context** (3 connections)
- **.`resolveUpdateCheckResult succeeds without retry when offline or healthy`()** (3 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckWorkTest.kt`
- **CoroutineWorker** (2 connections)
- **Boolean** (2 connections)
- **.cancelPeriodic()** (2 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **.`default policy disables auto download and checks daily on wifi`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **.`policy rejects zero or negative interval`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **.`toDownloadSpec returns null when required fields are missing`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **.`formatMetaParts handles date, size, both and neither`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **.`periodicRequest uses unmetered wifi constraint and policy input data`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckWorkTest.kt`
- **.`periodicRequest respects wifiOnly false and includeUninstalled true`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckWorkTest.kt`
- **Result** (1 connections)
- *... and 12 more nodes in this community*

## Relationships

- [FakePacksGateway](FakePacksGateway.md) (3 shared connections)
- [PackUpdateInfo](PackUpdateInfo.md) (3 shared connections)
- [.runDownload](runDownload.md) (1 shared connections)
- [PackUpdateInfo.kt](PackUpdateInfo.kt.md) (1 shared connections)

## Source Files

- `core/download/src/main/kotlin/ua/stozhar/core/download/PackUpdateInfo.kt`
- `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckWorkTest.kt`

## Audit Trail

- EXTRACTED: 85 (83%)
- INFERRED: 17 (17%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*