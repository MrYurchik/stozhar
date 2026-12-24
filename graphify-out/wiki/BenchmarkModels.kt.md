<<<<<<<< HEAD:graphify-out/wiki/AndroidBenchmarkMetricsSampler.md
# AndroidBenchmarkMetricsSampler
========
# BenchmarkModels.kt
>>>>>>>> origin/main:graphify-out/wiki/BenchmarkModels.kt.md

> 20 nodes · cohesion 0.17

## Key Concepts

- **HttpFileSourceAdapterTest** (18 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.entry()** (18 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.`sends if-modified-since for the last-modified signal`()** (3 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.`sends if-none-match and returns the installed version on 304`()** (3 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.`fails over to a mirror when the primary url fails`()** (2 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.`falls back to a range GET when HEAD is not allowed`()** (2 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.`falls back to last-modified when etag is absent`()** (2 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.`ignores malformed last-modified dates`()** (2 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.`normalizes weak etags when the update signal is etag`()** (2 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.`rejects 304 when no installed version is supplied`()** (2 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.`reports missing validators as a source check failure`()** (2 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.`returns etag version published date and size from HEAD`()** (2 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.setUp()** (2 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.`throws when every url fails`()** (2 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.`uses last-modified token when the update signal requires it`()** (2 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **MockWebServer** (2 connections)
- **HttpFileSourceAdapterTest.kt** (1 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **.tearDown()** (1 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`
- **List** (1 connections)
- **String** (1 connections)

## Relationships

- [.fetchRange](fetchRange.md) (2 shared connections)
- [SourceEntry](SourceEntry.md) (2 shared connections)
- [PackVersion](PackVersion.md) (2 shared connections)

## Source Files

- `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`

## Audit Trail

- EXTRACTED: 67 (96%)
- INFERRED: 3 (4%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*