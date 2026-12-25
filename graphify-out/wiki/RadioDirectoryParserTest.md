# RadioDirectoryParserTest

> 12 nodes · cohesion 0.24

## Key Concepts

- **AndroidCompassSensorSource** (6 connections) — `feature/tools/src/main/kotlin/ua/stozhar/feature/tools/compass/CompassSensorSource.kt`
- **CompassSensorSource** (5 connections) — `feature/tools/src/main/kotlin/ua/stozhar/feature/tools/compass/CompassSensorSource.kt`
- **.readings()** (5 connections) — `feature/tools/src/main/kotlin/ua/stozhar/feature/tools/compass/CompassSensorSource.kt`
- **CompassSensorSource.kt** (4 connections) — `feature/tools/src/main/kotlin/ua/stozhar/feature/tools/compass/CompassSensorSource.kt`
- **CompassReading** (4 connections) — `feature/tools/src/main/kotlin/ua/stozhar/feature/tools/compass/CompassState.kt`
- **CompassAccuracy** (3 connections) — `feature/tools/src/main/kotlin/ua/stozhar/feature/tools/compass/CompassMath.kt`
- **.readings()** (3 connections) — `feature/tools/src/main/kotlin/ua/stozhar/feature/tools/compass/CompassSensorSource.kt`
- **accuracyOrUnknown()** (3 connections) — `feature/tools/src/main/kotlin/ua/stozhar/feature/tools/compass/CompassSensorSource.kt`
- **Boolean** (2 connections)
- **Flow** (2 connections)
- **.currentDisplayRotation()** (2 connections) — `feature/tools/src/main/kotlin/ua/stozhar/feature/tools/compass/CompassSensorSource.kt`
- **.readingToUiStateNormalizesAzimuthAndFiltersNonFiniteFieldStrength()** (2 connections) — `feature/tools/src/test/kotlin/ua/stozhar/feature/tools/compass/CompassMathTest.kt`

## Relationships

- [ZIM Engine (`:core:zim`)](ZIM_Engine_%28%60-core-zim%60%29.md) (3 shared connections)
- [GuideEmbeddingsBundle.kt](GuideEmbeddingsBundle.kt.md) (3 shared connections)
- [Tools: Battery Saver Mode (`:core:model`, `:core:ui`, `:feature:tools`, `:feature:map`, `:core:llm`, `:app`)](Tools-_Battery_Saver_Mode_%28%60-core-model%60%2C_%60-core-ui%60%2C_%60-feature-tools%60%2C_%60-feature-map%60%2C_%60-core-llm%60%2C_%60-app%60%29.md) (1 shared connections)
- [PlaceSearchResult](PlaceSearchResult.md) (1 shared connections)
- [LocalAnimationsEnabled.kt](LocalAnimationsEnabled.kt.md) (1 shared connections)

## Source Files

- `feature/tools/src/main/kotlin/ua/stozhar/feature/tools/compass/CompassMath.kt`
- `feature/tools/src/main/kotlin/ua/stozhar/feature/tools/compass/CompassSensorSource.kt`
- `feature/tools/src/main/kotlin/ua/stozhar/feature/tools/compass/CompassState.kt`
- `feature/tools/src/test/kotlin/ua/stozhar/feature/tools/compass/CompassMathTest.kt`

## Audit Trail

- EXTRACTED: 38 (93%)
- INFERRED: 3 (7%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*