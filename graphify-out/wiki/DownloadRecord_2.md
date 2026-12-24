# DownloadRecord

> God node · 49 connections · `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRecord.kt`

**Community:** [DownloadStore](DownloadStore.md)

## Connections by Relation

### calls
- .installPack() `INFERRED`
- .`loads entries storage and reacts to download updates`() `EXTRACTED`
- .`uses live update size when available and excludes installed packs`() `INFERRED`
- .`merges installed pack with available update and disk size`() `INFERRED`
- .`all installed bundle requires zero extra storage`() `INFERRED`
- .`downloading and paused actions match lifecycle state`() `INFERRED`
- .`record progress fraction tolerates unknown and zero totals`() `INFERRED`
- .`record survives a round trip through the room entity`() `INFERRED`

### contains
- DownloadRecord.kt `EXTRACTED`

### method
- .toSpec() `EXTRACTED`

### references
- OnboardingViewModel `EXTRACTED`
- .run() `EXTRACTED`
- .persistOutcome() `EXTRACTED`
- .runDownload() `EXTRACTED`
- .find() `EXTRACTED`
- .upsert() `EXTRACTED`
- .mapItems() `EXTRACTED`
- .resultNotification() `EXTRACTED`
- .buildBundles() `EXTRACTED`
- .foregroundInfo() `EXTRACTED`
- .progressNotification() `EXTRACTED`
- .finish() `EXTRACTED`
- .applySnapshot() `EXTRACTED`
- .notifyFinished() `EXTRACTED`
- fromSpec() `EXTRACTED`
- .onState() `EXTRACTED`
- .observe() `EXTRACTED`
- toRecord() `EXTRACTED`
- .observe() `EXTRACTED`
- .observeAll() `EXTRACTED`

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*