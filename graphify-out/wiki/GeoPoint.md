# GeoPoint

> 25 nodes · cohesion 0.13

## Key Concepts

- **GeoPoint** (11 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **Poi** (7 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/Poi.kt`
- **ofOrNull()** (5 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **GeoPointTest** (5 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **PoiTest** (5 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **GeoPoint.kt** (4 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **isValidLatitude()** (4 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **isValidLongitude()** (4 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- **toModel()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/entity/PoiEntity.kt`
- **PoiEntityTest** (3 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **.`round trips a poi through the database entity`()** (3 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **.`keeps optional fields empty when the source has none`()** (3 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **Double** (3 connections)
- **.`creates a named poi with provenance fields`()** (3 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **.`allows unnamed poi`()** (3 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **.`rejects blank id and blank source id`()** (3 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **Boolean** (2 connections)
- **.`accepts valid coordinates including extremes`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **.`rejects out of range coordinates`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **.`rejects non-finite coordinates`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **PoiEntityTest.kt** (1 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **GeoPointTest.kt** (1 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **.`ofOrNull returns null instead of throwing for invalid input`()** (1 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- **PoiTest.kt** (1 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **.`covers required poi categories`()** (1 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`

## Relationships

- [PoiDao](PoiDao.md) (1 shared connections)
- [StozharTypeConverters](StozharTypeConverters.md) (1 shared connections)

## Source Files

- `core/database/src/main/kotlin/ua/stozhar/core/database/entity/PoiEntity.kt`
- `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- `core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt`
- `core/model/src/main/kotlin/ua/stozhar/core/model/Poi.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/GeoPointTest.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`

## Audit Trail

- EXTRACTED: 54 (66%)
- INFERRED: 28 (34%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*