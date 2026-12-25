# build.gradle.kts

> 13 nodes · cohesion 0.19

## Key Concepts

- **UpdateCheckSummary** (11 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/PackUpdateInfo.kt`
- **resolveUpdateCheckResult()** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **.`resolveUpdateCheckResult retries transient failures up to max attempts`()** (4 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckWorkTest.kt`
- **UpdateCheckWorker.kt** (3 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **UpdateCheckWorker** (3 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **.doWork()** (3 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- **.`resolveUpdateCheckResult succeeds without retry when offline or healthy`()** (3 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckWorkTest.kt`
- **CoroutineWorker** (2 connections)
- **.checkForUpdates()** (2 connections) — `feature/packs/src/main/kotlin/ua/stozhar/feature/packs/AndroidPacksGateway.kt`
- **.checkForUpdates()** (2 connections) — `feature/packs/src/main/kotlin/ua/stozhar/feature/packs/PacksModels.kt`
- **Result** (1 connections)
- **Int** (1 connections)
- **ListenableWorker** (1 connections)

## Relationships

- [Shared Domain Contracts](Shared_Domain_Contracts.md) (3 shared connections)
- [AboutScreen](AboutScreen.md) (3 shared connections)
- [StozharDestinationTest](StozharDestinationTest.md) (2 shared connections)
- [GuideContentBlock](GuideContentBlock.md) (1 shared connections)
- [PoiTagMapperTest](PoiTagMapperTest.md) (1 shared connections)
- [SourceCheckException](SourceCheckException.md) (1 shared connections)
- [StozharDatabase](StozharDatabase.md) (1 shared connections)
- [StozharThemeTest](StozharThemeTest.md) (1 shared connections)

## Source Files

- `core/download/src/main/kotlin/ua/stozhar/core/download/PackUpdateInfo.kt`
- `core/download/src/main/kotlin/ua/stozhar/core/download/UpdateCheckWorker.kt`
- `core/download/src/test/kotlin/ua/stozhar/core/download/UpdateCheckWorkTest.kt`
- `feature/packs/src/main/kotlin/ua/stozhar/feature/packs/AndroidPacksGateway.kt`
- `feature/packs/src/main/kotlin/ua/stozhar/feature/packs/PacksModels.kt`

## Audit Trail

- EXTRACTED: 34 (79%)
- INFERRED: 9 (21%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*