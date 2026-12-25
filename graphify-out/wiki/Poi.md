# Poi

> 30 nodes · cohesion 0.11

## Key Concepts

- **PoiCategory** (26 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/Poi.kt`
- **Poi** (25 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/Poi.kt`
- **PoiClusterer** (9 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiClusterer.kt`
- **.cluster()** (8 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiClusterer.kt`
- **.toCluster()** (7 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiClusterer.kt`
- **.dominantCategory()** (6 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiClusterer.kt`
- **.poi()** (6 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/PoiLayerControllerTest.kt`
- **PoiTest** (5 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **List** (4 connections)
- **.priorityIndex()** (4 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiClusterer.kt`
- **PoiEntityTest** (3 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **.`round trips a poi through the database entity`()** (3 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **.`keeps optional fields empty when the source has none`()** (3 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **.`creates a named poi with provenance fields`()** (3 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **.`allows unnamed poi`()** (3 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **.`rejects blank id and blank source id`()** (3 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- **Int** (3 connections)
- **.normalizedMercatorY()** (3 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiClusterer.kt`
- **.setEnabledCategories()** (3 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiLayerController.kt`
- **Poi.kt** (2 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/Poi.kt`
- **PoiClusterer.kt** (2 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiClusterer.kt`
- **CellKey** (2 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiClusterer.kt`
- **.selectPoi()** (2 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiLayerController.kt`
- **PoiEntityTest.kt** (1 connections) — `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- **PoiTest.kt** (1 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- *... and 5 more nodes in this community*

## Relationships

- [GeoPoint](GeoPoint.md) (7 shared connections)
- [PoiCategory](PoiCategory.md) (7 shared connections)
- [MapScreenContent](MapScreenContent.md) (6 shared connections)
- [PoiDetailCard](PoiDetailCard.md) (6 shared connections)
- [PoiLayerController](PoiLayerController.md) (5 shared connections)
- [MapsforgePoiPackReader](MapsforgePoiPackReader.md) (4 shared connections)
- [.toEntity](toEntity.md) (2 shared connections)
- [StozharTypeConverters](StozharTypeConverters.md) (2 shared connections)
- [NearestPoiSearchTest](NearestPoiSearchTest.md) (2 shared connections)
- [.poi](poi_2.md) (2 shared connections)
- [PoiOverlayLayer](PoiOverlayLayer.md) (1 shared connections)
- [PoiModels.kt](PoiModels.kt.md) (1 shared connections)

## Source Files

- `core/database/src/test/kotlin/ua/stozhar/core/database/entity/PoiEntityTest.kt`
- `core/model/src/main/kotlin/ua/stozhar/core/model/Poi.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/PoiTest.kt`
- `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiClusterer.kt`
- `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiLayerController.kt`
- `feature/map/src/test/kotlin/ua/stozhar/feature/map/PoiLayerControllerTest.kt`

## Audit Trail

- EXTRACTED: 125 (88%)
- INFERRED: 17 (12%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*