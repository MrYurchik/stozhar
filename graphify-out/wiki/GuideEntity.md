# GuideEntity

> 36 nodes · cohesion 0.09

## Key Concepts

- **GeoPoint** (42 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **StozharTypeConverters** (7 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/StozharTypeConverters.kt`
- **Poi** (7 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/Poi.kt`
- **String** (6 connections)
- **ofOrNull()** (5 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **GeoPointTest** (5 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **PoiTest** (5 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **GeoPoint.kt** (4 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **isValidLatitude()** (4 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **isValidLongitude()** (4 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **PoiEntity.kt** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/entity/PoiEntity.kt`
- **toModel()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/entity/PoiEntity.kt`
- **.fromPackState()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/StozharTypeConverters.kt`
- **.fromPoiCategory()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/StozharTypeConverters.kt`
- **.toPackState()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/StozharTypeConverters.kt`
- **.toPoiCategory()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/StozharTypeConverters.kt`
- **PoiEntityTest** (3 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **.`keeps optional fields empty when the source has none`()** (3 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **.`round trips a poi through the database entity`()** (3 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **Double** (3 connections)
- **PoiCategory** (3 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/Poi.kt`
- **.`allows unnamed poi`()** (3 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **.`creates a named poi with provenance fields`()** (3 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **.`rejects blank id and blank source id`()** (3 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **toEntity()** (2 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/entity/PoiEntity.kt`
- *... and 11 more nodes in this community*

## Relationships

- [MapEngineStateController](MapEngineStateController.md) (2 shared connections)
- [PackState](PackState.md) (2 shared connections)

## Source Files

- `core/database/src/main/kotlin/ua/stozhar/core/database/StozharTypeConverters.kt`
- `core/database/src/main/kotlin/ua/stozhar/core/database/entity/PoiEntity.kt`
- `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- `core/model/src/main/kotlin/ua/stozhar/core/model/Poi.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`

## Audit Trail

- EXTRACTED: 107 (72%)
- INFERRED: 42 (28%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*