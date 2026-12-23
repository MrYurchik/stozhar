# RecordingObserver

> God node · 28 connections · `core/download/src/test/kotlin/ua/stozhar/core/download/DownloadEngineTest.kt`

**Community:** [DownloadEngineTest](DownloadEngineTest.md)

## Connections by Relation

### calls
- .`pauses mid-transfer keeps the part file and resumes in a new engine instance`() `EXTRACTED`
- .`cancellation keeps the part file so the next run resumes`() `EXTRACTED`
- .`rejects a corrupt zip when no checksum is available`() `EXTRACTED`
- .`downloads verifies and atomically installs a fresh file`() `EXTRACTED`
- .`installs a zip payload with size and open check when no checksum is published`() `EXTRACTED`
- .`resumes from an existing part file after a process kill`() `EXTRACTED`
- .`restarts cleanly when the server ignores the range and answers 200`() `EXTRACTED`
- .`restarts from zero when the server rejects the range with 416`() `EXTRACTED`
- .`oversized part file is discarded before downloading`() `EXTRACTED`
- .`counts existing part bytes against the free space requirement`() `EXTRACTED`
- .`retries with a fresh download after a checksum mismatch`() `EXTRACTED`
- .`checksum mismatch keeps the old version intact when attempts are exhausted`() `EXTRACTED`
- .`truncated response keeps the old version intact and keeps the partial part for resume`() `EXTRACTED`
- .`rejects a response whose announced size differs from the expected version size`() `EXTRACTED`
- .`retries a transient server error with exponential backoff`() `EXTRACTED`
- .`fails with a retryable http status after exhausting attempts and keeps the old file`() `EXTRACTED`
- .`complete part file matching expected size is verified and installed without network`() `EXTRACTED`
- .`mirror failover continues when first mirror returns conflicting content length`() `EXTRACTED`
- .`does not retry a permanent client error`() `EXTRACTED`
- .`fails over to a mirror within one attempt`() `EXTRACTED`

### contains
- DownloadEngineTest.kt `EXTRACTED`

### implements
- DownloadObserver `EXTRACTED`

### method
- .onState() `EXTRACTED`
- .onProgress() `EXTRACTED`

### references
- Long `EXTRACTED`
- Unit `EXTRACTED`

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*