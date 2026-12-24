# DataSource

> 48 nodes · cohesion 0.09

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
- *... and 23 more nodes in this community*

## Relationships

- [GuideFts5Schema](GuideFts5Schema.md) (13 shared connections)
- [AndroidBenchmarkMetricsSampler](AndroidBenchmarkMetricsSampler.md) (2 shared connections)
- [SourceCheckException](SourceCheckException.md) (2 shared connections)
- [PackVersion](PackVersion.md) (1 shared connections)
- [HuggingFaceAdapterTest](HuggingFaceAdapterTest.md) (1 shared connections)
- [KiwixCatalogAdapterTest](KiwixCatalogAdapterTest.md) (1 shared connections)
- [OverpassAdapterTest](OverpassAdapterTest.md) (1 shared connections)
- [RoomDownloadStore](RoomDownloadStore.md) (1 shared connections)
- [PackUpdateInfo](PackUpdateInfo.md) (1 shared connections)
- [MapsforgeMapEngine](MapsforgeMapEngine.md) (1 shared connections)

## Source Files

- `core/model/src/main/kotlin/ua/stozhar/core/model/DataPack.kt`
- `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistryParser.kt`

## Audit Trail

- EXTRACTED: 210 (87%)
- INFERRED: 32 (13%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*