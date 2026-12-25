# create

> 30 nodes · cohesion 0.11

## Key Concepts

- **DataSource** (25 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- **.sampleRegistry()** (13 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingBundleCalculatorTest.kt`
- **OnboardingBundleCalculatorTest** (10 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingBundleCalculatorTest.kt`
- **.httpEntry()** (7 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingBundleCalculatorTest.kt`
- **PacksStateMapperTest** (7 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/PacksStateMapperTest.kt`
- **.hfEntry()** (6 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingBundleCalculatorTest.kt`
- **DataSourceTest** (5 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- **.kiwixEntry()** (5 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingBundleCalculatorTest.kt`
- **.mapEntry()** (5 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/PacksStateMapperTest.kt`
- **.`uses live update size when available and excludes installed packs`()** (4 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingBundleCalculatorTest.kt`
- **.`merges installed pack with available update and disk size`()** (4 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/PacksStateMapperTest.kt`
- **.`overpass entry is flagged query-only and disables download and update`()** (4 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/PacksStateMapperTest.kt`
- **DataSource.kt** (3 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- **.`all installed bundle requires zero extra storage`()** (3 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingBundleCalculatorTest.kt`
- **.`all unknown size downloadable bundle requires headroom storage`()** (3 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingBundleCalculatorTest.kt`
- **String** (3 connections)
- **.`downloading and paused actions match lifecycle state`()** (3 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/PacksStateMapperTest.kt`
- **SourceType** (2 connections) — `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- **.`accepts remote sources with URL and metadata`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- **.`allows bundled source without URL`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- **.`rejects blank id and missing remote URL`()** (2 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- **.`computes sizes from source entries and tracks unknown kiwix sizes`()** (2 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingBundleCalculatorTest.kt`
- **.`blocks bundles exceeding free storage at exact boundary`()** (2 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingBundleCalculatorTest.kt`
- **Long** (2 connections)
- **DataSourceTest.kt** (1 connections) — `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- *... and 5 more nodes in this community*

## Relationships

- [ReportFormatterTest](ReportFormatterTest.md) (8 shared connections)
- [GuideFts5Schema](GuideFts5Schema.md) (7 shared connections)
- [build_guide_embeddings.py](build_guide_embeddings.py.md) (5 shared connections)
- [SourceCheckException](SourceCheckException.md) (3 shared connections)
- [Task statuses](Task_statuses.md) (2 shared connections)
- [SensitiveDataFilterTest](SensitiveDataFilterTest.md) (1 shared connections)
- [RollingLogFile](RollingLogFile.md) (1 shared connections)
- [DataSource](DataSource.md) (1 shared connections)
- [.run](run.md) (1 shared connections)
- [Regional Radio Frequencies Content](Regional_Radio_Frequencies_Content.md) (1 shared connections)
- [AGENTS.md — Stozhar Agent Manual](AGENTS.md_%E2%80%94_Stozhar_Agent_Manual.md) (1 shared connections)
- [Shared Domain Contracts](Shared_Domain_Contracts.md) (1 shared connections)

## Source Files

- `core/model/src/main/kotlin/ua/stozhar/core/model/DataSource.kt`
- `core/model/src/test/kotlin/ua/stozhar/core/model/DataSourceTest.kt`
- `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingBundleCalculatorTest.kt`
- `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/PacksStateMapperTest.kt`

## Audit Trail

- EXTRACTED: 88 (68%)
- INFERRED: 42 (32%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*