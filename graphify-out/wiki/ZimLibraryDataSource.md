# ZimLibraryDataSource

> 38 nodes · cohesion 0.13

## Key Concepts

- **ZimLibraryDataSource** (16 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **String** (15 connections)
- **LibraryDataSource** (13 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **LibraryArchive** (11 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryModels.kt`
- **LibrarySearchHit** (9 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryModels.kt`
- **.getOrOpenArchive()** (9 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **LibraryModels.kt** (8 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryModels.kt`
- **.suggest()** (8 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **LibraryRepository.kt** (7 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **List** (7 connections)
- **.listArchives()** (7 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **.search()** (7 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **.openArchiveOrNull()** (7 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **.targetArchives()** (7 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **mapSuggestionToHit()** (7 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **createDefault()** (6 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **defaultDirectories()** (6 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **.suggest()** (5 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **.openMainEntry()** (5 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **.readArticle()** (5 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **resolveArchiveTitle()** (5 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **.search()** (5 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **LibrarySearchOutcome** (4 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryModels.kt`
- **.search()** (4 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- **Int** (4 connections)
- *... and 13 more nodes in this community*

## Relationships

- [FakeLibraryDataSource](FakeLibraryDataSource.md) (11 shared connections)
- [LibraryResource](LibraryResource.md) (5 shared connections)
- [LibraryScreen.kt](LibraryScreen.kt.md) (5 shared connections)
- [ZimArchive](ZimArchive.md) (4 shared connections)
- [LibraryBookmark](LibraryBookmark.md) (3 shared connections)
- [ZimModels.kt](ZimModels.kt.md) (3 shared connections)
- [LibraryViewModel](LibraryViewModel.md) (2 shared connections)
- [String](String.md) (1 shared connections)
- [drawCompassFace](drawCompassFace.md) (1 shared connections)
- [.run](run.md) (1 shared connections)
- [Double](Double.md) (1 shared connections)

## Source Files

- `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryModels.kt`
- `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryRepository.kt`
- `feature/library/src/test/kotlin/ua/stozhar/feature/library/data/LibraryRepositorySuggestionTest.kt`
- `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`

## Audit Trail

- EXTRACTED: 213 (96%)
- INFERRED: 10 (4%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*