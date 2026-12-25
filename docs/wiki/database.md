# Database (`:core:database`)

Offline storage for Stozhar: Room on top of the bundled SQLite driver, with
FTS5 full-text search and versioned migrations. The module depends only on
`:core:model`, so feature modules can use the DAOs without pulling in each
other.

## Stack

- **Room 2.8.5** (runtime, KTX, compiler via KSP).
- **`androidx.sqlite:sqlite-bundled`** (`BundledSQLiteDriver`): the database
  always opens through the SQLite build packaged with the app.
- **Exported schemas** in `core/database/schemas/` for migration tests and
  future upgrades.

### Why the bundled driver is mandatory

FTS5 is not compiled into the platform SQLite of every Android release: on the
API 37 emulator the framework SQLite fails `CREATE VIRTUAL TABLE ... USING fts5`
with `no such module: fts5`. `BundledSQLiteDriver` ships SQLite with FTS5
enabled for every ABI, so search works identically offline on every supported
device.

## Schema

`StozharDatabase` is the root `RoomDatabase`; `StozharDatabase.create(context)`
wires the driver, migrations and FTS callback; `StozharDatabase.builder(...)`
exposes the same configuration for callers that need a custom file name.

| Object | Kind | Purpose |
|---|---|---|
| `pois` | Room entity (`PoiEntity`) | Points of interest: `id`, `name`, `category`, `latitude`, `longitude`, `sourceId`, `address`, `phone`, `openingHours`, `nameSearchText` (apostrophe-folded name) |
| `pois_fts` | FTS5 virtual table | External content index over `pois.name`, `pois.address` and apostrophe-folded `pois.nameSearchText` |
| `pois_fts_after_insert`, `pois_fts_after_delete`, `pois_fts_after_update` | SQLite triggers | Keep `pois_fts` in sync with `pois` |
| `downloads` | Room entity (`DownloadEntity`) | Durable state of pack downloads: `packId` (PK), `sourceId`, `url`, `mirrors` (newline-separated), `fileName`, `versionValue`, `validator`, `expectedSha256`, `expectedSizeBytes`, `totalBytes`, `downloadedBytes`, `state` (`PackState`), `errorCode`, `attempts`, `updatedAt` |
| `guides` | Room entity (`GuideEntity`) | Offline emergency guides synced from `assets/guides/`: `id` (PK), `title`, `domain` (`GuideDomain`), `critical`, `sourceUrl`, `sourceDate`, `retrievedAt`, `sourceSha256`, `status`, `bodyMarkdown`, `assetFile` |
| `guides_fts` | FTS5 virtual table | External content index over `guides.title` and `guides.bodyMarkdown` |
| `guides_fts_after_insert`, `guides_fts_after_delete`, `guides_fts_after_update` | SQLite triggers | Keep `guides_fts` in sync with `guides` |
| `radio_frequencies` | Room entity (`RadioFrequencyEntity`) | Offline Ukrainian Radio directory synced from `assets/radio/frequencies.json`: `id` (PK), `oblastId`, `oblastName`, `oblastOrder`, `channelId`, `channelName`, `settlement`, `frequencyMhz`, `isOblastCenter`, `note`, `sortOrder` plus repeated source attribution columns (`sourcePublisher`, `sourceUrl`, `sourcePublishedAt`, `sourceModifiedAt`, `retrievedAt`, `sourceSnapshotSha256`) |
| `settlements` | Room entity (`SettlementEntity`) | Offline GeoNames UA populated places (`feature_class = 'P'`): `id` (PK, `geonameid`), `name`, `asciiName`, `searchText`, `latitude`, `longitude`, `featureCode`, `admin1Code`, `population`, `sourceId` |
| `settlements_fts` | FTS5 virtual table | External content index over `settlements.name` and apostrophe-folded `settlements.searchText` |
| `settlements_fts_after_insert`, `settlements_fts_after_delete`, `settlements_fts_after_update` | SQLite triggers | Keep `settlements_fts` in sync with `settlements` |
| `bookmarks` | Room entity (`BookmarkEntity`) | User-saved map bookmarks and GPX round-trip storage (schema v10): `id` (PK), `name`, `note`, `latitude`, `longitude`, `elevationMeters`, `category`, `symbol`, `colorHex`, `createdAtEpochMs`, `updatedAtEpochMs` |

`PoiEntity` mirrors the shared `Poi` contract from `:core:model`; `toEntity()`
and `toModel()` convert between the two. `PoiCategory` is stored by enum name
through `StozharTypeConverters`; unknown values read from newer data fall back
to `PoiCategory.OTHER` instead of failing. `PackState` is stored the same way
(unknown values fall back to `FAILED`), and `DownloadDao` exposes targeted
`UPDATE` queries (`updateState`, `updateProgress`, `updateAttempts`) so the
download worker and UI can observe the same row concurrently.

### Downloads table

`downloads` is the source of truth for the resumable downloader
(`:core:download`, see [downloads-module.md](downloads-module.md)). One row per
pack holds the resolved URL and mirrors, file name, version identity, optional
HTTP `If-Range` validator, expected checksum/size, byte counters, `PackState`
and the last machine-readable failure code. The row is rewritten by the worker
across process death; on restart the downloader combines the row with the size
of the `.part` file to continue with an HTTP `Range` request. The previously
installed file is not referenced by the row, so a paused or failed update
leaves it intact. `errorCode` is a stable code (`insufficient_space`,
`wifi_required`, `http_503`, `integrity_failed`, ...) rather than UI text; the
UI layer maps it to Ukrainian strings.

### FTS5 table and triggers

Room has no FTS5 entity annotation, so `pois_fts` and its triggers are created
with raw SQL from `PoiFts5Schema`:

```sql
CREATE VIRTUAL TABLE IF NOT EXISTS pois_fts USING fts5(
    name,
    address,
    nameSearchText,
    content='pois',
    content_rowid='rowid',
    tokenize='unicode61 remove_diacritics 1'
)
```

- `content='pois'` makes it an **external content** table: only the inverted
  index lives in `pois_fts`, while text is read from `pois` via `rowid`.
- `unicode61` tokenizes Cyrillic and Ukrainian text; `remove_diacritics 1`
  keeps Ukrainian-specific letters distinct instead of folding them into
  Russian equivalents.
- The triggers mirror inserts, updates and deletes into the index. Row updates
  must go through `PoiDao.upsert` (`@Upsert` issues an `UPDATE`), which fires
  the update trigger.

The DDL runs in three places:

1. `PoiFts5Callback.onCreate` on a fresh database file (v9+ schema).
2. `DatabaseMigrations.MIGRATION_1_2` calls `PoiFts5Schema.createLegacy()` on
   upgrade from version 1 (legacy `name`/`address` schema), followed by an
   FTS5 `'rebuild'` command that indexes rows written before the trigger
   existed.
3. `DatabaseMigrations.MIGRATION_8_9` calls `PoiFts5Schema.recreateAndRebuild()`
   to replace the legacy virtual table and triggers with the v9+ schema
   including `nameSearchText`, then rebuilds the index.

## Search

- `PoiDao` provides CRUD and two raw-query methods (`search`, `observeSearch`)
  because Room cannot validate FTS5 tables at compile time.
- `PoiSearch.query(text, limit)` builds the SQL. Results are joined back to
  `pois` and ordered by `bm25(pois_fts)`, then `name` and `id`.
- `FtsQuery.match(input)` quotes every term, drops terms without letters or
  digits, combines terms with implicit `AND` and turns the last term into a
  prefix query. User input cannot inject FTS5 operators or syntax errors.
- `PoiSearch.queryByName(text, limit)` filters strictly on `nameSearchText : (...)`
  (parenthesized so multi-term queries never leak into `address`) using
  `UkrainianTextNormalizer.nameOnlyFtsMatch`.
- `GeoNamesParser` resolves authoritative Ukrainian settlement display names from
  the bundled `ua_uk_names.tsv` lookup generated from GeoNames
  `alternateNamesV2.zip` (`isoLanguage=uk`, excluding historic/colloquial rows),
  falling back to `UA.txt` alternates only when absent, and restricts the
  non-Cyrillic alternate filter strictly to Latin characters.
- Blank or punctuation-only input returns `null` from `PoiSearch.query`; callers
  show an empty result instead of running SQL.

## Spatial queries, nearest POI and pack import

- `PoiDao.findInBounds(...)` returns stored POIs inside a WGS84 bounding box
  whose category is one of the requested enum names, ordered by squared degree
  offset from a center so SQL truncation keeps the closest candidates.
  `countBySource` and `deleteBySource` scope pack re-imports by provenance.
- `NearestPoiSearch` (`search/NearestPoiSearch.kt`) holds the pure Kotlin
  geodesic helpers: `haversineMeters`, `boundingBox` (latitude/longitude
  rectangle for a radius, cosine-scaled longitude and clamped poles) and
  `nearest` (category filter, optional max radius, deterministic ordering by
  distance then id). `GeoBounds` is the shared rectangle type.
- `MapsforgePoiPackReader` (`poi/MapsforgePoiPackReader.kt`) reads the offline
  Mapsforge v5 `ukraine.poi` pack with `BundledSQLiteDriver` opened read-only
  (`SQLITE_OPEN_READONLY`): it resolves pack category ids by English names in
  `poi_categories`, joins `poi_category_map`, `poi_data` and the `poi_index`
  R-Tree, and maps tags through `PoiTagMapper` (`poi/PoiTagMapper.kt`), which
  parses `\r`-separated `key=value` tags into categories, names, addresses,
  phones and opening hours.
- The pack is imported into `pois` once per pack version (marker file owned by
  `:feature:map`), so `PoiSearch`/`pois_fts` can search the same rows offline.
  Unit tests cover distance/ranking on Kyiv test coordinates; the instrumented
  `PoiRepositoryTest` exercises the real bundled SQLite driver and Room path.

## Migrations

Schema history:

| Version | Changes |
|---|---|
| 1 | `pois` table |
| 2 | `pois_fts` FTS5 virtual table, sync triggers, index rebuild |
| 3 | `downloads` table for the resumable downloader (`DownloadEntity`, `DownloadDao`) |
| 4 | `guides` table and `guides_fts` FTS5 virtual table with sync triggers (`GuideEntity`, `GuideDao`, `GuideSearch`, `GuideFts5Schema`) |
| 5 | `radio_frequencies` table for the offline regional radio directory (`RadioFrequencyEntity`, `RadioFrequencyDao`) |
| 6 | `rag_chunks` table, secondary indexes (`sourceId`, `domain`) and `rag_chunks_fts` FTS5 virtual table with sync triggers (`RagChunkEntity`, `RagChunkDao`, `RagChunkSearch`, `RagChunkFts5Schema`) |
| 7 | `shelters` and `shelter_sync_state` tables for the CP-3 approved open-data shelters map layer (`ShelterEntity`, `ShelterSyncStateEntity`, `ShelterDao`) |
| 8 | `settlements` table and `settlements_fts` FTS5 virtual table with sync triggers (`SettlementEntity`, `SettlementDao`, `SettlementSearch`, `SettlementFts5Schema`, `GeoNamesParser`, `UkrainianTextNormalizer`) for offline place search |
| 9 | `pois.nameSearchText` apostrophe-folded column and recreated `pois_fts` index (`MIGRATION_8_9`, `PoiFts5Schema.recreateAndRebuild`) for parenthesized, apostrophe-insensitive POI name-only search across U+0027, U+2019, U+02BC and omitted apostrophes |

Migrations are defined in `DatabaseMigrations` and passed to Room through
`DatabaseMigrations.ALL`. Exported versions are committed under
`core/database/schemas/ua.stozhar.core.database.StozharDatabase/<version>.json`
and packaged as `androidTest` assets for `MigrationTestHelper`.

To change the schema:

1. Update entities/DAOs.
2. Bump `StozharDatabase.VERSION`.
3. Add a `Migration` to `DatabaseMigrations` (create or alter Room tables, and
   create/rebuild any FTS5 tables with `PoiFts5Schema`-style SQL).
4. Add the new schema JSON by building the module
   (`./gradlew :core:database:kspDebugKotlin`).
5. Extend `StozharDatabaseMigrationTest` to run the new migration and assert
   data and FTS5 search survive the upgrade.

## Tests

```bash
# JVM unit tests: FTS5 query escaping, entity/model mapping
./gradlew :core:database:testDebugUnitTest

# Instrumented tests on a running emulator or device
ANDROID_SERIAL=emulator-5554 ./gradlew :core:database:connectedDebugAndroidTest
```

- `PoiFts5SearchTest` opens a real database file through
  `StozharDatabase.create` (production path) and checks Ukrainian POI search
  by name and address, prefix and case-insensitive matching, multi-term AND,
  BM25 results, operator/injection escaping, update/delete trigger sync,
  persistence across reopen and the `observeSearch` Flow.
- `StozharDatabaseMigrationTest` creates a version 1 database from the exported
  schema with `BundledSQLiteDriver`, inserts a Ukrainian POI, runs all
  migrations and checks that FTS5 search finds both backfilled and newly
  inserted rows. A second case upgrades from the exported version 2 schema to
  the current version, asserts an existing POI row is preserved and
  round-trips a paused `downloads` row.
- `FtsQueryTest` and `PoiEntityTest` cover the same logic on the JVM.

`./scripts/check.sh` stays JVM-only (no emulator in CI); run the instrumented
tests locally or on a connected device before opening a PR that touches the
database.

## Consumers

- APP-303 (POIs) and APP-306 (place search) use `PoiDao` and `PoiSearch`.
- `:core:download` (APP-203) uses `DownloadDao` through `RoomDownloadStore` to
  persist resumable download state.
- Later features (guides, markers, radio, RAG) add their own entities and FTS5
  tables following the same external-content + triggers + migration pattern.
