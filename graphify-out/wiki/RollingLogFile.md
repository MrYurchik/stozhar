# RollingLogFile

> 28 nodes · cohesion 0.10

## Key Concepts

- **RollingLogFile** (11 connections) — `app/src/main/kotlin/ua/stozhar/app/report/RollingLogFile.kt`
- **RollingLogFileTest** (9 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **AppLog** (8 connections) — `app/src/main/kotlin/ua/stozhar/app/report/AppLog.kt`
- **String** (5 connections)
- **.append()** (5 connections) — `app/src/main/kotlin/ua/stozhar/app/report/AppLog.kt`
- **.error()** (4 connections) — `app/src/main/kotlin/ua/stozhar/app/report/AppLog.kt`
- **.recentLines()** (4 connections) — `app/src/main/kotlin/ua/stozhar/app/report/AppLog.kt`
- **.tail()** (4 connections) — `app/src/main/kotlin/ua/stozhar/app/report/RollingLogFile.kt`
- **.init()** (3 connections) — `app/src/main/kotlin/ua/stozhar/app/report/AppLog.kt`
- **.info()** (3 connections) — `app/src/main/kotlin/ua/stozhar/app/report/AppLog.kt`
- **.warn()** (3 connections) — `app/src/main/kotlin/ua/stozhar/app/report/AppLog.kt`
- **.append()** (2 connections) — `app/src/main/kotlin/ua/stozhar/app/report/RollingLogFile.kt`
- **String** (2 connections)
- **.appendWritesTimestampedSanitizedLine()** (2 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **.appendKeepsOnlyNewestLines()** (2 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **.tailHonoursLimit()** (2 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **.tailReturnsEmptyForMissingFile()** (2 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **.appendTruncatesLongMessages()** (2 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **.rejectsNonPositiveMaxLines()** (2 connections) — `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`
- **AppLog.kt** (1 connections) — `app/src/main/kotlin/ua/stozhar/app/report/AppLog.kt`
- **Context** (1 connections)
- **Int** (1 connections)
- **List** (1 connections)
- **RollingLogFile.kt** (1 connections) — `app/src/main/kotlin/ua/stozhar/app/report/RollingLogFile.kt`
- **Int** (1 connections)
- *... and 3 more nodes in this community*

## Relationships

- [DeviceCapabilityProfilerTest](DeviceCapabilityProfilerTest.md) (1 shared connections)

## Source Files

- `app/src/main/kotlin/ua/stozhar/app/report/AppLog.kt`
- `app/src/main/kotlin/ua/stozhar/app/report/RollingLogFile.kt`
- `app/src/test/kotlin/ua/stozhar/app/report/RollingLogFileTest.kt`

## Audit Trail

- EXTRACTED: 71 (85%)
- INFERRED: 13 (15%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*