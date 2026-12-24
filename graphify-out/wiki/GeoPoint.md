# GeoPoint

> 28 nodes · cohesion 0.11

## Key Concepts

- **GeoPoint** (47 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **Poi** (7 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/Poi.kt`
- **ofOrNull()** (5 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **GeoPointTest** (5 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **PoiTest** (5 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **GeoPoint.kt** (4 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **isValidLatitude()** (4 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **isValidLongitude()** (4 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **PoiEntity.kt** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/entity/PoiEntity.kt`
- **toModel()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/entity/PoiEntity.kt`
- **PoiEntityTest** (3 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **.`round trips a poi through the database entity`()** (3 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **.`keeps optional fields empty when the source has none`()** (3 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **Double** (3 connections)
- **.`creates a named poi with provenance fields`()** (3 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **.`allows unnamed poi`()** (3 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **.`rejects blank id and blank source id`()** (3 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **.setCameraCenter()** (3 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/MapsforgeMapEngine.kt`
- **toEntity()** (2 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/entity/PoiEntity.kt`
- **Boolean** (2 connections)
- **.`accepts valid coordinates including extremes`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **.`rejects out of range coordinates`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **.`rejects non-finite coordinates`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **PoiEntityTest.kt** (1 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **GeoPointTest.kt** (1 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- *... and 3 more nodes in this community*

## Relationships

- [MapEngineStateController](MapEngineStateController.md) (3 shared connections)
- [PoiFts5SearchTest](PoiFts5SearchTest.md) (2 shared connections)
- [LocationModels.kt](LocationModels.kt.md) (2 shared connections)
- [MapEngineState](MapEngineState.md) (2 shared connections)
- [MapPositionOverlayHolder](MapPositionOverlayHolder.md) (2 shared connections)
- [MapsforgeLayerHolder](MapsforgeLayerHolder.md) (2 shared connections)
- [MapScreenContent](MapScreenContent.md) (1 shared connections)
- [AndroidGpsLocationSource](AndroidGpsLocationSource.md) (1 shared connections)
- [MapPackLocator](MapPackLocator.md) (1 shared connections)
- [ControllerHarness](ControllerHarness.md) (1 shared connections)
- [GuideDomain](GuideDomain.md) (1 shared connections)

## Source Files

- `core/database/src/main/kotlin/ua/stozhar/core/database/entity/PoiEntity.kt`
- `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- `core/model/src/main/kotlin/ua/stozhar/core/model/Poi.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- `feature/map/src/main/kotlin/ua/stozhar/feature/map/MapsforgeMapEngine.kt`

## Audit Trail

- EXTRACTED: 93 (74%)
- INFERRED: 33 (26%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*