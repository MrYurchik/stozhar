# SourceRegistry

> 24 nodes · cohesion 0.15

## Key Concepts

- **SourceEntry** (34 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntry.kt`
- **SourceRegistry** (13 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- **KiwixEntry** (10 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntry.kt`
- **BundledEntry** (10 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntry.kt`
- **load()** (7 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- **SourceEntry.kt** (6 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntry.kt`
- **BundledSourceAdapter** (5 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/BundledSourceAdapter.kt`
- **String** (5 connections)
- **.`keeps entry invariants when constructed directly`()** (5 connections) — `core/sources/src/test/kotlin/ua/stozhar/core/sources/SourceRegistryTest.kt`
- **.check()** (4 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/BundledSourceAdapter.kt`
- **String** (4 connections)
- **Long** (4 connections)
- **SourceRegistry.kt** (4 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- **.byType()** (4 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- **.byPackType()** (4 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- **parse()** (4 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- **.byId()** (3 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- **.byPackId()** (3 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- **.`bundled entry stays installed and disables download and delete`()** (3 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/PacksStateMapperTest.kt`
- **List** (2 connections)
- **BundledSourceAdapter.kt** (1 connections) — `core/sources/src/main/kotlin/ua/stozhar/core/sources/BundledSourceAdapter.kt`
- **Map** (1 connections)
- **InputStream** (1 connections)
- **AssetManager** (1 connections)

## Relationships

- [DownloadCoordinator](DownloadCoordinator.md) (8 shared connections)
- [SourceCheckException](SourceCheckException.md) (5 shared connections)
- [OverpassAdapter](OverpassAdapter.md) (5 shared connections)
- [PackType](PackType.md) (5 shared connections)
- [PackUpdateChecker](PackUpdateChecker.md) (4 shared connections)
- [GuidesViewModel](GuidesViewModel.md) (4 shared connections)
- [SourceEntry](SourceEntry.md) (3 shared connections)
- [HuggingFaceAdapter](HuggingFaceAdapter.md) (2 shared connections)
- [OnboardingBundleUiModel](OnboardingBundleUiModel.md) (2 shared connections)
- [PacksGateway](PacksGateway.md) (2 shared connections)
- [KiwixCatalogAdapter](KiwixCatalogAdapter.md) (2 shared connections)
- [PackUpdateCheckerTest](PackUpdateCheckerTest.md) (2 shared connections)

## Source Files

- `core/sources/src/main/kotlin/ua/stozhar/core/sources/BundledSourceAdapter.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceEntry.kt`
- `core/sources/src/main/kotlin/ua/stozhar/core/sources/SourceRegistry.kt`
- `core/sources/src/test/kotlin/ua/stozhar/core/sources/SourceRegistryTest.kt`
- `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/PacksStateMapperTest.kt`

## Audit Trail

- EXTRACTED: 128 (93%)
- INFERRED: 10 (7%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*