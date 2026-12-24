# GuidesNavigationTest

> 14 nodes · cohesion 0.20

## Key Concepts

- **GuideAssetRepository** (8 connections) — `feature/guides/src/main/kotlin/ua/stozhar/feature/guides/data/GuideAssetRepository.kt`
- **.observeGuides()** (6 connections) — `feature/guides/src/main/kotlin/ua/stozhar/feature/guides/data/GuideAssetRepository.kt`
- **.get()** (4 connections) — `app/src/main/kotlin/ua/stozhar/app/navigation/GuidesRepositoryProvider.kt`
- **.syncFromAssets()** (4 connections) — `feature/guides/src/main/kotlin/ua/stozhar/feature/guides/data/GuideAssetRepository.kt`
- **.getGuideById()** (4 connections) — `feature/guides/src/main/kotlin/ua/stozhar/feature/guides/data/GuideAssetRepository.kt`
- **GuidesRepositoryProvider** (3 connections) — `app/src/main/kotlin/ua/stozhar/app/navigation/GuidesRepositoryProvider.kt`
- **String** (3 connections)
- **resolveAssetPath()** (3 connections) — `feature/guides/src/main/kotlin/ua/stozhar/feature/guides/data/GuideAssetRepository.kt`
- **GuideAssetRepository.kt** (2 connections) — `feature/guides/src/main/kotlin/ua/stozhar/feature/guides/data/GuideAssetRepository.kt`
- **GuidesRepositoryProvider.kt** (1 connections) — `app/src/main/kotlin/ua/stozhar/app/navigation/GuidesRepositoryProvider.kt`
- **Context** (1 connections)
- **Boolean** (1 connections)
- **Flow** (1 connections)
- **List** (1 connections)

## Relationships

- [OnboardingBundleUiModel](OnboardingBundleUiModel.md) (2 shared connections)
- [Database (`:core:database`)](Database_%28%60-core-database%60%29.md) (1 shared connections)
- [build.gradle.kts](build.gradle.kts.md) (1 shared connections)
- [GenerateGuideAssetsTask](GenerateGuideAssetsTask.md) (1 shared connections)
- [StozharNavHost](StozharNavHost.md) (1 shared connections)

## Source Files

- `app/src/main/kotlin/ua/stozhar/app/navigation/GuidesRepositoryProvider.kt`
- `feature/guides/src/main/kotlin/ua/stozhar/feature/guides/data/GuideAssetRepository.kt`

## Audit Trail

- EXTRACTED: 41 (98%)
- INFERRED: 1 (2%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*