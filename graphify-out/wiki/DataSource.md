# DataSource

> 25 nodes · cohesion 0.21

## Key Concepts

- **DataSource** (16 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- **SourceEntryFactory** (11 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.httpFileEntry()** (10 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.kiwixEntry()** (10 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.toEntry()** (10 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.overpassEntry()** (9 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **PackType** (8 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/DataPack.kt`
- **UpdateSignal** (8 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- **.huggingFaceEntry()** (8 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.bundledEntry()** (7 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.requireText()** (7 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **SourceDto** (7 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistryParser.kt`
- **.requireHttpUrl()** (6 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **DataSourceTest** (5 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- **.optionalText()** (4 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **DataSource.kt** (3 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- **String** (3 connections)
- **.typeFieldsAbsent()** (3 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **.`accepts remote sources with URL and metadata`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- **.`allows bundled source without URL`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- **.`rejects blank id and missing remote URL`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- **DataSourceTest.kt** (1 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- **.`covers all source types and update signals`()** (1 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- **SourceEntryFactory.kt** (1 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- **Boolean** (1 connections)

## Relationships

- [SourceEntry](SourceEntry.md) (7 shared connections)
- [SourceCheckException](SourceCheckException.md) (6 shared connections)
- [HttpFileSourceAdapterTest](HttpFileSourceAdapterTest.md) (2 shared connections)
- [HuggingFaceAdapterTest](HuggingFaceAdapterTest.md) (2 shared connections)
- [PackVersion](PackVersion.md) (1 shared connections)
- [KiwixCatalogAdapterTest](KiwixCatalogAdapterTest.md) (1 shared connections)
- [OverpassAdapterTest](OverpassAdapterTest.md) (1 shared connections)
- [.bundledEntry](bundledEntry.md) (1 shared connections)

## Source Files

- `core/model/src/main/kotlin/ua/stozhar/core/model/DataPack.kt`
- `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntryFactory.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistryParser.kt`

## Audit Trail

- EXTRACTED: 122 (84%)
- INFERRED: 23 (16%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*