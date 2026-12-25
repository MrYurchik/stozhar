# DownloadDao

> 23 nodes · cohesion 0.14

## Key Concepts

- **DownloadDao** (11 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/DownloadDao.kt`
- **DownloadEntity** (8 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/entity/DownloadEntity.kt`
- **String** (6 connections)
- **.observe()** (4 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/DownloadDao.kt`
- **.observeAll()** (4 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/DownloadDao.kt`
- **.updateState()** (4 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/DownloadDao.kt`
- **.updateAttempts()** (4 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/DownloadDao.kt`
- **RoomDownloadStoreMappingTest** (4 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/RoomDownloadStoreMappingTest.kt`
- **.find()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/DownloadDao.kt`
- **.getAll()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/DownloadDao.kt`
- **Long** (3 connections)
- **.updateProgress()** (3 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/DownloadDao.kt`
- **.downloadDao()** (2 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/StozharDatabase.kt`
- **.upsert()** (2 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/DownloadDao.kt`
- **Flow** (2 connections)
- **List** (2 connections)
- **.delete()** (2 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/DownloadDao.kt`
- **.`record survives a round trip through the room entity`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/RoomDownloadStoreMappingTest.kt`
- **.`entity from an older schema without total bytes falls back to expected size`()** (2 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/RoomDownloadStoreMappingTest.kt`
- **DownloadDao.kt** (1 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/dao/DownloadDao.kt`
- **Int** (1 connections)
- **DownloadEntity.kt** (1 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/entity/DownloadEntity.kt`
- **RoomDownloadStoreMappingTest.kt** (1 connections) — `core/download/src/test/kotlin/ua/stozhar/core/download/RoomDownloadStoreMappingTest.kt`

## Relationships

- [RoomDownloadStore](RoomDownloadStore.md) (2 shared connections)
- [StozharDatabase](StozharDatabase.md) (1 shared connections)
- [PackState](PackState.md) (1 shared connections)
- [DownloadRecord](DownloadRecord.md) (1 shared connections)

## Source Files

- `core/database/src/main/kotlin/ua/stozhar/core/database/StozharDatabase.kt`
- `core/database/src/main/kotlin/ua/stozhar/core/database/dao/DownloadDao.kt`
- `core/database/src/main/kotlin/ua/stozhar/core/database/entity/DownloadEntity.kt`
- `core/download/src/test/kotlin/ua/stozhar/core/download/RoomDownloadStoreMappingTest.kt`

## Audit Trail

- EXTRACTED: 72 (96%)
- INFERRED: 3 (4%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*