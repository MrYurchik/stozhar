# resolveUpdateCheckResult

> 27 nodes · cohesion 0.10

## Key Concepts

- **UpdateCheckFormatterAndPolicyTest** (9 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **UpdateCheckPolicy** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/PackUpdateInfo.kt`
- **UpdateCheckWork** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **UpdateCheckWorkTest** (6 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckWorkTest.kt`
- **.periodicRequest()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **.manualRequest()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **.schedulePeriodic()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **.enqueueManual()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **Context** (3 connections)
- **Boolean** (2 connections)
- **.cancelPeriodic()** (2 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **.`default policy disables auto download and checks daily on wifi`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **.`policy rejects zero or negative interval`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **.`toDownloadSpec returns null when required fields are missing`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **.`formatMetaParts handles date, size, both and neither`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **.`periodicRequest uses unmetered wifi constraint and policy input data`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckWorkTest.kt`
- **.`periodicRequest respects wifiOnly false and includeUninstalled true`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckWorkTest.kt`
- **String** (1 connections)
- **PeriodicWorkRequest** (1 connections)
- **OneTimeWorkRequest** (1 connections)
- **UpdateCheckFormatterAndPolicyTest.kt** (1 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **.`formatDate uses dd MM yyyy in the requested zone`()** (1 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **.`formatSizeBytes scales across units`()** (1 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **.`toDownloadSpec validates HTTP If-Range validators`()** (1 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- **.`statusStringResId maps every status to its Ukrainian string resource`()** (1 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- *... and 2 more nodes in this community*

## Relationships

- [Stozhar LLM Wiki — Index](Stozhar_LLM_Wiki_%E2%80%94_Index.md) (3 shared connections)
- [PackUpdateInfo](PackUpdateInfo.md) (2 shared connections)
- [UpdateCheckFormatterAndPolicyTest](UpdateCheckFormatterAndPolicyTest.md) (1 shared connections)

## Source Files

- `core/download/src/main/kotlin/ua/stozhar/core/download/PackUpdateInfo.kt`
- `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckFormatterAndPolicyTest.kt`
- `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckWorkTest.kt`

## Audit Trail

- EXTRACTED: 64 (86%)
- INFERRED: 10 (14%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*