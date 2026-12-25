# PackUpdateInfo

> God node · 63 connections · `core/download/src/main/kotlin/ua/stozhar/core/download/PackUpdateInfo.kt`

**Community:** [SourceCheckException](SourceCheckException.md)

## Connections by Relation

### calls
- .`checkAll skips offline without overwriting stored update`() `EXTRACTED`
- .`checkForUpdates maps found and offline summaries`() `EXTRACTED`
- .`checkAll includes preserved update failures in summary failures`() `EXTRACTED`
- .`failure preserves previously discovered update metadata`() `EXTRACTED`
- .`concurrent save saveAll and delete preserve all surviving pack ids`() `INFERRED`
- .`persists and reloads all snapshot fields across store instances`() `INFERRED`
- .`resolveUpdateCheckResult retries transient failures up to max attempts`() `INFERRED`
- .`uses live update size when available and excludes installed packs`() `INFERRED`
- .`merges installed pack with available update and disk size`() `INFERRED`
- .`overpass entry is flagged query-only and disables download and update`() `INFERRED`
- .`resolveForDownload refreshes cached failed snapshot`() `EXTRACTED`
- .`resolveForDownload refreshes incomplete cached snapshot`() `EXTRACTED`
- .`formatMetaParts handles date, size, both and neither`() `INFERRED`
- .`toDownloadSpec returns null when required fields are missing`() `INFERRED`

### contains
- [PackUpdateInfo.kt](PackUpdateInfo.kt.md) `EXTRACTED`

### method
- .toDownloadSpec() `EXTRACTED`

### references
- [OnboardingViewModel](OnboardingViewModel.md) `EXTRACTED`
- .completeUpdate() `EXTRACTED`
- .mapItems() `EXTRACTED`
- readPackUpdateInfo() `EXTRACTED`
- writePackUpdateInfo() `EXTRACTED`
- .buildBundles() `EXTRACTED`
- buildUpdatesAvailableNotification() `EXTRACTED`
- .checkEntry() `EXTRACTED`
- .failureSnapshot() `EXTRACTED`
- .applySnapshot() `EXTRACTED`
- .checkPack() `EXTRACTED`
- .offlineSnapshot() `EXTRACTED`
- .formatMeta() `EXTRACTED`
- .formatMetaParts() `EXTRACTED`
- .saveAll() `EXTRACTED`
- .find() `EXTRACTED`
- .notifyUpdatesAvailable() `EXTRACTED`
- .loadAll() `EXTRACTED`
- .save() `EXTRACTED`
- .resolveSizeBytes() `EXTRACTED`

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*