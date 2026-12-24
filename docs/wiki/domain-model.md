# Shared Domain Contracts

`:core:model` is a pure Kotlin/JVM module with zero third-party runtime
dependencies: no Android, Compose or external libraries on the runtime
classpath (`libs.junit` is test-only). It defines the contracts shared by
`:core:*` and `:feature:*` modules so that storage, sources, downloads, maps
and guides agree on the same types.

Package: `ua.stozhar.core.model`.

## Packs and versions

- **`DataPack`** — a logical unit of downloadable offline data.
  Fields: `id`, `type`, `source`, `state`, `installedVersion`,
  `availableVersion`, `downloadedBytes`, `totalBytes`, `localPath`,
  `errorMessage`.
  - `type` is a `PackType`: `MAP`, `POI`, `SETTLEMENTS`, `ROUTES`,
    `WIKIPEDIA`, `AI_MODEL`, `GUIDES`, `OTHER`.
  - `installedVersion` is the version usable on disk and is kept while an
    update downloads; `availableVersion` is the latest version reported by the
    source.
  - `updateAvailable` is derived: it is true when both versions exist and
    their identities differ.
  - Invariants: non-blank `id`, non-negative bytes, downloaded bytes never
    exceed known total bytes, `NOT_INSTALLED` has no installed version,
    `INSTALLED` requires an installed version, `FAILED` requires an error
    message.
- **`PackVersion`** — a version reported by a source.
  Fields: `value` (opaque identity such as ETag, revision, catalog or query
  date), `publishedAt`, `sizeBytes`, optional `sha256`.
  `sha256` must be 64 hexadecimal characters. `differsFrom` compares `value`
  only, because version ordering is source-specific.
- **`PackState`** — local lifecycle enum:
  `NOT_INSTALLED`, `QUEUED`, `DOWNLOADING`, `PAUSED`, `VERIFYING`,
  `INSTALLED`, `FAILED`.
  `DOWNLOADING`, `PAUSED`, `VERIFYING` and `FAILED` may coexist with an
  installed version: a failed update leaves the previous version intact and
  the pack reports `updateAvailable`.

## Sources and POI

- **`DataSource`** — description of an external source.
  Fields: `id`, `type` (`SourceType`: `HTTP_FILE`, `KIWIX_CATALOG`,
  `HUGGING_FACE`, `OVERPASS`, `BUNDLED`), optional `url`, `updateSignal`
  (`UpdateSignal`: `HTTP_LAST_MODIFIED`, `HTTP_ETAG`, `CATALOG_DATE`,
  `REVISION_SHA256`, `QUERY_DATE`, `APP_VERSION`), optional `license` and
  `attribution`. Remote source types require a non-blank `url`; `BUNDLED`
  sources (verified guides inside the APK) may omit it.
- **`GeoPoint`** — a validated WGS84 latitude/longitude pair.
  Latitudes must be finite and within `[-90, 90]`, longitudes within
  `[-180, 180]`; invalid values throw `IllegalArgumentException`.
  `isValidLatitude`, `isValidLongitude` and `ofOrNull` support parsing
  external data without exceptions.
- **`MgrsCoordinate` / `MgrsConverter`** — pure Kotlin WGS84 <-> MGRS
  converter, UTM zone calculator (with Norway/Svalbard exceptions), and
  WGS84 decimal/DMS formatter and parser (accepts decimal degrees or DMS
  input, e.g. `50.45010, 30.52340` or `50°27′00.4″N 30°31′24.2″E`).
  Supports latitude bands `C..X` (`[-80, 84)`), precision `0..5`, and zero
  external dependencies. Decoding wraps cell-centre longitudes into
  `[-180, 180)` for zone 1/60 antimeridian cells, bounds row-cycle candidates
  to the encoded hemisphere's valid UTM northing range (rejecting diverged
  near-pole footprints), and rejects cycles that fall outside the encoded
  latitude band.
- **`Poi`** — a point of interest.
  Fields: `id`, `name`, `category`, `location`, optional `sourceId`,
  `address`, `phone`, `openingHours`.
  `name` may be empty when the source has no name; the UI resolves a
  localized label from string resources by `category`.
  `sourceId` references a `DataSource.id`; `category` is a `PoiCategory`:
  `HOSPITAL`, `PHARMACY`, `DRINKING_WATER`, `FUEL`, `POLICE`, `DSNS`,
  `SHELTER`, `OTHER`.

## Device and guides

- **`DeviceProfile`** — snapshot used for pack and AI model recommendations.
  Fields: `totalRamBytes`, `availableRamBytes`, `abi`, `cpuFeatures`,
  `freeStorageBytes`, optional `totalStorageBytes`, `androidSdkInt`,
  optional `androidRelease`.
  `Abi` lists `ARM64_V8A`, `ARMEABI_V7A`, `X86_64`, `X86`, `UNKNOWN` and maps
  Android ABI names via `Abi.fromAndroidName` (unknown names fall back to
  `UNKNOWN`).
- **`GuideDomain`** — knowledge domain of a verified guide and RAG chunk:
  `MEDICINE`, `SURVIVAL`, `SAFETY`, `GENERAL`.
  Each value has a stable metadata/index `key` (`medicine`, `survival`,
  `safety`, `general`) accepted by `GuideDomain.fromKey`.
- **`PowerSavePolicy`** — shared battery saver mode (APP-504) values:
  normal GPS cadence `2_000 ms` / `5 m`, battery-saver cadence `10_000 ms` /
  `20 m`, the local-AI block message and helpers `gpsIntervalMillis`,
  `gpsMinDistanceMeters`, `gpsIntervalSeconds`. Consumers are the map GPS
  source, the Tools battery screen, `:core:llm` and the app shell.

## Tests and boundaries

Unit tests in `core/model/src/test/kotlin/ua/stozhar/core/model/` cover
validation, derived properties, enum keys and the 3/4/6/8/12 GB RAM device
profiles. The module uses only Kotlin stdlib and `java.time`; it has no
Android or UI imports. `:core:model` is a shared file changed by one task at a
time, per the parallel-work rules in `AGENTS.md`.

## See also

- [architecture.md](architecture.md) — module layout and dependency rules
- [device-profile.md](device-profile.md) — `:core:device` capability profiler
- [data-sources.md](data-sources.md) — source landscape and update signals
- [guides-policy.md](guides-policy.md) — guide metadata and statuses
