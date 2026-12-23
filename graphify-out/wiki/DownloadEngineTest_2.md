# DownloadEngineTest

> God node · 39 connections · `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`

**Community:** [DownloadEngineTest](DownloadEngineTest.md)

## Connections by Relation

### contains
- DownloadEngineTest.kt `EXTRACTED`

### method
- .engine() `EXTRACTED`
- .spec() `EXTRACTED`
- .policy() `EXTRACTED`
- .targetFile() `EXTRACTED`
- .partFile() `EXTRACTED`
- .ok() `EXTRACTED`
- .partial() `EXTRACTED`
- .`pauses mid-transfer keeps the part file and resumes in a new engine instance`() `EXTRACTED`
- .`cancellation keeps the part file so the next run resumes`() `EXTRACTED`
- .`rejects a corrupt zip when no checksum is available`() `EXTRACTED`
- .retryPolicy() `EXTRACTED`
- .`checksum mismatch keeps the old version intact when attempts are exhausted`() `EXTRACTED`
- .`counts existing part bytes against the free space requirement`() `EXTRACTED`
- .`downloads verifies and atomically installs a fresh file`() `EXTRACTED`
- .`installs a zip payload with size and open check when no checksum is published`() `EXTRACTED`
- .`oversized part file is discarded before downloading`() `EXTRACTED`
- .`rejects a response whose announced size differs from the expected version size`() `EXTRACTED`
- .`restarts cleanly when the server ignores the range and answers 200`() `EXTRACTED`
- .`restarts from zero when the server rejects the range with 416`() `EXTRACTED`
- .`resumes from an existing part file after a process kill`() `EXTRACTED`

### references
- DownloadStorage `EXTRACTED`
- File `EXTRACTED`
- MockWebServer `EXTRACTED`

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*