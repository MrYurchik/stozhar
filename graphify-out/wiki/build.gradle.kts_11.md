# build.gradle.kts

> 32 nodes · cohesion 0.10

## Key Concepts

- **LocationModels.kt** (15 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **LocationFix** (10 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **PositionStateControllerTest** (9 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/PositionStateControllerTest.kt`
- **GpsStatus** (7 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **.dispatchLocation()** (5 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/AndroidGpsLocationSource.kt`
- **PositionDefaults** (5 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **classifyAccuracy()** (5 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **normalizeAccuracyMeters()** (5 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **formatCoordinates()** (5 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **Float** (4 connections)
- **.manualPinOverridesGpsAndDisablesFollowDuringJamming()** (4 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/PositionStateControllerTest.kt`
- **.onLocationFix()** (3 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/AndroidGpsLocationSource.kt`
- **AccuracyLevel** (3 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **.onLocationFix()** (3 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/PositionStateController.kt`
- **.locationFixUpdatesTrackingAndSanitizesAccuracy()** (3 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/PositionStateControllerTest.kt`
- **.onSearchingDoesNotDowngradeActiveTracking()** (3 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/PositionStateControllerTest.kt`
- **Idle** (2 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **PermissionDenied** (2 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **ProviderDisabled** (2 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **Searching** (2 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **Tracking** (2 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **Unavailable** (2 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- **.classifyAccuracyMapsThresholdsAndInvalidValues()** (2 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/PositionStateControllerTest.kt`
- **.normalizeAccuracyMetersDropsNegativeAndNonFiniteValues()** (2 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/PositionStateControllerTest.kt`
- **.formatCoordinatesUsesFiveDecimalPlaces()** (2 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/PositionStateControllerTest.kt`
- *... and 7 more nodes in this community*

## Relationships

- [build.gradle.kts](build.gradle.kts.md) (11 shared connections)
- [Offline Map Module (`:feature:map`)](Offline_Map_Module_%28%60-feature-map%60%29.md) (4 shared connections)
- [owner-build.sh](owner-build.sh.md) (2 shared connections)

## Source Files

- `feature/map/src/main/kotlin/ua/stozhar/feature/map/AndroidGpsLocationSource.kt`
- `feature/map/src/main/kotlin/ua/stozhar/feature/map/LocationModels.kt`
- `feature/map/src/main/kotlin/ua/stozhar/feature/map/PositionStateController.kt`
- `feature/map/src/test/kotlin/ua/stozhar/feature/map/PositionStateControllerTest.kt`

## Audit Trail

- EXTRACTED: 90 (78%)
- INFERRED: 26 (22%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*