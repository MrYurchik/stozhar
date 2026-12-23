# Sources Module (`:core:sources`)

`:core:sources` holds the bundled source registry and the adapters that turn a
registry entry into the current version of a data pack. It implements the
"version check" half of the pack pipeline; downloading, resume and integrity
verification belong to `:core:download` (APP-203) and update scheduling to
APP-204.

## What ships in the module

| Path | Purpose |
|---|---|
| `src/main/assets/sources.json` | Bundled registry of every verified source from APP-201 (`docs/SOURCES.md`) |
| `SourceEntry.kt` | Typed entry model (`HttpFileEntry`, `KiwixEntry`, `HuggingFaceEntry`, `OverpassEntry`, `BundledEntry`) |
| `SourceRegistry.kt` | Public registry API: `parse`, `load(InputStream)`, `load(AssetManager)`, lookups by source id, pack id, source type and pack type |
| `SourceRegistryParser.kt` | Strict JSON decoding (unknown fields are errors) and duplicate-id validation |
| `SourceEntryFactory.kt` | Per-type field validation and construction of the `:core:model` `DataSource` |
| `HttpFileSourceAdapter.kt` | HTTP file adapter: `HEAD`, conditional requests, range fallback, mirrors |
| `KiwixCatalogAdapter.kt` | Kiwix OPDS catalogue adapter: newest matching ZIM, size, issue date, optional `.sha256` sidecar |
| `HuggingFaceAdapter.kt` | Hugging Face adapter: revision resolution, file size, LFS SHA-256, pinned resolve URL |
| `OverpassAdapter.kt` | Overpass adapter: endpoint failover, retry with backoff, data timestamp |
| `BundledSourceAdapter.kt` | Bundled-data adapter: version equals the application version |
| `SourceAdapters.kt` | Facade that dispatches `check(entry)` to the adapter for the entry type |

All entry types are built on the shared `:core:model` contracts (`DataSource`,
`PackVersion`, `PackType`, `SourceType`, `UpdateSignal`), so the registry never
introduces a second source model.

## `sources.json` schema

```json
{
  "schemaVersion": 1,
  "verifiedAt": "2026-12-23",
  "sources": [
    {
      "id": "mapsforge-map-ukraine",
      "packId": "map-ukraine",
      "packType": "MAP",
      "type": "HTTP_FILE",
      "updateSignal": "HTTP_ETAG",
      "url": "https://download.mapsforge.org/maps/v5/europe/ukraine.map",
      "mirrors": ["https://ftp-stud.hs-esslingen.de/.../ukraine.map"],
      "fileName": "ukraine.map",
      "expectedSizeBytes": 873985569,
      "license": "ODbL 1.0 (OpenStreetMap data)",
      "attribution": "Map data (c) OpenStreetMap contributors, ODbL"
    }
  ]
}
```

Common fields: `id` (source id), `packId` (data pack id), `packType`
(`PackType`), `type` (`SourceType`), `updateSignal` (`UpdateSignal`),
`license`, `attribution`. `schemaVersion` must equal `1`.

The bundled registry contains 28 entries:

- `HTTP_FILE` (18): map, POI, GeoNames `UA.zip` and the 15 BRouter tiles for
  Ukraine (sizes match APP-201; the tiles sum to 501,961,543 bytes). Map and
  POI carry the Esslingen mirror; POI uses `/pois/v5/europe/ukraine.poi`.
- `KIWIX_CATALOG` (5): `wikipedia_uk_medicine` (`mini`, `nopic`),
  `wikipedia_uk_top` (`mini`, `nopic`) and `wikipedia_uk_all` (`mini`), all
  selected from the `lang=ukr&category=wikipedia` catalogue with the checksum
  sidecar enabled.
- `HUGGING_FACE` (3): pinned, non-gated revisions of
  `Qwen/Qwen3-1.7B-GGUF` (`Q8_0`), `Qwen/Qwen3-4B-GGUF` (`Q4_K_M`) and
  `ggml-org/gemma-3-1b-it-GGUF` (`Q4_K_M`). Gated repositories are excluded
  because anonymous downloads return HTTP 401.
- `OVERPASS` (1): `overpass.openstreetmap.fr` primary with
  `ovp.dresel.systems` as fallback plus a small probe query.
- `BUNDLED` (1): verified guides inside the APK; its version is the app
  version.

Type-specific rules enforced by `SourceEntryFactory`:

- `HTTP_FILE` requires `url`; optional `mirrors`, `fileName`,
  `expectedSizeBytes`; `updateSignal` must be `HTTP_ETAG` or
  `HTTP_LAST_MODIFIED`.
- `KIWIX_CATALOG` requires `url` (catalogue URL) and `catalogName`; optional
  `flavour` and `checksumSidecar`; `updateSignal` must be `CATALOG_DATE`.
- `HUGGING_FACE` requires `repoId`, `revision` and `fileName`;
  `url` is derived as `https://huggingface.co/<repo>/resolve/<revision>/<file>`
  and must not be overridden; `updateSignal` must be `REVISION_SHA256`.
- `OVERPASS` requires a non-empty `endpoints` list and `probeQuery`; `url`
  defaults to the first endpoint and must match it; `updateSignal` must be
  `QUERY_DATE`.
- `BUNDLED` must not define a `url`; `updateSignal` must be `APP_VERSION`.

`expectedSizeBytes` is the size observed during APP-201 and is informational
only (for example for pack-set previews); adapters always report the live size
from the source when the source provides one.

## Adapter contract

```kotlin
interface SourceAdapter<E : SourceEntry> {
    suspend fun check(entry: E, installed: PackVersion? = null): SourceVersion
}
```

`SourceVersion` contains a `PackVersion` (`value`, `publishedAt`, `sizeBytes`,
`sha256`) plus the resolved download `url`, `fileName` and `mirrors`. The
version token `value` is an opaque identity; callers detect updates with
`PackVersion.differsFrom`. `installed` is the version currently on disk and is
used by adapters that support conditional requests. Failures surface as
`SourceCheckException` (an `IOException`, so download code can treat it as a
network error), carrying the offending `sourceId` and the last underlying
message.

### HTTP file

- Sends `HEAD` with an identifying `User-Agent`; if the server rejects `HEAD`
  (405/501), repeats the request as `GET` with `Range: bytes=0-0` and reads the
  total size from `Content-Range`.
- Version token: normalized `ETag` for `HTTP_ETAG` entries (weak `W/` prefix
  and quotes removed) or the `Last-Modified` header for `HTTP_LAST_MODIFIED`
  entries; the other validator is a fallback. A response without either
  validator is an error.
- Size: `Content-Length` (or `Content-Range` total). Publication date:
  `Last-Modified` parsed as RFC 1123.
- Conditional check: with `installed`, sends `If-None-Match` (quoted installed
  ETag) or `If-Modified-Since` (when the installed token is a valid HTTP date).
  HTTP 304 returns the installed version unchanged.
- Mirrors are tried in order on I/O errors or non-success statuses; the result
  reports the URL that answered.

### Kiwix catalogue

- Fetches the OPDS Atom feed (redirects followed by OkHttp), parses entries
  with a namespace-aware DOM parser (DOCTYPE and external entity resolution are
  disabled where the platform supports it), and selects the entry whose
  `<name>` and `<flavour>` match the registry, preferring the newest
  `<dc:issued>` (falling back to `<updated>`).
- Version token: the ZIM file name (it embeds the snapshot date); size: the
  acquisition link `length`; publication date: `<dc:issued>`/`<updated>`.
- Relative acquisition links are resolved against the catalogue URL.
- When `checksumSidecar` is set, the adapter reads `<zim-url>.sha256`; the
  sidecar is optional metadata, so a missing or malformed sidecar leaves
  `sha256` empty instead of failing the check.
- The `.zim` extension and Media Type `application/x-zim` are not hardcoded
  into the selection logic beyond the link filter (`rel` contains
  `acquisition` or `type` is `application/x-zim`).

### Hugging Face

- `GET /api/models/<repo>/revision/<revision>` resolves the configured
  revision (commit SHA or branch/tag) to a commit `sha` and `lastModified`.
- `GET /api/models/<repo>/tree/<sha>` finds the configured file and reads its
  size and, for LFS files, `lfs.oid` (SHA-256).
- Version token: resolved commit SHA; checksum: lowercase LFS SHA-256 (absent
  for non-LFS files); size: LFS size or regular file size.
- Download URL pins the resolved commit: `<base>/<repo>/resolve/<sha>/<file>`.
- The API base URL is injectable for tests; production uses
  `https://huggingface.co/`.

### Overpass

- POSTs `data=<probeQuery>` as `application/x-www-form-urlencoded` with an
  identifying `User-Agent` and `Accept: application/json`.
- Version token: `osm3s.timestamp_osm_base` from the response, with the parsed
  instant as `publishedAt`. Overpass has no file size or checksum, so those
  fields stay empty.
- Each endpoint is tried in order. Retryable failures (I/O errors, HTTP 429,
  HTTP 5xx, or a 200 response that is not valid Overpass JSON) are retried up
  to `maxAttemptsPerEndpoint` (default 2) with exponential backoff; permanent
  client errors (other 4xx) skip straight to the next endpoint. The probe query
  is deliberately small; per-oblast POI queries built by APP-303 reuse the
  endpoints and User-Agent rules from `docs/SOURCES.md`.
- Backoff sleeper and retry parameters are injectable so tests never sleep.

### Bundled

- No network call: returns `PackVersion(value = appVersion)` from the injected
  version provider. A blank app version is rejected.

## Usage

```kotlin
val registry = SourceRegistry.load(context.assets)
val adapters =
    SourceAdapters.create(
        client = okHttpClient,
        userAgent = "Stozhar/$versionName (Android)",
        appVersionProvider = { versionName },
    )
val entry = registry.byPackId("map-ukraine") ?: error("missing map entry")
val latest = adapters.check(entry, installed = dataPack.installedVersion)
```

## Dependencies

- `org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0` (Apache-2.0) for
  strict JSON parsing of `sources.json` and API responses.
- `com.squareup.okhttp3:mockwebserver3:5.5.1` (Apache-2.0) is test-only.

Both are GPLv3-compatible. OkHttp, coroutines and XML parsing
(`javax.xml.parsers`) were already available in the module or the Android
platform.

## Tests

58 JVM unit tests in `core/sources/src/test` cover the registry, every entry
type and all four network adapters with MockWebServer:

- `SourceRegistryTest`: bundled registry content against the APP-201 report
  (paths, mirrors, pinned revisions, BRouter tile sum), lookup helpers, strict
  parsing and every validation error path, plus direct entry invariants.
- `HttpFileSourceAdapterTest`: ETag and Last-Modified tokens, weak ETag
  normalization, size and date parsing, conditional 304 handling, mirror
  failover, `HEAD` 405 range fallback and error reporting.
- `KiwixCatalogAdapterTest`: name/flavour selection, newest snapshot, sidecar
  checksum success/missing/malformed, relative links, XML and HTTP errors.
- `HuggingFaceAdapterTest`: revision resolution, pinned resolve URL, size and
  LFS checksum, non-LFS files, gated 401, missing file and malformed JSON.
- `OverpassAdapterTest`: probe POST format, timestamp version, retry/backoff
  and endpoint failover, permanent errors, malformed payloads and remarks.
- `SourceAdaptersTest`: facade dispatch and the bundled app-version adapter.

The tests read `src/main/assets/sources.json` directly, so the bundled file is
verified in the same run. Running `./scripts/check.sh` also exercises
`assembleDebug`, which packages the asset into the library.

## See also

- [data-sources.md](data-sources.md) — verified URLs, sizes, licenses, policies
- [domain-model.md](domain-model.md) — `DataSource`, `PackVersion`, `DataPack`
- [architecture.md](architecture.md) — module boundaries and download pipeline
