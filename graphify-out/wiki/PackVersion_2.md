# PackVersion

> God node · 34 connections · `core/model/src/main/kotlin/ua/stozhar/core/model/PackVersion.kt`

**Community:** [OnboardingViewModel](OnboardingViewModel.md)

## Connections by Relation

### calls
- .versionFrom() `EXTRACTED`
- .parseResponse() `EXTRACTED`
- .installedPack() `EXTRACTED`
- .failedPack() `EXTRACTED`
- .`rejects invalid invariants`() `EXTRACTED`
- .`download over an installed version keeps old version and reports update`() `EXTRACTED`
- .`installed pack with different available version exposes update`() `EXTRACTED`
- .`installed pack with same version is up to date`() `EXTRACTED`
- .`not installed pack has no installed version and no update`() `EXTRACTED`
- .`sends if-modified-since for the last-modified signal`() `INFERRED`
- .`sends if-none-match and returns the installed version on 304`() `INFERRED`
- .`builds spec from a source version`() `INFERRED`
- .`accepts a full version descriptor`() `INFERRED`
- .`accepts optional fields and uppercase checksum`() `INFERRED`
- .`differsFrom compares version identity`() `INFERRED`
- .`rejects blank value negative size and malformed checksum`() `INFERRED`

### contains
- PackVersion.kt `EXTRACTED`

### references
- .fetchRange() `EXTRACTED`
- .fetch() `EXTRACTED`
- .pack() `EXTRACTED`
- .check() `EXTRACTED`
- .notModified() `EXTRACTED`
- .conditionalHeaders() `EXTRACTED`
- .check() `EXTRACTED`
- .failureSnapshot() `EXTRACTED`
- .offlineSnapshot() `EXTRACTED`
- .check() `EXTRACTED`
- .check() `EXTRACTED`
- .installedVersion() `EXTRACTED`
- fromVersion() `EXTRACTED`
- .check() `EXTRACTED`
- .check() `EXTRACTED`
- .check() `EXTRACTED`
- .differsFrom() `EXTRACTED`

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*