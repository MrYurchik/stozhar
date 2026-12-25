# Database (`:core:database`)

> 16 nodes · cohesion 0.27

## Key Concepts

- **.run()** (18 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **.persistOutcome()** (12 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **DownloadRunner.kt** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **DownloadRunOutcome** (7 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **DownloadRunListener** (6 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **.onState()** (5 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **Paused** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **StateUpdate** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **.persistState()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **.persistProgress()** (4 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **Installed** (3 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **Failed** (3 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **.onProgress()** (3 connections) — `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`
- **Boolean** (3 connections)
- **Long** (2 connections)
- **String** (1 connections)

## Relationships

- [BenchmarkMetrics](BenchmarkMetrics.md) (5 shared connections)
- [build_guide_embeddings.py](build_guide_embeddings.py.md) (4 shared connections)
- [GuideContentBlock](GuideContentBlock.md) (2 shared connections)
- [PoiRepositoryTest](PoiRepositoryTest.md) (2 shared connections)
- [RadioDirectoryViewModel](RadioDirectoryViewModel.md) (1 shared connections)
- [GuidesNavigationTest](GuidesNavigationTest.md) (1 shared connections)
- [StozharBottomBar](StozharBottomBar.md) (1 shared connections)
- [PoiTagMapperTest](PoiTagMapperTest.md) (1 shared connections)
- [AtomicReplaceTest](AtomicReplaceTest.md) (1 shared connections)
- [.cancelBeforeNativeGenerateStartsIsNotLost](cancelBeforeNativeGenerateStartsIsNotLost.md) (1 shared connections)

## Source Files

- `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRunner.kt`

## Audit Trail

- EXTRACTED: 78 (91%)
- INFERRED: 8 (9%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*