# AGENTS.md — Stozhar Agent Manual

> 28 nodes · cohesion 0.16

## Key Concepts

- **FakeOnboardingGateway** (26 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.newViewModel()** (14 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **OnboardingViewModelTest** (13 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.httpEntry()** (7 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **List** (5 connections)
- **.loadEntries()** (5 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.`refreshed device profile survives subsequent flow emissions`()** (4 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.`partial start failure stays on screen without completing onboarding`()** (4 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.`mid-loop offline start reports skipped offline packs without completing`()** (4 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.observeDownloads()** (4 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.observeUpdates()** (4 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.startBundleDownload()** (4 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.`selects recommended bundle when storage suffices`()** (3 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.`ignores selection of bundle exceeding free storage`()** (3 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.`clears selection and shows message when no bundle fits`()** (3 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.`offline start shows offline banner without completing`()** (3 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.`skip completes onboarding even when offline`()** (3 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.`successful bundle start marks completed and opens packs`()** (3 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.`illegal state during start reports start failed`()** (3 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **.`registry load failure recovers on retry`()** (3 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **Boolean** (3 connections)
- **String** (3 connections)
- **OnboardingViewModelTest.kt** (2 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- **Flow** (2 connections)
- **.isOffline()** (2 connections) — `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`
- *... and 3 more nodes in this community*

## Relationships

- [.toEntity](toEntity.md) (4 shared connections)
- [DeviceCapabilityProfiler](DeviceCapabilityProfiler.md) (2 shared connections)
- [Stozhar LLM Wiki — Index](Stozhar_LLM_Wiki_%E2%80%94_Index.md) (1 shared connections)
- [.spec](spec.md) (1 shared connections)
- [ReportFormatterTest](ReportFormatterTest.md) (1 shared connections)
- [DeviceCapabilityProfilerTest](DeviceCapabilityProfilerTest.md) (1 shared connections)
- [SourceCheckException](SourceCheckException.md) (1 shared connections)
- [GuideFts5Schema](GuideFts5Schema.md) (1 shared connections)
- [create](create.md) (1 shared connections)
- [Task statuses](Task_statuses.md) (1 shared connections)

## Source Files

- `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/OnboardingViewModelTest.kt`

## Audit Trail

- EXTRACTED: 132 (99%)
- INFERRED: 2 (1%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*