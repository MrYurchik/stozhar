# GuideEntity

> 21 nodes · cohesion 0.17

## Key Concepts

- **GuideEntity** (14 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/entity/GuideEntity.kt`
- **GuideDao** (12 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/GuideDao.kt`
- **List** (7 connections)
- **.observeByDomain()** (5 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/GuideDao.kt`
- **.observeSearch()** (5 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/GuideDao.kt`
- **.observeAll()** (4 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/GuideDao.kt`
- **.search()** (4 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/GuideDao.kt`
- **.upsertAll()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/GuideDao.kt`
- **.getAll()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/GuideDao.kt`
- **Flow** (3 connections)
- **.findById()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/GuideDao.kt`
- **.deleteNotIn()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/GuideDao.kt`
- **SourceMetadataCard()** (3 connections) — `feature/guides/src/main/kotlin/ua/stozhar/feature/guides/ui/GuideDetailScreen.kt`
- **.guideDao()** (2 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/StozharDatabase.kt`
- **String** (2 connections)
- **.count()** (2 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/GuideDao.kt`
- **SupportSQLiteQuery** (2 connections)
- **GuideDao.kt** (1 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/GuideDao.kt`
- **Int** (1 connections)
- **.deleteAll()** (1 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/GuideDao.kt`
- **GuideEntity.kt** (1 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/entity/GuideEntity.kt`

## Relationships

- [GuideAssetRepository](GuideAssetRepository.md) (2 shared connections)
- [GuideDetailScreen.kt](GuideDetailScreen.kt.md) (2 shared connections)
- [StozharDatabase](StozharDatabase.md) (1 shared connections)
- [GuideDomain](GuideDomain.md) (1 shared connections)
- [.toEntity](toEntity.md) (1 shared connections)
- [domainLabelRes](domainLabelRes.md) (1 shared connections)
- [GuidesScreen.kt](GuidesScreen.kt.md) (1 shared connections)

## Source Files

- `core/database/src/main/kotlin/ua/stozhar/core/database/StozharDatabase.kt`
- `core/database/src/main/kotlin/ua/stozhar/core/database/dao/GuideDao.kt`
- `core/database/src/main/kotlin/ua/stozhar/core/database/entity/GuideEntity.kt`
- `feature/guides/src/main/kotlin/ua/stozhar/feature/guides/ui/GuideDetailScreen.kt`

## Audit Trail

- EXTRACTED: 81 (100%)
- INFERRED: 0 (0%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*