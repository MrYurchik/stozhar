# FakePacksGateway

> God node · 29 connections · `feature/packs/src/test/kotlin/ua/stozhar/feature/packs/PacksViewModelTest.kt`

**Community:** [FakePacksGateway](FakePacksGateway.md)

## Connections by Relation

### calls
- .`checkForUpdates maps found and offline summaries`() `EXTRACTED`
- .`download and update failures propagate error code`() `EXTRACTED`
- .`loads entries storage and reacts to download updates`() `EXTRACTED`
- .`offline download surfaces offline message`() `EXTRACTED`
- .`wifi only toggle persists through gateway`() `EXTRACTED`
- .`registry failure sets loadFailed and retry recovers`() `EXTRACTED`
- .`delete confirmation deletes pack and refreshes storage`() `EXTRACTED`
- .`empty registry sets empty state`() `EXTRACTED`

### contains
- PacksViewModelTest.kt `EXTRACTED`

### implements
- [PacksGateway](PacksGateway.md) `EXTRACTED`

### method
- .downloadPack() `EXTRACTED`
- .loadEntries() `EXTRACTED`
- .observeDownloads() `EXTRACTED`
- .observeUpdates() `EXTRACTED`
- .storageStats() `EXTRACTED`
- .updatePack() `EXTRACTED`
- .checkForUpdates() `EXTRACTED`
- .deletePack() `EXTRACTED`
- .setWifiOnly() `EXTRACTED`
- .cancelDownload() `EXTRACTED`
- .isOffline() `EXTRACTED`
- .isWifiOnly() `EXTRACTED`
- .pausePack() `EXTRACTED`
- .resumePack() `EXTRACTED`
- .retryPack() `EXTRACTED`

### references
- PackActionResult `EXTRACTED`
- [UpdateCheckSummary](UpdateCheckSummary.md) `EXTRACTED`
- .newViewModel() `EXTRACTED`
- Boolean `EXTRACTED`

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*