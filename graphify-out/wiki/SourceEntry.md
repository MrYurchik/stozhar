# SourceEntry

<<<<<<< HEAD
> 10 nodes · cohesion 0.40

## Key Concepts

- **.enqueue()** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **DownloadWork** (6 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **String** (6 connections)
- **.request()** (5 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **.cancel()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **.uniqueWorkName()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`
- **Boolean** (2 connections)
- **Context** (2 connections)
- **ExistingWorkPolicy** (1 connections)
- **OneTimeWorkRequest** (1 connections)

## Relationships

- [ZimArchive](ZimArchive.md) (2 shared connections)

## Source Files

- `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadWorker.kt`

## Audit Trail

- EXTRACTED: 38 (100%)
- INFERRED: 0 (0%)
=======
> 49 nodes · cohesion 0.09

## Key Concepts

- **DataSource** (16 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- **SourceRegistry** (13 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- **SourceEntryFactory** (11 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.httpFileEntry()** (10 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.kiwixEntry()** (10 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.toEntry()** (10 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.overpassEntry()** (9 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **PackType** (8 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/DataPack.kt`
- **UpdateSignal** (8 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- **.huggingFaceEntry()** (8 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **SourceRegistryException** (8 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- **.bundledEntry()** (7 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.requireText()** (7 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **load()** (7 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- **SourceDto** (7 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistryParser.kt`
- **.requireHttpUrl()** (6 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.parse()** (6 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistryParser.kt`
- **.requireUnique()** (6 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistryParser.kt`
- **DataSourceTest** (5 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- **String** (5 connections)
- **SourceRegistryParser** (5 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistryParser.kt`
- **.decode()** (5 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistryParser.kt`
- **.optionalText()** (4 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **SourceRegistry.kt** (4 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- **parse()** (4 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- *... and 24 more nodes in this community*

## Relationships

- [Community 32](Community_32.md) (13 shared connections)
- [BenchmarkModels.kt](BenchmarkModels.kt.md) (2 shared connections)
- [.fetchRange](fetchRange.md) (2 shared connections)
- [PackVersion](PackVersion.md) (1 shared connections)
- [HuggingFaceAdapterTest](HuggingFaceAdapterTest.md) (1 shared connections)
- [KiwixCatalogAdapterTest](KiwixCatalogAdapterTest.md) (1 shared connections)
- [OverpassAdapterTest](OverpassAdapterTest.md) (1 shared connections)
- [DownloadRecord](DownloadRecord.md) (1 shared connections)
- [PackUpdateInfo](PackUpdateInfo.md) (1 shared connections)
- [LlmModels.kt](LlmModels.kt.md) (1 shared connections)

## Source Files

- `core/model/src/main/kotlin/ua/stozhar/core/model/DataPack.kt`
- `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistryParser.kt`

## Audit Trail

- EXTRACTED: 211 (87%)
- INFERRED: 32 (13%)
>>>>>>> origin/main
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*