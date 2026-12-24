# owner-build.sh

> 28 nodes · cohesion 0.11

## Key Concepts

- **GeoPoint** (67 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **Poi** (25 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/Poi.kt`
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
- **toEntity()** (2 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/entity/PoiEntity.kt`
- **Boolean** (2 connections)
- **.`accepts valid coordinates including extremes`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **.`rejects out of range coordinates`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **.`rejects non-finite coordinates`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **.setCameraCenter()** (2 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/MapsforgeMapEngine.kt`
- **PoiEntityTest.kt** (1 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **GeoPointTest.kt** (1 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- *... and 3 more nodes in this community*

## Relationships

- [GuidesScreen.kt](GuidesScreen.kt.md) (3 shared connections)
- [PositionStateController](PositionStateController.md) (2 shared connections)
- [AppLog](AppLog.md) (2 shared connections)
- [StozharNavigationTest](StozharNavigationTest.md) (2 shared connections)
- [navAnimationsEnabled](navAnimationsEnabled.md) (2 shared connections)
- [Offline Map Module (`:feature:map`)](Offline_Map_Module_%28%60-feature-map%60%29.md) (1 shared connections)
- [.onCreate](onCreate.md) (1 shared connections)
- [build.gradle.kts](build.gradle.kts.md) (1 shared connections)
- [ExternalLinkConfirmationDialog](ExternalLinkConfirmationDialog.md) (1 shared connections)
- [Загальні правила мінної безпеки](%D0%97%D0%B0%D0%B3%D0%B0%D0%BB%D1%8C%D0%BD%D1%96_%D0%BF%D1%80%D0%B0%D0%B2%D0%B8%D0%BB%D0%B0_%D0%BC%D1%96%D0%BD%D0%BD%D0%BE%D1%97_%D0%B1%D0%B5%D0%B7%D0%BF%D0%B5%D0%BA%D0%B8.md) (1 shared connections)
- [StozharNavHost](StozharNavHost.md) (1 shared connections)

## Source Files

- `core/database/src/main/kotlin/ua/stozhar/core/database/entity/PoiEntity.kt`
- `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- `core/model/src/main/kotlin/ua/stozhar/core/model/Poi.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- `feature/map/src/main/kotlin/ua/stozhar/feature/map/MapsforgeMapEngine.kt`

## Audit Trail

- EXTRACTED: 122 (75%)
- INFERRED: 41 (25%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*