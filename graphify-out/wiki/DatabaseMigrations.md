# DatabaseMigrations

> 29 nodes · cohesion 0.15

## Key Concepts

- **FakeLibraryDataSource** (15 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **LibraryArticle** (10 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryModels.kt`
- **.newViewModel()** (10 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **InMemoryLibraryPreferencesStore** (10 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **LibrarySearchHit** (9 connections) — `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryModels.kt`
- **LibraryViewModelTest** (9 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **.`reader error clears stale article and back restores previous article`()** (7 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **String** (6 connections)
- **.assertErrorClearsArticleAndBackRestores()** (5 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **List** (5 connections)
- **Int** (5 connections)
- **.readArticle()** (5 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **.search()** (5 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **.suggest()** (5 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **.`debounced search cancels superseded query`()** (4 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **.`clearing search cancels in-flight search without setting error`()** (4 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **.waitUntil()** (4 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **.openMainEntry()** (4 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **LibraryViewModelTest.kt** (3 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **.`external link confirm dismiss and error flow`()** (3 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **.`same page fragment link does not reload current article`()** (3 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **.loadBookmarks()** (3 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **.saveBookmarks()** (3 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **.listArchives()** (3 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- **.readResource()** (3 connections) — `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`
- *... and 4 more nodes in this community*

## Relationships

- [.cancelBeforeNativeGenerateStartsIsNotLost](cancelBeforeNativeGenerateStartsIsNotLost.md) (9 shared connections)
- [build.gradle.kts](build.gradle.kts.md) (4 shared connections)
- [LibraryResource](LibraryResource.md) (4 shared connections)
- [Shelter Data Sources](Shelter_Data_Sources.md) (4 shared connections)
- [OnboardingModels.kt](OnboardingModels.kt.md) (3 shared connections)
- [Packs Management Screen (`:feature:packs`)](Packs_Management_Screen_%28%60-feature-packs%60%29.md) (2 shared connections)
- [GuideIndexParserTest](GuideIndexParserTest.md) (1 shared connections)
- [BenchmarkPromptsTest](BenchmarkPromptsTest.md) (1 shared connections)

## Source Files

- `feature/library/src/main/kotlin/ua/stozhar/feature/library/data/LibraryModels.kt`
- `feature/library/src/test/kotlin/ua/stozhar/feature/library/ui/LibraryViewModelTest.kt`

## Audit Trail

- EXTRACTED: 147 (98%)
- INFERRED: 3 (2%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*