# SourceEntry

> 43 nodes · cohesion 0.11

## Key Concepts

- **SourceEntry** (18 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntry.kt`
- **DataSource** (16 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- **OverpassEntry** (11 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntry.kt`
- **SourceEntryFactory** (11 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.httpFileEntry()** (10 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.kiwixEntry()** (10 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.toEntry()** (10 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **KiwixEntry** (9 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntry.kt`
- **.overpassEntry()** (9 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **PackType** (8 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/DataPack.kt`
- **UpdateSignal** (8 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- **BundledEntry** (8 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntry.kt`
- **.huggingFaceEntry()** (8 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.bundledEntry()** (7 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.requireText()** (7 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **SourceDto** (7 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistryParser.kt`
- **SourceEntry.kt** (6 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntry.kt`
- **.requireHttpUrl()** (6 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **DataSourceTest** (5 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- **.bundledEntry()** (5 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/SourceAdaptersTest.kt`
- **.`keeps entry invariants when constructed directly`()** (5 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/SourceRegistryTest.kt`
- **Long** (4 connections)
- **String** (4 connections)
- **.optionalText()** (4 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.byPackType()** (4 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- *... and 18 more nodes in this community*

## Relationships

- [SourceCheckException](SourceCheckException.md) (13 shared connections)
- [SourceRegistry](SourceRegistry.md) (8 shared connections)
- [HuggingFaceAdapterTest](HuggingFaceAdapterTest.md) (4 shared connections)
- [HttpFileSourceAdapterTest](HttpFileSourceAdapterTest.md) (2 shared connections)
- [KiwixCatalogAdapterTest](KiwixCatalogAdapterTest.md) (2 shared connections)
- [OverpassAdapterTest](OverpassAdapterTest.md) (2 shared connections)
- [KiwixCatalogAdapter](KiwixCatalogAdapter.md) (2 shared connections)
- [PackVersion](PackVersion.md) (1 shared connections)
- [SourceRegistryTest](SourceRegistryTest.md) (1 shared connections)

## Source Files

- `core/model/src/main/kotlin/ua/stozhar/core/model/DataPack.kt`
- `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntry.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistryParser.kt`
- `core/sources/src/test/kotlin/ua/stozhar/core/sources/SourceAdaptersTest.kt`
- `core/sources/src/test/kotlin/ua/stozhar/core/sources/SourceRegistryTest.kt`

## Audit Trail

- EXTRACTED: 207 (87%)
- INFERRED: 32 (13%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*