# Downloads Module (`:core:download`)

`:core:download` is the resumable, integrity-checked and atomic pack
downloader. It implements the "download" half of the pack pipeline: it takes a
resolved URL/version from `:core:sources`, transfers bytes into a `.part` file,
verifies them, and atomically replaces the installed file. Persistent download
state lives in the `downloads` table of `:core:database`
(see [database.md](database.md)).

Acceptance scope (APP-203): WorkManager foreground-safe worker with pause,
resume, retry, free-space check, Wi-Fi-only toggle, notifications, `.part`
temporary files, atomic replacement, SHA-256 or size+open verification.
Resume works after process death and a failed update leaves the old version
intact.

## What ships in the module

| Path | Purpose |
|---|---|
| `DownloadSpec.kt` | Immutable request: pack id, source id, URL + mirrors, file name, version, optional `If-Range` validator, expected SHA-256 and size. Validates ids/file names so they cannot escape the pack directory |
| `DownloadRecord.kt` | Durable record mirroring a `downloads` row (state, byte counters, error code, attempts, timestamps) |
| `DownloadResult.kt` | `DownloadResult` (`Completed`/`Paused`/`Failed`) and `DownloadFailure` hierarchy with stable machine-readable codes |
| `DownloadPolicy.kt` | `DownloadPolicy` (Wi-Fi-only, free-space headroom), `NetworkStatus`, `NetworkMonitor`, `NetworkGate`, `DownloadObserver`, `PauseControl` |
| `DownloadEngine.kt` | Resumable transfer engine + internal `TransferSession` (HTTP ranges, mirrors, retries, streaming to `.part`) |
| `DownloadStorage.kt` | Pack directory layout: `<root>/<packId>/<fileName>`, `.part`, `.old` |
| `AtomicReplace.kt` | `ATOMIC_MOVE` rename onto the target with a backup/restore fallback |
| `FileVerifier.kt` | `DefaultFileVerifier` (SHA-256 or size + open check), `Sha256Digest`, `FileOpenCheck` |
| `FreeSpace.kt` | `FreeSpaceChecker` / `FileFreeSpaceChecker` (`File.usableSpace`) |
| `RetryPolicy.kt` | Bounded attempts with exponential backoff |
| `DownloadStore.kt` / `RoomDownloadStore.kt` | Store interface + Room-backed implementation and entity mapping |
| `DownloadRunner.kt` | Runs a record through the engine and persists every state/progress transition |
| `DownloadSettings.kt` | Wi-Fi-only toggle persisted in `SharedPreferences` (default on) |
| `AndroidNetworkMonitor.kt` | `ConnectivityManager`-backed `NetworkMonitor` |
| `DownloadNotifications.kt` | Channel, ongoing foreground progress and result notifications (Ukrainian strings from `res/values/strings.xml`) |
| `DownloadWorker.kt` | `CoroutineWorker` + `DownloadWork` request builder (unique work per pack, network constraint, backoff) |
| `DownloadRuntime.kt` | Process-wide dependencies (engine, store, settings, notifications, update checker, running pause controls) |
| `DownloadCoordinator.kt` | Public API for the packs screen: `enqueue`, `pause`, `resume`, `retry`, `cancel`, `observe`, `setWifiOnly` |
| `PackUpdateInfo.kt` | Update check models: `PackUpdateStatus`, `PackUpdateInfo` (with `toDownloadSpec()`), `UpdateCheckSummary`, `UpdateCheckPolicy` (no auto-download by default) |
| `UpdateCheckStore.kt` | `UpdateCheckStore` interface + `SharedPreferencesUpdateCheckStore` for persisting snapshots without a Room migration |
| `PackUpdateChecker.kt` | Delegates metadata checks to `:core:sources` (`HEAD` / conditional ETag / Last-Modified), compares with installed versions, never auto-downloads |
| `UpdateCheckFormatter.kt` | Formats Ukrainian status labels (`update_status_available`, `update_status_up_to_date`, `update_status_failed`), dates (`dd.MM.yyyy`) and byte sizes (binary JVM helper vs decimal `Formatter.formatShortFileSize`) |
| `UpdateCheckWorker.kt` | `UpdateCheckWorker` + `UpdateCheckWork` for periodic (daily, unmetered by default) and manual one-time WorkManager update checks |

Dependencies: `:core:model`, `:core:database`, `:core:sources`, OkHttp, WorkManager
(`work-runtime-ktx`), `androidx.core-ktx`, coroutines. All are GPLv3-compatible
(Apache-2.0 / MIT). MockWebServer is test-only.

## State machine

The `downloads` row uses the shared `PackState` enum:

```text
QUEUED -> DOWNLOADING -> VERIFYING -> INSTALLED
              |              |
              v              v
           PAUSED          FAILED (retryable or final)
```

- `PAUSED` and `FAILED` never delete or modify the installed target file.
- `errorCode` stores `DownloadFailure.code`: `insufficient_space`,
  `wifi_required`, `no_network`, `http_<status>`, `integrity_failed`,
  `io_error`, `storage_error`. The UI maps the code to a Ukrainian string, so
  the database holds no user-facing text.
- `downloadedBytes` is checkpointed at most every 250 ms during a transfer and
  on every state change; `totalBytes` uses `COALESCE` updates so a response
  without a size never erases a known total.

## Transfer, resume and failure behaviour

- **Temporary file**: bytes always go to `<fileName>.part` in the same
  directory as the target. `Content-Length` / `Content-Range` size is compared
  with `DownloadSpec.expectedSizeBytes`; a mismatch through `Content-Range`
  fails as `integrity_failed` without touching the target.
- **Resume**: an existing `.part` file resumes with `Range: bytes=<n>-` and
  `If-Range: <validator>` (quoted ETag or HTTP date). The response must be
  HTTP 206 with a matching `Content-Range` start; `Content-Range` total is
  learned as the download size.
- **Restart from zero**: HTTP 200 on a resumed request (the server ignored the
  range or the resource changed), HTTP 416, a malformed/mismatched
  `Content-Range`, or a `.part` file larger than the expected size all discard
  the partial file and restart cleanly. A 416 restart is attempted once per
  candidate URL.
- **Mirrors**: primary URL first, then `spec.mirrors`. Network errors, HTTP
  408/429/5xx move to the next mirror within the same attempt; other HTTP
  client errors skip to the next mirror and are only reported as non-retryable
  when every candidate fails. Storage, free-space and integrity failures stop
  mirror failover immediately.
- **Retries**: up to `RetryPolicy.maxAttempts` per engine run with exponential
  backoff (`initialDelayMs`, `backoffFactor`, `maxDelayMs`); sleeping is
  injected for tests. Truncated transfers keep the `.part` file and resume on
  the next attempt. Checksum/size verification failures delete the corrupt
  `.part` and retry as a fresh download.
- **Free space**: before the transfer the volume needs the remaining bytes
  plus `DownloadPolicy.requiredHeadroomBytes` (default 32 MiB). The check
  counts bytes already in `.part`, repeats when the server announces the size,
  and re-checks every 4 MiB while streaming. Insufficient space is a
  non-retryable `insufficient_space` failure.
- **Integrity**: when `DownloadSpec.expectedSha256` is set, the streaming
  SHA-256 must match (case-insensitive) and, if known, the size must match.
  Otherwise the size must match `expectedSizeBytes` and `FileOpenCheck` must
  be able to open the file: head and tail are read, and ZIP payloads (Mapsforge
  maps, zipped GeoNames/BRouter archives) are opened with `ZipFile` so a
  truncated central directory is detected. A verified file is moved into place
  with `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)`; when the file system
  does not support atomic moves, the old file is staged as `<fileName>.old`,
  the new file moved in, and the backup removed (restored if the move fails).
- **Failure isolation**: nothing before the final rename touches the target
  file, so an interrupted, failed or paused update leaves the previously
  installed version intact.
- **Pause**: `PauseControl.requestPause()` flips a flag and cancels the
  in-flight OkHttp call; the engine stops at the next chunk boundary, flushes
  and `fd.sync()`s the `.part` file and reports `Paused`. Coroutine
  cancellation (WorkManager cancel or process death) also leaves the `.part`
  file on disk, and a new engine instance in a fresh process resumes from its
  size.
- **Wi-Fi-only toggle**: `DownloadSettings.wifiOnly` (default `true`) drives
  both the WorkManager `NetworkType.UNMETERED`/`CONNECTED` constraint and the
  in-engine `NetworkGate` check (`wifi_required` / `no_network`). An unmetered
  non-cellular connection counts as Wi-Fi so free hotspots are never blocked.

## Update checker (APP-204)

`PackUpdateChecker` checks installed packs for upstream updates using
lightweight metadata requests via `:core:sources` (`HEAD`, conditional
`ETag` / `Last-Modified`, Kiwix OPDS feed, Hugging Face API, Overpass probe).
It never downloads large pack payloads or enqueues `DownloadWork` on its own.

- **Storage**: `SharedPreferencesUpdateCheckStore` persists snapshots under
  flat `pack:<packId>:<field>` keys in `stozhar_pack_updates` so arbitrary
  ETags, URLs and version tokens need no custom escaping. All read-modify-write
  updates and `MutableStateFlow` emissions in `saveAll()` and `delete()` are
  serialized behind an internal lock so concurrent periodic, manual and direct
  checks cannot drop `pack_ids` or clobber newer snapshots.
- **WorkManager scheduling**: `UpdateCheckWork` defines two unique work names
  (`stozhar-update-check-periodic` and `stozhar-update-check-manual`) sharing
  tag `stozhar_update_check`. Periodic checks run daily with
  `NetworkType.UNMETERED` by default (`UpdateCheckPolicy.wifiOnlyForPeriodic`).
  Both periodic and manual requests configure exponential backoff (30 s);
  `UpdateCheckWorker.doWork()` retries transient online failures up to
  `MAX_RETRY_ATTEMPTS` (3) and returns summary output data once succeeded,
  offline-skipped, or exhausted. When updates are found, it posts a single
  notification referencing `R.string.update_notification_title`.
- **Failure preservation (UI contract for APP-205)**: when a transient error
  (`SourceCheckException` or `IOException`) occurs for a pack that already has
  a previously discovered `availableVersionValue` different from the installed
  version, `PackUpdateChecker` keeps `status = UPDATE_AVAILABLE` (so
  `updateAvailable` stays `true` and `R.string.update_status_available` stays
  visible with the preserved date/size metadata) while setting `errorCode` to
  the failure code. `UpdateCheckSummary.failures` includes every snapshot with
  a non-null `errorCode`. When offline with no prior snapshot, the checker
  records `status = FAILED`, `installedVersionValue`, and `errorCode = no_network`.
- **Handoff to `DownloadCoordinator` (APP-205)**: call
  `PackUpdateInfo.toDownloadSpec(validator = ...)` when the user explicitly
  starts an update. `validator` is sent verbatim as HTTP `If-Range` on resume,
  so `sanitizeHttpIfRangeValidator()` accepts only a quoted strong `ETag`
  (RFC 9110 §13.1.5) or a valid RFC 1123 HTTP date. Unquoted ETags, weak
  ETags (`W/"..."`), Kiwix ZIM filenames, Hugging Face commit SHAs and
  Overpass ISO timestamps yield `validator = null` so resume safely omits
  `If-Range`.
- **Policy & lookups**: `UpdateCheckPolicy.autoDownloadEnabled` defaults to
  `false` and is reserved for future settings/UI gating; neither
  `PackUpdateChecker` nor `UpdateCheckWorker` auto-enqueues downloads.
  `findInstalledPackIds()` currently checks each registry entry with
  `downloadStore.find()` because `DownloadStore` has no bulk read API.

## WorkManager integration

`DownloadWork.request(packId, wifiOnly)` builds a unique one-time request named
`stozhar-download-<packId>` with the network constraint and exponential backoff
(30 s). `DownloadWorker`:

1. Reads the `downloads` row by `packId` (input data carries only the pack id).
2. Promotes itself to a foreground worker with a `dataSync` `ForegroundInfo`;
   Android's `SystemForegroundService` is declared with
   `foregroundServiceType="dataSync"` in the module manifest together with
   `FOREGROUND_SERVICE_DATA_SYNC`. If the platform refuses promotion (background
   start restrictions), the worker logs a warning and continues in the
   background instead of crashing.
3. Runs `DownloadRunner` with `PauseControl` registered in `DownloadRuntime`,
   refreshing the progress notification at most once per second and publishing
   byte progress through `setProgress`.
4. Maps the outcome: `Installed` → `Result.success()` and a completion
   notification; `Paused` → `Result.success()` (the row stays `PAUSED`);
   `Failed` → `Result.retry()` while the failure is retryable and
   `runAttemptCount + 1 < 3`, otherwise `Result.failure(errorCode)`.

`DownloadCoordinator` is the single entry point for the future packs screen
(APP-205): `enqueue` stores a queued record, deletes a stale `.part` when the
spec changed, and replaces the unique work; `pause` requests the cooperative
pause, cancels the work and marks the row `PAUSED`; `resume`/`retry` requeue
the same work with `REPLACE` (a cancelled pause can never swallow a resume);
`cancel` removes the work, `.part` file and row;
`observe`/`observeAll` expose Flow-based state from Room.

## Notifications

`DownloadNotifications` creates the `stozhar_downloads` channel
(`IMPORTANCE_LOW`, no badge). Progress uses an ongoing notification updated
via `setForeground`; completion, failure and pause use a separate result
notification guarded by the `POST_NOTIFICATIONS` runtime permission on Android
13+. All texts are Ukrainian resources in
`core/download/src/main/res/values/strings.xml`.

## Usage

```kotlin
val runtime = DownloadRuntime.from(context)
val coordinator = DownloadCoordinator(context, runtime)

val spec =
    DownloadSpec
        .fromVersion(
            packId = "map-ukraine",
            sourceId = "mapsforge-map-ukraine",
            url = latest.url!!,
            fileName = "ukraine.map",
            version = latest.version,
        ).copy(
            mirrors = latest.mirrors,
            validator = "\"${latest.version.value}\"",
        )
coordinator.setWifiOnly(true)
coordinator.enqueue(spec)
coordinator.observe("map-ukraine").collect { record -> render(record) }
```

## Tests

`./gradlew :core:download:testDebugUnitTest` runs JVM tests against
MockWebServer and temporary directories (no device required):

- `DownloadEngineTest` — fresh install, size+open check, resume after process
  kill (`Range` + `If-Range`, new engine instance), 200/416 restart, oversized
  `.part`, retry/backoff, retry exhaustion, non-retryable client error, mirror
  failover, free-space check (including `.part` accounting), Wi-Fi-only and
  network gates, pause mid-transfer then resume, cancellation then resume,
  checksum-mismatch retry, checksum/size/truncated/zip failures keeping the old
  version intact.
- `DownloadRunnerTest` — persisted state transitions and error codes with an
  in-memory `DownloadStore`, pause + resume across "process death", failure
  keeping the installed version, insufficient space and Wi-Fi-only failures.
- `FileVerifierTest`, `AtomicReplaceTest`, `DownloadSpecTest`,
  `DownloadStorageTest`, `PolicyTest`, `RoomDownloadStoreMappingTest` — pure
  logic: validation, checksums, open check, atomic/staged replacement, path
  layout, retry math, network gate matrix, entity mapping.

Instrumented coverage lives in `:core:download` and `:core:database`:

- `DownloadResumeInstrumentedTest` (`:core:download:connectedDebugAndroidTest`)
  runs the production `RoomDownloadStore`, `DownloadEngine` and
  `DownloadRunner` on a device: it writes a partial `.part` file and a
  persisted `downloads` row, closes and reopens the database (simulating
  process death), resumes with an HTTP 206 `Range` response from a local
  MockWebServer, verifies the SHA-256 and installs the file.
- `StozharDatabaseMigrationTest` (`:core:database:connectedDebugAndroidTest`)
  covers the `downloads` table and migration 2→3.

## See also

- [sources-module.md](sources-module.md) — version tokens, sizes and checksums
  that feed `DownloadSpec`
- [database.md](database.md) — `downloads` table, DAO and migration 2→3
- [architecture.md](architecture.md) — module boundaries and offline pipeline
