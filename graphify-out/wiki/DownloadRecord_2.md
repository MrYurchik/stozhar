# DownloadRecord

> God node · 41 connections · `core/download/src/main/kotlin/ua/stozhar/core/download/DownloadRecord.kt`

**Community:** [DownloadRecord](DownloadRecord.md)

## Connections by Relation

### calls
- .installPack() `INFERRED`
- .`loads entries storage and reacts to download updates`() `EXTRACTED`
- .`merges installed pack with available update and disk size`() `INFERRED`
- .`downloading and paused actions match lifecycle state`() `INFERRED`
- .`record progress fraction tolerates unknown and zero totals`() `INFERRED`
- .`record survives a round trip through the room entity`() `INFERRED`

### contains
- DownloadRecord.kt `EXTRACTED`

### method
- .toSpec() `EXTRACTED`

### references
- .run() `EXTRACTED`
- .persistOutcome() `EXTRACTED`
- .runDownload() `EXTRACTED`
- .find() `EXTRACTED`
- .upsert() `EXTRACTED`
- .mapItems() `EXTRACTED`
- .resultNotification() `EXTRACTED`
- .foregroundInfo() `EXTRACTED`
- .progressNotification() `EXTRACTED`
- .finish() `EXTRACTED`
- .notifyFinished() `EXTRACTED`
- fromSpec() `EXTRACTED`
- .onState() `EXTRACTED`
- .observe() `EXTRACTED`
- toRecord() `EXTRACTED`
- .observe() `EXTRACTED`
- .observeAll() `EXTRACTED`
- .observe() `EXTRACTED`
- .observeAll() `EXTRACTED`
- .onProgress() `EXTRACTED`

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*