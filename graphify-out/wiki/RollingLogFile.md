# RollingLogFile

> 17 nodes · cohesion 0.16

## Key Concepts

- **RollingLogFile** (11 connections) — `app/src/main/kotlin/ua/stozhar/app/report/RollingLogFile.kt`
- **RollingLogFileTest** (9 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **.tail()** (4 connections) — `app/src/main/kotlin/ua/stozhar/app/report/RollingLogFile.kt`
- **.append()** (2 connections) — `app/src/main/kotlin/ua/stozhar/app/report/RollingLogFile.kt`
- **String** (2 connections)
- **.appendWritesTimestampedSanitizedLine()** (2 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **.appendKeepsOnlyNewestLines()** (2 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **.tailHonoursLimit()** (2 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **.tailReturnsEmptyForMissingFile()** (2 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **.appendTruncatesLongMessages()** (2 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **.rejectsNonPositiveMaxLines()** (2 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **RollingLogFile.kt** (1 connections) — `app/src/main/kotlin/ua/stozhar/app/report/RollingLogFile.kt`
- **Int** (1 connections)
- **List** (1 connections)
- **RollingLogFileTest.kt** (1 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **File** (1 connections)
- **.tearDown()** (1 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`

## Relationships

- [DownloadPolicy.kt](DownloadPolicy.kt.md) (2 shared connections)

## Source Files

- `app/src/main/kotlin/ua/stozhar/app/report/RollingLogFile.kt`
- `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`

## Audit Trail

- EXTRACTED: 34 (74%)
- INFERRED: 12 (26%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*